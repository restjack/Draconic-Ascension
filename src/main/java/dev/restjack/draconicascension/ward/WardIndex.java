package dev.restjack.draconicascension.ward;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-level lookup: chunk -> the ward crystals covering it. Every hook does one hash lookup here; nothing ever scans
 * the world. Server thread only. Crystals add themselves when they load or change, and remove themselves when they
 * unload or break, so a ward only acts while its crystal's chunk is loaded.
 */
public final class WardIndex {
    private WardIndex() {}

    private static final WardCrystalTile[] NONE = new WardCrystalTile[0];
    private static final Map<Level, Long2ObjectOpenHashMap<WardCrystalTile[]>> LEVELS = new IdentityHashMap<>();
    /** What each crystal registered, so it can be removed exactly. */
    private static final Map<WardCrystalTile, long[]> REGISTERED = new IdentityHashMap<>();
    /** #192: counts every change (a crystal indexed, removed, or turned on or off), so Weave Threads see it cheaply. */
    private static long changes;

    /** #192: the change count; it differs from an earlier read when some Ward Crystal changed since. */
    public static long changes() {
        return changes;
    }

    /** #192: a crystal turned on or off (it stays indexed). */
    public static void changed() {
        changes++;
    }

    public static void put(WardCrystalTile tile, long[] absoluteChunks) {
        remove(tile);
        changes++;
        if (!(tile.getLevel() instanceof ServerLevel level)) return;
        var map = LEVELS.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        for (long c : absoluteChunks) {
            WardCrystalTile[] old = map.getOrDefault(c, NONE);
            WardCrystalTile[] now = Arrays.copyOf(old, old.length + 1);
            now[old.length] = tile;
            map.put(c, now);
        }
        REGISTERED.put(tile, absoluteChunks.clone());
    }

    public static void remove(WardCrystalTile tile) {
        long[] chunks = REGISTERED.remove(tile);
        if (chunks == null) return;
        changes++;
        var map = LEVELS.get(tile.getLevel());
        if (map == null) return;
        for (long c : chunks) {
            WardCrystalTile[] old = map.get(c);
            if (old == null) continue;
            WardCrystalTile[] now = Arrays.stream(old).filter(t -> t != tile).toArray(WardCrystalTile[]::new);
            if (now.length == 0) map.remove(c);
            else map.put(c, now);
        }
        if (map.isEmpty()) LEVELS.remove(tile.getLevel());
    }

    /** Wards covering this chunk (running or not); empty array when none. */
    public static WardCrystalTile[] at(Level level, int chunkX, int chunkZ) {
        var map = LEVELS.get(level);
        if (map == null) return NONE;
        return map.getOrDefault(ChunkPos.pack(chunkX, chunkZ), NONE);
    }

    /** Every indexed crystal in this level (only crystals whose chunk is loaded are indexed). */
    public static List<WardCrystalTile> all(Level level) {
        List<WardCrystalTile> out = new ArrayList<>();
        for (WardCrystalTile t : REGISTERED.keySet()) if (t.getLevel() == level) out.add(t);
        return out;
    }

    /** The absolute chunks ({@link ChunkPos#pack}) this crystal registered; empty when it is not indexed. Sensor (job 09). */
    public static long[] chunks(WardCrystalTile tile) {
        long[] c = REGISTERED.get(tile);
        return c == null ? new long[0] : c.clone();
    }

    public static boolean any(Level level) {
        return LEVELS.containsKey(level);
    }

    public static void clear() {
        LEVELS.clear();
        REGISTERED.clear();
    }
}
