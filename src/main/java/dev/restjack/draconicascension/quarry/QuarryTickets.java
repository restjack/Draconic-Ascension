package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DraconicAscension;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Crystal Quarry's chunk loading (#511): NeoForge's ticket controller, owner = the controller's position, natural
 * spawning not forced. A quarry holds its own chunk and the chunk it mines while it runs, its own alone while it waits
 * for power or room, none when it is idle, stopped or done ({@link QuarryMath#loadedChunks}).
 * <p>
 * Tickets are saved by NeoForge. On world load the callback keeps only each quarry's own chunk (so it wakes and takes
 * the chunk it mines again itself), or drops them all when chunk loading is off. "Only while the owner is online": a
 * quarry whose owner is away lets its chunks go and is remembered here; when the owner logs in, its own chunk is
 * loaded again so it can carry on. (After a restart with the owner away, it wakes when its chunk is next loaded.)
 */
public final class QuarryTickets {
    private QuarryTickets() {}

    public static final TicketController CONTROLLER = new TicketController(
            Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_quarry"), QuarryTickets::validate);

    /** Chunks each quarry holds right now, per level. */
    private static final Map<ServerLevel, Map<BlockPos, LongSet>> HELD = new IdentityHashMap<>();
    /** Quarries waiting for their owner to log in: owner to (level key, position). */
    private static final Map<UUID, Map<BlockPos, ResourceKey<Level>>> SLEEPING = new HashMap<>();
    /**
     * #630: owners whose own-chunk ticket came back on world load. Once that chunk is loaded, a position with no quarry
     * there (removed with /setblock or /fill before the restart) lets the ticket go.
     */
    private static final Map<ServerLevel, Set<BlockPos>> UNCHECKED = new IdentityHashMap<>();

    static void registerEvents(IEventBus bus) {
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) wake(p);
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            HELD.clear();
            SLEEPING.clear();
            UNCHECKED.clear();
        });
        bus.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel sl && !UNCHECKED.isEmpty()) checkOwners(sl);
        });
    }

    private static void validate(ServerLevel level, TicketHelper helper) {
        boolean allowed = QuarryConfig.tuning().chunkLoading();
        for (var e : new ArrayList<>(helper.getBlockTickets().entrySet())) {
            BlockPos owner = e.getKey();
            long own = ChunkPos.pack(owner);
            boolean ownHeld = e.getValue().normal().contains(own);
            helper.removeAllTickets(owner);
            if (allowed && ownHeld) {
                CONTROLLER.forceChunk(level, owner, ChunkPos.getX(own), ChunkPos.getZ(own), true, false);
                LongSet s = new LongOpenHashSet();
                s.add(own);
                HELD.computeIfAbsent(level, l -> new HashMap<>()).put(owner.immutable(), s);
                checkLater(level, owner);
            }
        }
    }

    /** #630: checks once the owner's chunk is loaded that a quarry still stands at {@code owner}. */
    static void checkLater(ServerLevel level, BlockPos owner) {
        UNCHECKED.computeIfAbsent(level, l -> new HashSet<>()).add(owner.immutable());
    }

    /** #630: owners whose chunk is loaded now: a position with no quarry block entity lets its chunks go. */
    static void checkOwners(ServerLevel level) {
        Set<BlockPos> owners = UNCHECKED.get(level);
        if (owners == null) return;
        owners.removeIf(pos -> {
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false; // not loaded yet
            if (!(level.getBlockEntity(pos) instanceof QuarryTile)) releaseAll(level, pos);
            return true;
        });
        if (owners.isEmpty()) UNCHECKED.remove(level);
    }

    /** Makes the quarry at {@code owner} hold exactly {@code wanted} (absolute chunk keys). */
    public static void sync(ServerLevel level, BlockPos owner, long[] wanted) {
        var perLevel = HELD.computeIfAbsent(level, l -> new HashMap<>());
        LongSet held = perLevel.computeIfAbsent(owner.immutable(), p -> new LongOpenHashSet());
        LongSet want = new LongOpenHashSet(wanted);
        for (long c : held.toLongArray()) {
            if (want.contains(c)) continue;
            CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), false, false);
            held.remove(c);
        }
        for (long c : wanted) {
            if (held.contains(c)) continue;
            CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), true, false);
            held.add(c);
        }
        if (held.isEmpty()) perLevel.remove(owner);
    }

    /** Chunks the quarry at {@code owner} holds now (0 when none). */
    public static int heldBy(ServerLevel level, BlockPos owner) {
        var m = HELD.get(level);
        LongSet s = m == null ? null : m.get(owner);
        return s == null ? 0 : s.size();
    }

    /** True when the quarry at {@code owner} holds this chunk. */
    public static boolean holds(ServerLevel level, BlockPos owner, long chunk) {
        var m = HELD.get(level);
        LongSet s = m == null ? null : m.get(owner);
        return s != null && s.contains(chunk);
    }

    public static void releaseAll(ServerLevel level, BlockPos owner) {
        sync(level, owner, new long[0]);
    }

    /** #544 ({@code /da chunks}): every quarry in this level that holds chunks, and how many (a copy). */
    public static Map<BlockPos, Integer> holders(ServerLevel level) {
        Map<BlockPos, Integer> out = new HashMap<>();
        var m = HELD.get(level);
        if (m != null) m.forEach((pos, s) -> out.put(pos, s.size()));
        return out;
    }

    /** The quarry waits for its owner: it is woken (its own chunk loaded) when they log in. */
    static void sleep(ServerLevel level, BlockPos pos, UUID owner) {
        if (owner == null) return;
        SLEEPING.computeIfAbsent(owner, o -> new HashMap<>()).put(pos.immutable(), level.dimension());
    }

    static void awake(BlockPos pos, UUID owner) {
        var m = owner == null ? null : SLEEPING.get(owner);
        if (m == null) return;
        m.remove(pos);
        if (m.isEmpty()) SLEEPING.remove(owner);
    }

    private static void wake(ServerPlayer p) {
        var m = SLEEPING.remove(p.getUUID());
        if (m == null) return;
        for (var e : m.entrySet()) {
            ServerLevel level = p.level().getServer().getLevel(e.getValue());
            if (level == null || !QuarryConfig.tuning().chunkLoading()) continue;
            BlockPos pos = e.getKey();
            sync(level, pos, new long[]{ChunkPos.pack(pos)}); // the quarry takes it from there on its next tick
        }
    }
}
