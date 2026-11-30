package dev.restjack.draconicascension.pedestal;

import java.util.List;
import java.util.UUID;

/**
 * One saved destination ("point"). Plain Java (dimension as its id string) so the tests can use it; the pedestal data
 * saves it as NBT. {@code pedestal} is set for a point made with "Add this pedestal": that pedestal opens a return
 * portal while a portal to it is open. {@code icon} is an item id (job 06), {@code fav}, {@code lastUsed} for sorting.
 */
public final class PedestalPoint {
    public final UUID id;
    public String name;
    public double x, y, z;
    public String dim;
    public float yaw, pitch;
    public String icon = "";
    public boolean fav;
    public long lastUsed, created;
    /** When the name, icon, favourite or place last changed (ms; 0 = never, read as {@link #created}). The tablet sync's "newest wins" (job 07). */
    public long edited;
    public UUID pedestal;

    public PedestalPoint(UUID id, String name, double x, double y, double z, String dim, float yaw, float pitch) {
        this.id = id;
        this.name = name == null ? "" : name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dim = dim;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public PedestalPoint copy(UUID newId) {
        PedestalPoint p = new PedestalPoint(newId, name, x, y, z, dim, yaw, pitch);
        p.icon = icon;
        p.fav = fav;
        p.lastUsed = lastUsed;
        p.created = created;
        p.edited = edited;
        p.pedestal = pedestal;
        return p;
    }

    /** The last edit time, or the creation time when it was never edited. */
    public long editedAt() {
        return edited > 0 ? edited : created;
    }

    /** Same name, icon, favourite, dimension, place and facing (the fields a tablet sync copies). */
    public boolean sameFields(PedestalPoint o) {
        return name.equals(o.name) && icon.equals(o.icon) && fav == o.fav && dim.equals(o.dim)
                && x == o.x && y == o.y && z == o.z && yaw == o.yaw && pitch == o.pitch;
    }

    /** Copies the fields a tablet sync copies from {@code o} (not the id, last used or the pedestal link). */
    public void copyFields(PedestalPoint o) {
        name = o.name;
        icon = o.icon;
        fav = o.fav;
        dim = o.dim;
        x = o.x;
        y = o.y;
        z = o.z;
        yaw = o.yaw;
        pitch = o.pitch;
        edited = o.editedAt();
    }

    public int bx() {
        return (int) Math.floor(x);
    }

    public int by() {
        return (int) Math.floor(y + 1e-6);
    }

    public int bz() {
        return (int) Math.floor(z);
    }

    /** Same place: the same pedestal link, or (neither linked) the same block in the same dimension. */
    public boolean samePlace(PedestalPoint o) {
        if (pedestal != null || o.pedestal != null) return pedestal != null && pedestal.equals(o.pedestal);
        return dim.equals(o.dim) && bx() == o.bx() && by() == o.by() && bz() == o.bz();
    }

    public static boolean contains(List<PedestalPoint> list, PedestalPoint p) {
        for (PedestalPoint o : list) if (o.samePlace(p)) return true;
        return false;
    }

    /**
     * Adds the points that are not already there (same place), up to {@code max} points in all (0 = unlimited).
     * Returns how many were added.
     */
    public static int addAll(List<PedestalPoint> list, List<PedestalPoint> add, int max) {
        int n = 0;
        for (PedestalPoint p : add) {
            if (contains(list, p)) continue;
            if (!PedestalLogic.roomForPoint(list.size(), max)) break;
            list.add(p);
            n++;
        }
        return n;
    }

    /** A name not used by another point: "Name", else "Name 2", "Name 3"... (CC opens points by name). */
    public static String uniqueName(List<PedestalPoint> list, String wanted) {
        String base = wanted == null || wanted.isBlank() ? "Point" : wanted.strip();
        if (base.length() > 32) base = base.substring(0, 32);
        String name = base;
        for (int i = 2; taken(list, name); i++) name = base + " " + i;
        return name;
    }

    private static boolean taken(List<PedestalPoint> list, String name) {
        for (PedestalPoint p : list) if (p.name.equalsIgnoreCase(name)) return true;
        return false;
    }

    public static PedestalPoint byName(List<PedestalPoint> list, String name) {
        for (PedestalPoint p : list) if (p.name.equals(name)) return p;
        for (PedestalPoint p : list) if (p.name.equalsIgnoreCase(name)) return p;
        return null;
    }

    public static PedestalPoint byId(List<PedestalPoint> list, UUID id) {
        if (id == null) return null;
        for (PedestalPoint p : list) if (p.id.equals(id)) return p;
        return null;
    }
}
