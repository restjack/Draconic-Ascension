package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.Migrations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Every channel on the server, plus the built-in party list (rule 3, used only without FTB Teams or a scoreboard team)
 * and each player's alert mutes (#36). Saved in the overworld's data folder as data/draconicascension_rift.dat, with a
 * version number (#25): older data runs {@link RiftLogic#migrationSteps} on load, newer data is read as-is.
 */
public final class RiftData extends SavedData {
    private static final SavedDataType<RiftData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift"),
            RiftData::new, CompoundTag.CODEC.xmap(RiftData::load, RiftData::save));

    public final Map<UUID, RiftChannel> channels = new LinkedHashMap<>();
    /** Party leader -> members (leader included). */
    public final Map<UUID, Set<UUID>> parties = new LinkedHashMap<>();
    public final Map<UUID, String> partyNames = new HashMap<>();
    public final Map<UUID, Integer> mutes = new HashMap<>();

    /** A player's muted alert types. Everything is muted until the player turns a type on (on a Rift Crystal's screen). */
    public int mutes(UUID player) {
        return mutes.getOrDefault(player, RiftLogic.AL_ALL);
    }
    /** Version the data was read from (for the log and tests); always written as the current one. */
    int loadedVersion = RiftLogic.DATA_VERSION;

    public RiftData() {}

    public static RiftData get(MinecraftServer server) {
        return server.getLevel(Level.OVERWORLD).getDataStorage().computeIfAbsent(TYPE);
    }

    public void changed() {
        setDirty();
    }

    public UUID partyOf(UUID player) {
        for (var e : parties.entrySet()) if (e.getValue().contains(player)) return e.getKey();
        return null;
    }

    public int owned(UUID owner, boolean team) {
        int n = 0;
        for (RiftChannel c : channels.values()) if (team ? owner.equals(c.team) : owner.equals(c.owner) && c.team == null) n++;
        return n;
    }

    static RiftData load(CompoundTag tag) {
        RiftData d = new RiftData();
        int version = tag.getIntOr("version", 0);
        d.loadedVersion = version;
        CompoundTag t = tag;
        for (int step : RiftLogic.migrationSteps(version)) t = migrate(t, step);
        for (Tag e : t.getListOrEmpty("channels")) {
            if (!(e instanceof CompoundTag ct)) continue;
            RiftChannel c = RiftChannelNbt.load(ct);
            if (c != null) d.channels.put(c.id, c);
        }
        for (Tag e : t.getListOrEmpty("parties")) {
            if (!(e instanceof CompoundTag ct)) continue;
            UUID leader = RiftChannel.uuid(ct.getStringOr("leader", ""));
            if (leader == null) continue;
            Set<UUID> m = new LinkedHashSet<>();
            m.add(leader);
            for (Tag u : ct.getListOrEmpty("m")) u.asString().map(RiftChannel::uuid).ifPresent(m::add);
            m.remove(null);
            d.parties.put(leader, m);
            d.partyNames.put(leader, ct.getStringOr("name", ""));
        }
        CompoundTag mu = t.getCompoundOrEmpty("mutes");
        for (String k : mu.keySet()) {
            UUID u = RiftChannel.uuid(k);
            if (u != null) d.mutes.put(u, mu.getIntOr(k, 0));
        }
        if (version != RiftLogic.DATA_VERSION)
            DraconicAscension.LOG.info("Rift data: read version {} (current {}), {} channels", version, RiftLogic.DATA_VERSION, d.channels.size());
        return d;
    }

    /**
     * One upgrade step. A step returns a copy; it never edits what it was given.
     * <ul>
     *   <li>Step 1: data from before versioning (none shipped; kept as the template for later steps).</li>
     *   <li>Step 2 (#93): the channel log is gone; each channel drops the keys {@link Migrations#dropped} lists for
     *       {@link #CHANNEL_DATA}. Nothing else in the channel changes.</li>
     * </ul>
     */
    static CompoundTag migrate(CompoundTag in, int step) {
        CompoundTag t = in.copy();
        if (step == 1 && !t.contains("channels")) t.put("channels", new ListTag());
        if (step == 2) for (Tag e : t.getListOrEmpty("channels"))
            if (e instanceof CompoundTag ct) for (String k : Migrations.dropped(CHANNEL_DATA)) ct.remove(k);
        t.putInt("version", step);
        return t;
    }

    /** The name of a saved channel's data in {@link Migrations#dropped}. */
    static final String CHANNEL_DATA = "rift_channel";

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("version", Math.max(RiftLogic.DATA_VERSION, loadedVersion));
        ListTag ch = new ListTag();
        channels.values().forEach(c -> ch.add(RiftChannelNbt.save(c)));
        t.put("channels", ch);
        ListTag p = new ListTag();
        parties.forEach((leader, m) -> {
            CompoundTag e = new CompoundTag();
            e.putString("leader", leader.toString());
            e.putString("name", partyNames.getOrDefault(leader, ""));
            ListTag l = new ListTag();
            m.forEach(u -> l.add(net.minecraft.nbt.StringTag.valueOf(u.toString())));
            e.put("m", l);
            p.add(e);
        });
        t.put("parties", p);
        CompoundTag mu = new CompoundTag();
        mutes.forEach((u, v) -> {
            if (v != 0) mu.putInt(u.toString(), v);
        });
        t.put("mutes", mu);
        return t;
    }
}
