package dev.restjack.draconicascension.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The world's list of Crystal Companion ids (#613 part 3), in the overworld's saved data: for each id, where the
 * companion is ({@link CompanionIdRules.State}), its holder's generation, its owner, and where the creature was last
 * seen while out. The rules are in {@link CompanionIdRules}. Also keeps the cores, seeds and items that fell into the
 * void while their owner was offline, to hand back on the owner's next login. Version field for future changes.
 */
public final class CompanionIds extends SavedData {
    /**
     * One saved entry: the rule entry plus the last place the creature was seen ({@code at}). Saves from before #625
     * kept that place as a "dimension|packed pos" string ({@code seen}); it is read once and written as {@code at}.
     */
    private record Saved(String state, long gen, Optional<UUID> owner, Optional<GlobalPos> at, String seen) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("state").forGetter(Saved::state),
                Codec.LONG.optionalFieldOf("gen", 0L).forGetter(Saved::gen),
                UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Saved::owner),
                GlobalPos.CODEC.optionalFieldOf("at").forGetter(Saved::at),
                Codec.STRING.optionalFieldOf("seen", "").forGetter(Saved::seen)).apply(i, Saved::new));
    }

    /** A holder kept for its offline owner: {@code kind} item, core or seed. */
    public record Pending(String kind, CompanionData data) {
        static final Codec<Pending> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Pending::kind),
                CompanionData.CODEC.fieldOf("data").forGetter(Pending::data)).apply(i, Pending::new));
    }

    private static final Codec<CompanionIds> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("version", 1).forGetter(r -> 1),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Saved.CODEC).optionalFieldOf("ids", Map.of()).forGetter(CompanionIds::saved),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Pending.CODEC.listOf()).optionalFieldOf("pending", Map.of()).forGetter(r -> r.pending))
            .apply(i, (v, ids, pending) -> new CompanionIds(ids, pending)));
    static final SavedDataType<CompanionIds> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "crystal_companions"),
            () -> new CompanionIds(Map.of(), Map.of()), CODEC);

    private final Map<UUID, CompanionIdRules.Entry> entries = new HashMap<>();
    private final Map<UUID, GlobalPos> seen = new HashMap<>();
    private final Map<UUID, List<Pending>> pending = new HashMap<>();

    private CompanionIds(Map<UUID, Saved> ids, Map<UUID, List<Pending>> pend) {
        ids.forEach((id, s) -> {
            entries.put(id, new CompanionIdRules.Entry(CompanionIdRules.State.fromId(s.state()), s.gen(), s.owner().orElse(null)));
            GlobalPos at = s.at().orElseGet(() -> legacySeen(s.seen()));
            if (at != null) seen.put(id, at);
        });
        pend.forEach((k, v) -> pending.put(k, new ArrayList<>(v)));
    }

    private Map<UUID, Saved> saved() {
        Map<UUID, Saved> out = new HashMap<>();
        entries.forEach((id, e) -> out.put(id, new Saved(e.state().id, e.gen(), Optional.ofNullable(e.owner()), Optional.ofNullable(seen.get(id)), "")));
        return out;
    }

    public static CompanionIds get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public CompanionIdRules.Entry entry(UUID id) {
        return entries.get(id);
    }

    /** Companions of {@code owner} out in the world, by the list. */
    public int aliveOwned(UUID owner) {
        return CompanionIdRules.aliveOwned(entries.values(), owner);
    }

    /** May a holder of {@code data} make a move now? Looks for the creature in loaded chunks. */
    public CompanionIdRules.Verdict check(MinecraftServer server, CompanionData data) {
        CompanionIdRules.Entry e = entries.get(data.id());
        boolean alive = Companions.alive(server, data.id());
        boolean gone = !alive && e != null && e.state() == CompanionIdRules.State.ALIVE && seenChunkLoaded(server, data.id());
        return CompanionIdRules.check(e, data.gen(), alive, gone);
    }

    /** True when the chunk the creature was last seen in is loaded with its entities (so it would be found if it were there). */
    private boolean seenChunkLoaded(MinecraftServer server, UUID id) {
        GlobalPos at = seen.get(id);
        if (at == null) return false;
        ServerLevel level = server.getLevel(at.dimension());
        return level != null && level.areEntitiesLoaded(ChunkPos.containing(at.pos()).pack());
    }

    /** A "dimension|packed pos" place from a save made before #625, or null when there is none or it can't be read. */
    static @Nullable GlobalPos legacySeen(String at) {
        int bar = at.indexOf('|');
        if (bar < 0) return null;
        try {
            return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Identifier.parse(at.substring(0, bar))), BlockPos.of(Long.parseLong(at.substring(bar + 1))));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Moves the companion to {@code to}; returns the new holder's generation. */
    public long move(CompanionData data, CompanionIdRules.State to, UUID owner) {
        CompanionIdRules.Entry next = CompanionIdRules.move(entries.get(data.id()), data.gen(), to, owner != null ? owner : data.owner().orElse(null));
        entries.put(data.id(), next);
        if (to != CompanionIdRules.State.ALIVE) seen.remove(data.id());
        setDirty();
        return next.gen();
    }

    /**
     * A creature of generation {@code gen} loaded from the world: the generation it holds from now on (its own, or a
     * higher one when it takes over a cleared id, part 6), or -1 when it is an old copy. {@code twinOut}: another
     * creature with this id and at least this generation joined already and is out (#626).
     */
    public long adopt(UUID id, long gen, UUID owner, boolean twinOut, Level level, BlockPos pos) {
        CompanionIdRules.Entry before = entries.get(id), after = CompanionIdRules.adopt(before, gen, owner, twinOut);
        if (after == null) return -1;
        if (!after.equals(before)) {
            entries.put(id, after);
            setDirty();
        }
        seen(id, level, pos);
        return after.gen();
    }

    // ---- part 6: the op command ----

    /** Every id on the list with its entry, for {@code /da companion list}. */
    public Map<UUID, CompanionIdRules.Entry> entries() {
        return java.util.Collections.unmodifiableMap(entries);
    }

    /** #626: true when a creature of generation {@code gen} is an old copy by the list now ({@link CompanionIdRules#oldCopy}). */
    public boolean oldCopy(UUID id, long gen) {
        return CompanionIdRules.oldCopy(entries.get(id), gen);
    }

    /** Where the creature was last seen while out, or null. */
    public @Nullable GlobalPos seenAt(UUID id) {
        return seen.get(id);
    }

    /** An op cleared the id ({@link CompanionIdRules#cleared}); the next holder to move takes over. */
    public void clear(UUID id) {
        CompanionIdRules.Entry e = entries.get(id);
        if (e == null) return;
        entries.put(id, CompanionIdRules.cleared(e));
        seen.remove(id);
        setDirty();
    }

    /** Every holder kept for an offline owner, by owner. */
    public Map<UUID, List<Pending>> pending() {
        return java.util.Collections.unmodifiableMap(pending);
    }

    /** Remembers where the creature is (placed, loaded, or its chunk unloading). */
    public void seen(UUID id, Level level, BlockPos pos) {
        GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
        if (!at.equals(seen.put(id, at))) setDirty();
    }

    /** The creature of {@code gen} left the world without dying. */
    public void removed(UUID id, long gen) {
        CompanionIdRules.Entry before = entries.get(id), after = CompanionIdRules.removed(before, gen);
        if (after != before) {
            entries.put(id, after);
            setDirty();
        }
    }

    /** Keeps a holder for its offline owner. */
    public void keepFor(UUID owner, Pending p) {
        pending.computeIfAbsent(owner, k -> new ArrayList<>()).add(p);
        setDirty();
    }

    /** The holders kept for {@code owner}, taken off the list. */
    public List<Pending> takePending(UUID owner) {
        List<Pending> out = pending.remove(owner);
        if (out == null) return List.of();
        setDirty();
        return out;
    }
}
