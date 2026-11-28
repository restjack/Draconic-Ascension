package dev.restjack.draconicascension.rift;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One channel (#8), saved on the server in {@link RiftData}, never in a block. Settings, members and roles (#29), the
 * log (#30), the Key code (#31) and the list of every crystal / device that joined it, loaded or not (#19). Runtime
 * numbers (flow, history, signal) live here too but are not saved.
 */
public final class RiftChannel {
    public final UUID id;
    public String name;
    public int colour, icon;
    public UUID owner;
    public String ownerName;
    /** Owning team id (#8 "owned by a player or a team"); null for a player channel. */
    public UUID team;
    public String teamName = "";
    public int visibility = RiftLogic.VIS_PRIVATE;
    public int balance = RiftLogic.BAL_PRIORITY;
    /** Keys carry this; "revoke all keys" picks a new one (#31). */
    public long keyCode;
    public final Map<UUID, RiftLogic.Role> roles = new LinkedHashMap<>();
    public final Map<UUID, String> names = new LinkedHashMap<>();
    /** Players who joined with a Key (#31); "revoke all keys" removes them with the code. */
    public final java.util.Set<UUID> keyJoined = new java.util.LinkedHashSet<>();
    public final Deque<String> log = new ArrayDeque<>();
    /** Every member block: "dim|x|y|z" to what it is. Online state is the engine's (loaded tiles only). */
    public final Map<String, Member> members = new LinkedHashMap<>();
    public long created;

    // runtime (not saved)
    public long flowIn, flowOut, feesPaid, secIn, secOut, secFee;
    public long[] histIn = new long[60], histOut = new long[60];
    public int rr, idle, signal, nanosAvg;
    public boolean hadSource, hadPower;

    /** A crystal or device on the channel. {@code enabled}: the remote on/off from the network page (#39). */
    public static final class Member {
        public String dim;
        public long pos;
        public int kind, tier, mode;
        public String ownerName = "";
        public UUID ownerId;
        public boolean enabled = true;
        public long lastSeen;

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("d", dim);
            t.putLong("p", pos);
            t.putInt("k", kind);
            t.putInt("t", tier);
            t.putInt("m", mode);
            t.putString("o", ownerName);
            if (ownerId != null) t.putString("oi", ownerId.toString());
            t.putBoolean("e", enabled);
            t.putLong("s", lastSeen);
            return t;
        }

        static Member load(CompoundTag t) {
            Member m = new Member();
            m.dim = t.getStringOr("d", "minecraft:overworld");
            m.pos = t.getLongOr("p", 0);
            m.kind = t.getIntOr("k", 0);
            m.tier = t.getIntOr("t", 0);
            m.mode = t.getIntOr("m", 0);
            m.ownerName = t.getStringOr("o", "");
            m.ownerId = uuid(t.getStringOr("oi", ""));
            m.enabled = t.getBooleanOr("e", true);
            m.lastSeen = t.getLongOr("s", 0);
            return m;
        }
    }

    public static String key(String dim, long pos) {
        return dim + "|" + pos;
    }

    public RiftChannel(UUID id) {
        this.id = id;
    }

    public void log(long time, String actor, String what, int max) {
        if (max <= 0) return;
        log.addLast(time + "|" + actor.replace("|", "") + "|" + what);
        while (log.size() > max) log.removeFirst();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", id.toString());
        t.putString("name", name);
        t.putInt("colour", colour);
        t.putInt("icon", icon);
        if (owner != null) t.putString("owner", owner.toString());
        t.putString("ownerName", ownerName == null ? "" : ownerName);
        if (team != null) t.putString("team", team.toString());
        t.putString("teamName", teamName);
        t.putInt("vis", visibility);
        t.putInt("bal", balance);
        t.putLong("key", keyCode);
        t.putLong("created", created);
        ListTag r = new ListTag();
        roles.forEach((u, role) -> {
            CompoundTag e = new CompoundTag();
            e.putString("u", u.toString());
            e.putInt("r", role.ordinal());
            e.putString("n", names.getOrDefault(u, ""));
            r.add(e);
        });
        t.put("roles", r);
        ListTag kj = new ListTag();
        keyJoined.forEach(u -> kj.add(StringTag.valueOf(u.toString())));
        t.put("kj", kj);
        ListTag l = new ListTag();
        log.forEach(s -> l.add(StringTag.valueOf(s)));
        t.put("log", l);
        ListTag m = new ListTag();
        members.values().forEach(v -> m.add(v.save()));
        t.put("members", m);
        return t;
    }

    public static RiftChannel load(CompoundTag t) {
        UUID id = uuid(t.getStringOr("id", ""));
        if (id == null) return null;
        RiftChannel c = new RiftChannel(id);
        c.name = RiftLogic.cleanName(t.getStringOr("name", "Channel"));
        c.colour = t.getIntOr("colour", RiftLogic.COLOURS[0]) & 0xFFFFFF;
        c.icon = RiftLogic.clamp(t.getIntOr("icon", 0), 0, RiftLogic.ICONS - 1);
        c.owner = uuid(t.getStringOr("owner", ""));
        c.ownerName = t.getStringOr("ownerName", "");
        c.team = uuid(t.getStringOr("team", ""));
        c.teamName = t.getStringOr("teamName", "");
        c.visibility = RiftLogic.clamp(t.getIntOr("vis", 0), 0, 2);
        c.balance = RiftLogic.clamp(t.getIntOr("bal", 0), 0, 3);
        c.keyCode = t.getLongOr("key", 0);
        c.created = t.getLongOr("created", 0);
        for (Tag e : t.getListOrEmpty("roles")) {
            if (!(e instanceof CompoundTag ct)) continue;
            UUID u = uuid(ct.getStringOr("u", ""));
            if (u == null) continue;
            c.roles.put(u, RiftLogic.Role.of(ct.getIntOr("r", RiftLogic.Role.MEMBER.ordinal())));
            c.names.put(u, ct.getStringOr("n", ""));
        }
        for (Tag e : t.getListOrEmpty("kj")) e.asString().map(RiftChannel::uuid).ifPresent(c.keyJoined::add);
        c.keyJoined.remove(null);
        for (Tag e : t.getListOrEmpty("log")) e.asString().ifPresent(c.log::addLast);
        for (Tag e : t.getListOrEmpty("members")) {
            if (!(e instanceof CompoundTag ct)) continue;
            Member m = Member.load(ct);
            c.members.put(key(m.dim, m.pos), m);
        }
        return c;
    }

    static UUID uuid(String s) {
        try {
            return s == null || s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
