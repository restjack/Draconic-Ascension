package dev.restjack.draconicascension.respawn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The beaten Chaos Islands of one dimension: each island's centre, when its Chaos Crystal was last broken (the
 * cooldown starts then) and how many fights it has had. Pure Java; {@link IslandData} saves it with the dimension.
 * <p>
 * Saved form: one long[5] per island, {x, y, z, brokenAt (epoch ms), fights}.
 */
public final class IslandStore {
    public static final class Island {
        public final int x, y, z;
        /** Epoch milliseconds the crystal was last broken after a win; 0 = unknown (no cooldown). */
        public long brokenAt;
        /** Fights this island has had, counting the world-generated one. A new ritual makes the next one. */
        public int fights;

        public Island(int x, int y, int z, long brokenAt, int fights) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.brokenAt = brokenAt;
            this.fights = Math.max(1, fights);
        }
    }

    private final Map<Long, Island> islands = new LinkedHashMap<>();

    static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    public Island get(int x, int y, int z) {
        return islands.get(key(x, y, z));
    }

    /** The island at this centre, made (one fight, never broken) if it isn't stored yet. */
    public Island getOrAdd(int x, int y, int z) {
        return islands.computeIfAbsent(key(x, y, z), k -> new Island(x, y, z, 0, 1));
    }

    /** Records that the crystal at this centre was broken after a win at {@code now}. */
    public Island recordBroken(int x, int y, int z, long now) {
        Island i = getOrAdd(x, y, z);
        i.brokenAt = now;
        return i;
    }

    public Collection<Island> all() {
        return islands.values();
    }

    /** Islands whose centre is within {@code radius} blocks of (x, z), horizontally. */
    public List<Island> near(int x, int z, int radius) {
        List<Island> out = new ArrayList<>();
        for (Island i : islands.values())
            if (Math.abs(i.x - x) <= radius && Math.abs(i.z - z) <= radius) out.add(i);
        return out;
    }

    public List<long[]> save() {
        List<long[]> out = new ArrayList<>();
        for (Island i : islands.values()) out.add(new long[]{i.x, i.y, i.z, i.brokenAt, i.fights});
        return out;
    }

    public static IslandStore load(List<long[]> rows) {
        IslandStore s = new IslandStore();
        for (long[] r : rows) {
            if (r == null || r.length < 5) continue;
            Island i = new Island((int) r[0], (int) r[1], (int) r[2], r[3], (int) r[4]);
            s.islands.put(key(i.x, i.y, i.z), i);
        }
        return s;
    }
}
