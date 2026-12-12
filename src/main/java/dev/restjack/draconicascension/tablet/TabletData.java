package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.pedestal.PedestalData;
import dev.restjack.draconicascension.pedestal.PedestalPoint;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Every Portal Tablet's points and settings (job 07), saved with the world (overworld data), keyed by the UUID the
 * tablet item carries ({@code tablet_id}). Works like {@link PedestalData}: the item is only the key, so a fusion
 * upgrade (which keeps the UUID) keeps everything. Version field for future changes.
 */
public final class TabletData extends SavedData {
    /** One tablet. */
    public static final class Entry {
        public final UUID id;
        /** The tier last seen (the item is the truth; this is for the screen of a tablet that is not in hand). */
        public int tier;
        public final List<PedestalPoint> points = new ArrayList<>();
        /** Ticked points, in the order they were ticked. */
        public final List<UUID> active = new ArrayList<>();
        /** The point marked home, or null. */
        public UUID home;
        /** The home pedestal (synced with), or null. */
        public UUID link;
        /** Point ids both sides had after the last sync. */
        public final Set<UUID> synced = new LinkedHashSet<>();
        public long syncedAt;
        public boolean autoSync = true, confirmCross = true, pets = true;
        public UUID lastHolder;
        public String lastHolderName = "";

        Entry(UUID id) {
            this.id = id;
        }

        public PedestalPoint point(UUID id) {
            return PedestalPoint.byId(points, id);
        }

        public boolean isActive(UUID id) {
            return id != null && active.contains(id);
        }

        /** Drops a point and everything that pointed at it (check mark, home). */
        public void removePoint(UUID id) {
            points.removeIf(p -> p.id.equals(id));
            active.remove(id);
            if (id.equals(home)) home = null;
        }

        /** After a sync renamed a point's id (same place on both sides): the check mark and home follow it. */
        public void retag(UUID from, UUID to) {
            int i = active.indexOf(from);
            if (i >= 0) active.set(i, to);
            if (from.equals(home)) home = to;
        }

        /** #449: holds nothing a new entry wouldn't: no points, link or home, every setting as new. Not saved. */
        public boolean blank() {
            return points.isEmpty() && active.isEmpty() && synced.isEmpty() && home == null && link == null && autoSync && confirmCross && pets;
        }

        /** Check marks and home of points that are gone are dropped. */
        public void tidy() {
            active.removeIf(u -> point(u) == null);
            if (home != null && point(home) == null) home = null;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("id", id.toString());
            t.putInt("tier", tier);
            ListTag l = new ListTag();
            for (PedestalPoint p : points) l.add(PedestalData.savePoint(p));
            t.put("points", l);
            t.put("active", uuids(active));
            if (home != null) t.putString("home", home.toString());
            if (link != null) t.putString("link", link.toString());
            t.put("synced", uuids(synced));
            t.putLong("synced_at", syncedAt);
            t.putBoolean("auto_sync", autoSync);
            t.putBoolean("confirm_cross", confirmCross);
            t.putBoolean("pets", pets);
            if (lastHolder != null) t.putString("holder", lastHolder.toString());
            t.putString("holder_name", lastHolderName);
            return t;
        }

        static Entry load(CompoundTag t) {
            UUID id = PedestalData.uuid(t.getStringOr("id", ""));
            if (id == null) return null;
            Entry e = new Entry(id);
            e.tier = TabletLogic.tier(t.getIntOr("tier", 0));
            t.getList("points").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    PedestalPoint p = PedestalData.loadPoint(l.getCompoundOrEmpty(i));
                    if (p != null && e.point(p.id) == null) e.points.add(p);
                }
            });
            t.getList("active").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    UUID u = PedestalData.uuid(l.getStringOr(i, ""));
                    if (u != null && !e.active.contains(u)) e.active.add(u);
                }
            });
            t.getList("synced").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    UUID u = PedestalData.uuid(l.getStringOr(i, ""));
                    if (u != null) e.synced.add(u);
                }
            });
            e.home = PedestalData.uuid(t.getStringOr("home", ""));
            e.link = PedestalData.uuid(t.getStringOr("link", ""));
            e.syncedAt = t.getLongOr("synced_at", 0L);
            e.autoSync = t.getBooleanOr("auto_sync", true);
            e.confirmCross = t.getBooleanOr("confirm_cross", true);
            e.pets = t.getBooleanOr("pets", true);
            e.lastHolder = PedestalData.uuid(t.getStringOr("holder", ""));
            e.lastHolderName = t.getStringOr("holder_name", "");
            e.tidy();
            return e;
        }

        private static ListTag uuids(Iterable<UUID> ids) {
            ListTag l = new ListTag();
            for (UUID u : ids) l.add(StringTag.valueOf(u.toString()));
            return l;
        }
    }

    private static final com.mojang.serialization.Codec<TabletData> CODEC = CompoundTag.CODEC.xmap(TabletData::new, TabletData::save);
    static final SavedDataType<TabletData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "dislocator_tablets"),
            () -> new TabletData(new CompoundTag()), CODEC);
    static final int VERSION = 1;

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    private TabletData(CompoundTag tag) {
        tag.getList("tablets").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                Entry e = Entry.load(l.getCompoundOrEmpty(i));
                if (e != null) entries.put(e.id, e);
            }
        });
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("version", VERSION);
        ListTag l = new ListTag();
        for (Entry e : entries.values()) if (!e.blank()) l.add(e.save()); // #449: made again on the next use
        t.put("tablets", l);
        return t;
    }

    public static TabletData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Entry get(UUID id) {
        return id == null ? null : entries.get(id);
    }

    /** The tablet's entry, made empty on first use. */
    public Entry getOrCreate(UUID id) {
        Entry e = entries.get(id);
        if (e == null) {
            e = new Entry(id);
            entries.put(id, e);
            setDirty();
        }
        return e;
    }

    public void changed() {
        setDirty();
    }
}
