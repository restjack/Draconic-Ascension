package dev.restjack.draconicascension.pedestal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Every pedestal's points and settings, saved with the world (overworld data), keyed by the pedestal's UUID. The block
 * item keeps the UUID, so a broken pedestal gets its points back when placed again; job 07's tablet syncs with this.
 * A pedestal placed while the original still stands gets a new UUID and a copy of the list ({@link #place}).
 * Version field for future changes.
 */
public final class PedestalData extends SavedData {
    /** One pedestal. {@code spots}: point id per portal spot (null = empty). */
    public static final class Entry {
        public final UUID id;
        public UUID owner;
        public String ownerName = "", name = "";
        public String dim = "minecraft:overworld";
        public long pos;
        public int tier, facing = 2, access = PedestalLogic.TEAM;
        public boolean listed, hold, one, placed;
        /** Pets and leashed mobs go through this pedestal's portals (job 06; the config is the server-wide maximum). */
        public boolean pets = true;
        public final List<PedestalPoint> points = new ArrayList<>();
        public final UUID[] spots = new UUID[PedestalLogic.MAX_SPOTS];
        /** The point the single portal shows ("One portal" on). */
        public UUID onePoint;
        /** Audit L27: when it was broken (wall clock ms; 0 while placed). Pruned {@link PedestalLogic#PRUNE_DAYS} later. */
        public long brokenAt;

        Entry(UUID id) {
            this.id = id;
        }

        public PedestalPoint point(UUID id) {
            return PedestalPoint.byId(points, id);
        }

        /** The point on spot i, or null (empty spot, or its point was deleted). */
        public PedestalPoint onSpot(int i) {
            return i < 0 || i >= spots.length ? null : point(spots[i]);
        }

        public int spotOf(UUID point) {
            for (int i = 0; i < spots.length; i++) if (point != null && point.equals(spots[i])) return i;
            return -1;
        }

        public void removePoint(UUID id) {
            points.removeIf(p -> p.id.equals(id));
            for (int i = 0; i < spots.length; i++) if (id.equals(spots[i])) spots[i] = null;
            if (id.equals(onePoint)) onePoint = null;
        }

        Entry copyAs(UUID newId) {
            Entry e = new Entry(newId);
            e.owner = owner;
            e.ownerName = ownerName;
            e.name = name;
            e.tier = tier;
            e.facing = facing;
            e.access = access;
            e.hold = hold;
            e.one = one;
            e.pets = pets;
            for (PedestalPoint p : points) e.points.add(p.copy(p.id));
            System.arraycopy(spots, 0, e.spots, 0, spots.length);
            e.onePoint = onePoint;
            return e;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("id", id.toString());
            if (owner != null) t.putString("owner", owner.toString());
            t.putString("owner_name", ownerName);
            t.putString("name", name);
            t.putString("dim", dim);
            t.putLong("pos", pos);
            t.putInt("tier", tier);
            t.putInt("facing", facing);
            t.putInt("access", access);
            t.putBoolean("listed", listed);
            t.putBoolean("hold", hold);
            t.putBoolean("one", one);
            t.putBoolean("placed", placed);
            t.putBoolean("pets", pets);
            if (brokenAt > 0) t.putLong("broken_at", brokenAt);
            if (onePoint != null) t.putString("one_point", onePoint.toString());
            ListTag l = new ListTag();
            for (PedestalPoint p : points) l.add(savePoint(p));
            t.put("points", l);
            ListTag s = new ListTag();
            for (UUID u : spots) s.add(net.minecraft.nbt.StringTag.valueOf(u == null ? "" : u.toString()));
            t.put("spots", s);
            return t;
        }

        static Entry load(CompoundTag t) {
            UUID id = uuid(t.getStringOr("id", ""));
            if (id == null) return null;
            Entry e = new Entry(id);
            e.owner = uuid(t.getStringOr("owner", ""));
            e.ownerName = t.getStringOr("owner_name", "");
            e.name = t.getStringOr("name", "");
            e.dim = t.getStringOr("dim", e.dim);
            e.pos = t.getLongOr("pos", 0L);
            e.tier = PedestalLogic.tier(t.getIntOr("tier", 0));
            e.facing = t.getIntOr("facing", 2);
            e.access = PedestalLogic.clamp(t.getIntOr("access", PedestalLogic.TEAM), 0, 2);
            e.listed = t.getBooleanOr("listed", false);
            e.hold = t.getBooleanOr("hold", false);
            e.one = t.getBooleanOr("one", false);
            e.placed = t.getBooleanOr("placed", false);
            e.pets = t.getBooleanOr("pets", true); // version 1 had no toggle: on
            e.brokenAt = Math.max(0, t.getLongOr("broken_at", 0L));
            e.onePoint = uuid(t.getStringOr("one_point", ""));
            t.getList("points").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    PedestalPoint p = loadPoint(l.getCompoundOrEmpty(i));
                    if (p != null && e.point(p.id) == null) e.points.add(p);
                }
            });
            t.getList("spots").ifPresent(l -> {
                for (int i = 0; i < Math.min(l.size(), e.spots.length); i++) e.spots[i] = uuid(l.getStringOr(i, ""));
            });
            return e;
        }
    }

    /** One point as NBT (also the tablet's saved data, job 07). */
    public static CompoundTag savePoint(PedestalPoint p) {
        CompoundTag t = new CompoundTag();
        t.putString("id", p.id.toString());
        t.putString("name", p.name);
        t.putDouble("x", p.x);
        t.putDouble("y", p.y);
        t.putDouble("z", p.z);
        t.putString("dim", p.dim);
        t.putFloat("yaw", p.yaw);
        t.putFloat("pitch", p.pitch);
        t.putString("icon", p.icon);
        t.putBoolean("fav", p.fav);
        t.putLong("used", p.lastUsed);
        t.putLong("created", p.created);
        if (p.edited > 0) t.putLong("edited", p.edited);
        if (p.pedestal != null) t.putString("pedestal", p.pedestal.toString());
        return t;
    }

    public static PedestalPoint loadPoint(CompoundTag t) {
        UUID id = uuid(t.getStringOr("id", ""));
        if (id == null) return null;
        PedestalPoint p = new PedestalPoint(id, t.getStringOr("name", ""), t.getDoubleOr("x", 0), t.getDoubleOr("y", 0), t.getDoubleOr("z", 0),
                t.getStringOr("dim", "minecraft:overworld"), t.getFloatOr("yaw", 0), t.getFloatOr("pitch", 0));
        p.icon = t.getStringOr("icon", "");
        p.fav = t.getBooleanOr("fav", false);
        p.lastUsed = t.getLongOr("used", 0L);
        p.created = t.getLongOr("created", 0L);
        p.edited = t.getLongOr("edited", 0L); // missing (before job 07): read as created
        p.pedestal = uuid(t.getStringOr("pedestal", ""));
        return p;
    }

    public static UUID uuid(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static final com.mojang.serialization.Codec<PedestalData> CODEC = CompoundTag.CODEC.xmap(PedestalData::new, PedestalData::save);
    static final SavedDataType<PedestalData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "dislocator_pedestals"),
            () -> new PedestalData(new CompoundTag()), CODEC);

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    /** Each player's Back point (job 06): where they last left through a pedestal portal. Server-wide, one per player. */
    private final Map<UUID, PedestalPoint> backs = new LinkedHashMap<>();

    /** Version 2 (job 06) adds the pets toggle and the Back points; version 1 files load as they are. */
    static final int VERSION = 2;

    private PedestalData(CompoundTag tag) {
        tag.getList("pedestals").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                Entry e = Entry.load(l.getCompoundOrEmpty(i));
                if (e != null) entries.put(e.id, e);
            }
        });
        prune(System.currentTimeMillis());
        tag.getList("backs").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag b = l.getCompoundOrEmpty(i);
                UUID player = uuid(b.getStringOr("player", ""));
                PedestalPoint p = loadPoint(b);
                if (player != null && p != null) backs.put(player, p);
            }
        });
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("version", VERSION);
        ListTag l = new ListTag();
        for (Entry e : entries.values()) l.add(e.save());
        t.put("pedestals", l);
        ListTag b = new ListTag();
        for (Map.Entry<UUID, PedestalPoint> e : backs.entrySet()) {
            CompoundTag p = savePoint(e.getValue());
            p.putString("player", e.getKey().toString());
            b.add(p);
        }
        t.put("backs", b);
        return t;
    }

    /** A player's Back point, or null. Not a library point: it is never listed, sorted or put on a spot. */
    public PedestalPoint back(UUID player) {
        return player == null ? null : backs.get(player);
    }

    public void setBack(UUID player, PedestalPoint p) {
        if (player == null || p == null) return;
        backs.put(player, p);
        setDirty();
    }

    public static PedestalData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Entry get(UUID id) {
        return id == null ? null : entries.get(id);
    }

    public Collection<Entry> all() {
        return entries.values();
    }

    /**
     * A pedestal is placed with this item UUID (null = a fresh item). Returns the entry it now uses: the saved one, a
     * new empty one, or, when the saved one is still standing somewhere else, a copy under a new UUID.
     */
    public Entry place(UUID fromItem, String dim, long pos) {
        Entry e = get(fromItem);
        if (e == null) e = new Entry(fromItem == null ? UUID.randomUUID() : fromItem);
        else if (e.placed && !(e.dim.equals(dim) && e.pos == pos)) e = e.copyAs(UUID.randomUUID());
        e.dim = dim;
        e.pos = pos;
        e.placed = true;
        e.brokenAt = 0;
        entries.put(e.id, e);
        setDirty();
        return e;
    }

    /** Broken (the item keeps the UUID): the entry stays so the points come back when it is placed again. */
    public void broken(UUID id, String dim, long pos) {
        Entry e = get(id);
        if (e != null && e.dim.equals(dim) && e.pos == pos) {
            e.placed = false; // stays listed for when it comes back; the directory skips unplaced pedestals
            e.brokenAt = System.currentTimeMillis();
            setDirty();
        }
        prune(System.currentTimeMillis());
    }

    /**
     * Audit L27: a pedestal broken more than 90 days ago is forgotten (its item then starts a fresh list). Entries
     * saved before 1.8.0 have no break time: they are stamped now, so they get the full 90 days.
     */
    void prune(long now) {
        boolean changed = false;
        for (var it = entries.values().iterator(); it.hasNext(); ) {
            Entry e = it.next();
            long stamped = PedestalLogic.stampBroken(e.placed, e.brokenAt, now);
            if (stamped != e.brokenAt) {
                e.brokenAt = stamped;
                changed = true;
            }
            if (PedestalLogic.pruneBroken(e.placed, e.brokenAt, now)) {
                it.remove();
                changed = true;
                dev.restjack.draconicascension.DraconicAscension.LOG.info("Dislocator Pedestal {} broken over {} days ago: forgotten", e.id, PedestalLogic.PRUNE_DAYS);
            }
        }
        if (changed) setDirty();
    }

    public void changed() {
        setDirty();
    }
}
