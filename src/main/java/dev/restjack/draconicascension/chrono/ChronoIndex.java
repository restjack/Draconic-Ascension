package dev.restjack.draconicascension.chrono;

import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The loaded Chrono Crystals per level (#512), so a crystal can tell which blocks a stronger crystal already speeds up
 * (no stacking). Server thread only. {@link #version} goes up whenever a crystal joins, leaves or changes what it
 * reaches; each crystal looks again at its blocks when it sees a new version.
 */
public final class ChronoIndex {
    private ChronoIndex() {}

    private static final Map<Level, Set<ChronoTile>> BY_LEVEL = new WeakHashMap<>();
    private static long version;

    public static long version() {
        return version;
    }

    /** Something changed (a crystal's switch, radius, mode or redstone): every crystal looks again. */
    public static void changed() {
        version++;
    }

    static void add(ChronoTile tile) {
        if (tile.getLevel() == null) return;
        if (BY_LEVEL.computeIfAbsent(tile.getLevel(), l -> Collections.newSetFromMap(new IdentityHashMap<>())).add(tile)) changed();
    }

    static void remove(ChronoTile tile) {
        if (tile.getLevel() == null) return;
        Set<ChronoTile> s = BY_LEVEL.get(tile.getLevel());
        if (s != null && s.remove(tile)) changed();
    }

    /** The crystals of a level (a copy). */
    public static List<ChronoTile> in(Level level) {
        Set<ChronoTile> s = BY_LEVEL.get(level);
        return s == null ? List.of() : new ArrayList<>(s);
    }

    /** Server stopped: forget everything. */
    static void clear() {
        BY_LEVEL.clear();
        changed();
    }
}
