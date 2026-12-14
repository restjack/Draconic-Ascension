package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.SideControl;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * #517: the storage sides of a quarry: what each inventory or tank touching the multiblock is for. Output gets the drops
 * (and liquids from Liquid Void), Input feeds the restore pass, Both does both, Off is left alone. The modes are the shared
 * {@link SideControl.Mode}s. Kept by the neighbour's place relative to the controller ({@link #key}), with the block that
 * stood there when it was set: when that block is gone or another stands there, the place is back to its default (a Rift
 * Vault: Both, any other storage: Output). Only places set away from their default are kept. Saved with the controller and
 * on its dropped item.
 */
public final class QuarrySides {
    /** Neighbour key to (block id, mode). */
    private final Map<Integer, Entry> set = new LinkedHashMap<>();

    public record Entry(String block, SideControl.Mode mode) {}

    /** A relative place (each axis -8 to 7) packed in one int. */
    public static int key(int dx, int dy, int dz) {
        return (dx + 8) & 15 | ((dy + 8) & 15) << 4 | ((dz + 8) & 15) << 8;
    }

    public static int dx(int key) {
        return (key & 15) - 8;
    }

    public static int dy(int key) {
        return (key >> 4 & 15) - 8;
    }

    public static int dz(int key) {
        return (key >> 8 & 15) - 8;
    }

    /** The default of a neighbour: a Rift Vault takes part both ways, other storage gets the drops. */
    public static SideControl.Mode defaultOf(boolean vault) {
        return vault ? SideControl.Mode.BOTH : SideControl.Mode.OUT;
    }

    /** The mode of place {@code key} where {@code block} stands now. */
    public SideControl.Mode mode(int key, String block, boolean vault) {
        Entry e = set.get(key);
        return e != null && e.block().equals(block) ? e.mode() : defaultOf(vault);
    }

    /** Sets a place's mode for the block standing there; its default is not kept. True when anything changed. */
    public boolean put(int key, String block, boolean vault, SideControl.Mode mode) {
        Entry before = set.get(key);
        if (mode == defaultOf(vault)) return set.remove(key) != null;
        Entry now = new Entry(block, mode);
        set.put(key, now);
        return !now.equals(before);
    }

    /** Drops places whose block changed ({@code now}: a key's block id now, "" for none). True when any went. */
    public boolean check(Function<Integer, String> now) {
        return set.entrySet().removeIf(e -> !e.getValue().block().equals(now.apply(e.getKey())));
    }

    public boolean isEmpty() {
        return set.isEmpty();
    }

    public Map<Integer, Entry> entries() {
        return java.util.Collections.unmodifiableMap(set);
    }

    public void clear() {
        set.clear();
    }

    public ListTag save() {
        ListTag l = new ListTag();
        for (var e : set.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putInt("p", e.getKey());
            c.putString("b", e.getValue().block());
            c.putByte("m", (byte) e.getValue().mode().ordinal());
            l.add(c);
        }
        return l;
    }

    public void load(ListTag l) {
        set.clear();
        for (Tag t : l) {
            if (!(t instanceof CompoundTag c)) continue;
            int m = c.getByteOr("m", (byte) SideControl.Mode.OUT.ordinal());
            if (m < 0 || m >= SideControl.Mode.values().length) continue;
            set.put(c.getIntOr("p", 0), new Entry(c.getStringOr("b", ""), SideControl.Mode.values()[m]));
        }
    }
}
