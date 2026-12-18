package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserRestore;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #511 follow-up: the restore pass's plain rules (the packed ground, the seed check against it, the cost a block). */
class QuarryRestoreTest {
    @Test
    void packsTheGround() {
        int p = QuarryRestore.pack(70, -64, 3);
        assertEquals(70, QuarryRestore.y(p, -64));
        assertEquals(3, QuarryRestore.palette(p));
        assertEquals(-64, QuarryRestore.y(QuarryRestore.pack(-64, -64, 0), -64)); // the world's bottom is not "none"
        assertEquals(Integer.MIN_VALUE, QuarryRestore.y(QuarryRestore.NONE, -64));
        assertEquals(QuarryRestore.NONE, QuarryRestore.pack(-65, -64, 0)); // under the world
        assertEquals(0, QuarryRestore.index(16, 32));
        assertEquals(15 + 15 * 16, QuarryRestore.index(-1, -1));
    }

    @Test
    void seedCheckAgainstTheKeptGround() {
        int[] kept = new int[64], seed = new int[64];
        Arrays.fill(kept, 70);
        Arrays.fill(seed, 71); // within the slack
        assertEquals(LaserRestore.Verdict.OK, QuarryRestore.verdict(kept, seed));
        Arrays.fill(seed, 0, 20, 50); // the ground that was there stands far above the seed: another seed or old terrain
        assertEquals(LaserRestore.Verdict.MISMATCH, QuarryRestore.verdict(kept, seed));
        int[] few = new int[64];
        Arrays.fill(few, Integer.MIN_VALUE);
        Arrays.fill(few, 0, 5, 70);
        assertEquals(LaserRestore.Verdict.UNSURE, QuarryRestore.verdict(kept, few)); // too few columns to tell
    }

    @Test
    void costABlockPutBack() {
        assertEquals(510, QuarryRestore.blockCost(5_100, 10));
        assertEquals(0, QuarryRestore.blockCost(0, 10)); // Creative stays free
        assertEquals(0, QuarryRestore.blockCost(5_100, 0));
        assertEquals(1, QuarryRestore.blockCost(3, 10)); // never free while it costs anything
    }

    @Test
    void restoreAddsNothingToAMinedBlock() {
        var a = QuarryModules.active(List.of(new QuarryModules.Fit(QuarryModules.Kind.RESTORE, 1), new QuarryModules.Fit(QuarryModules.Kind.SHEARS, 1)),
                Set.of(), QuarryMath.WYVERN);
        assertEquals(QuarryModules.Costs.DEFAULT.shears(), QuarryModules.percent(QuarryModules.Costs.DEFAULT, a));
    }

    /** #577: water goes back above the kept ground up to the kept water top; none where either is missing. */
    @Test
    void waterAboveTheGround() {
        int g = QuarryRestore.pack(62, -64, 0), w = QuarryRestore.pack(64, -64, 0);
        assertFalse(QuarryRestore.waterAt(g, w, 62, -64), "the bed itself");
        assertTrue(QuarryRestore.waterAt(g, w, 63, -64));
        assertTrue(QuarryRestore.waterAt(g, w, 64, -64), "the surface");
        assertFalse(QuarryRestore.waterAt(g, w, 65, -64), "above the water");
        assertFalse(QuarryRestore.waterAt(g, QuarryRestore.NONE, 63, -64), "no water kept");
        assertFalse(QuarryRestore.waterAt(QuarryRestore.NONE, w, 63, -64), "no ground kept");
    }

    /** #589: the seed check of a dug area looks at the undug ring round it, every second column, in a few chunks. */
    @Test
    void ringRoundTheArea() {
        var cols = QuarryRestore.ringColumns(0, 0, 15, 15, 8);
        assertFalse(cols.isEmpty());
        for (int[] c : cols)
            assertTrue(c[0] == -1 || c[0] == 16 || c[1] == -1 || c[1] == 16, "outside the area: " + c[0] + ", " + c[1]);
        assertTrue(cols.size() >= 30, "enough to agree on: " + cols.size());
        var big = QuarryRestore.ringColumns(0, 0, 16 * 6 - 1, 16 * 4 - 1, QuarryRestore.RING_CHUNKS);
        java.util.Set<Long> chunks = new java.util.HashSet<>();
        for (int[] c : big) chunks.add((long) (c[0] >> 4) << 32 | ((c[1] >> 4) & 0xFFFFFFFFL));
        assertEquals(QuarryRestore.RING_CHUNKS, chunks.size(), "a big area: at most RING_CHUNKS seed copies");
        assertTrue(big.size() >= 12 * 2, "still enough columns: " + big.size());
    }
}
