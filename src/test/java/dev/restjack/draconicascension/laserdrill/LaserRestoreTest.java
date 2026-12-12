package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.laserdrill.LaserRestore.*;
import static org.junit.jupiter.api.Assertions.*;

/** #437 part 1: the Restore module's plain rules. */
class LaserRestoreTest {
    @Test
    void fillsOnlyAirWhereTheSeedWasSolid() {
        assertTrue(fills(Now.AIR, Seed.SOLID, false));
        for (Now now : Now.values())
            for (Seed seed : Seed.values())
                for (boolean guarded : new boolean[]{false, true})
                    assertEquals(now == Now.AIR && seed == Seed.SOLID && !guarded, fills(now, seed, guarded), now + " " + seed + " " + guarded);
        assertFalse(fills(Now.AIR, Seed.UNKNOWN, false), "not sure: nothing is filled");
        assertFalse(fills(Now.AIR, Seed.OPEN, false), "never a seed cave or the air above the land");
        assertFalse(fills(Now.FLUID, Seed.SOLID, false), "never over water or lava");
        assertFalse(fills(Now.BLOCK, Seed.SOLID, false), "never replaces a block");
        assertFalse(fills(Now.AIR, Seed.SOLID, true), "never in a structure or a claim");
    }

    @Test
    void whatGoesDown() {
        assertEquals(Put.GRASS, put(DIRT_STONE, true, false, 0));
        assertEquals(Put.DIRT, put(DIRT_STONE, false, false, 0), "a top that was not grass gets dirt");
        for (int d = 1; d <= DIRT_DEPTH; d++) assertEquals(Put.DIRT, put(DIRT_STONE, true, false, d));
        assertEquals(Put.STONE, put(DIRT_STONE, true, false, DIRT_DEPTH + 1));
        assertEquals(Put.STONE, put(DIRT_STONE, false, true, 40), "an ore's spot gets stone in Dirt and stone too");
        assertEquals(Put.ORIGINAL, put(ORIGINAL, false, false, 9));
        assertEquals(Put.ORE_STONE, put(ORIGINAL, false, true, 9), "ores never come back");
        assertEquals(Put.ORE_STONE, put(ORIGINAL, true, true, 0));
        assertEquals("minecraft:stone", oreStone("iron_ore"));
        assertEquals("minecraft:deepslate", oreStone("deepslate_diamond_ore"));
        assertEquals("minecraft:netherrack", oreStone("nether_gold_ore"));
        assertEquals("minecraft:stone", oreStone("raw_copper_block"));
    }

    @Test
    void materials() {
        assertEquals(MATERIALS, MATERIAL_KEYS.length);
        assertEquals(ORIGINAL, stepMaterial(DIRT_STONE, 1));
        assertEquals(DIRT_STONE, stepMaterial(ORIGINAL, 1), "wraps");
        assertEquals(ORIGINAL, stepMaterial(DIRT_STONE, -1));
        assertEquals(DIRT_STONE, material(-1));
        assertEquals(DIRT_STONE, material(MATERIALS));
        assertEquals(DIRT_STONE, new Settings(7).clamped().material(), "a bad stored number reads as the default");
        assertEquals(DIRT_STONE, Settings.DEFAULT.material());
    }

    @Test
    void seedCheck() {
        assertEquals(0, compare(64, 64));
        assertEquals(0, compare(64 + SLACK, 64), "snow and paths agree");
        assertEquals(0, compare(64 - SLACK, 64));
        assertEquals(1, compare(64 + SLACK + 1, 64));
        assertEquals(-1, compare(50, 64), "dug down");
        assertEquals(Verdict.OK, verdict(MIN_AGREE, 0));
        assertEquals(Verdict.UNSURE, verdict(MIN_AGREE - 1, 0), "too few to tell");
        assertEquals(Verdict.UNSURE, verdict(0, 0));
        assertEquals(Verdict.MISMATCH, verdict(20, 6), "more than one higher in five");
        assertEquals(Verdict.OK, verdict(20, 5));
        assertEquals(Verdict.MISMATCH, verdict(0, 1), "land the seed never had");
    }

    @Test
    void whereAndHowFast() {
        assertEquals(1, perTick(0));
        assertEquals(9, perTick(4));
        assertEquals(1, perTick(-3));
        assertArrayEquals(new int[]{64 - 1 - DOWN, 64 + UP}, window(64, 1, -64, 319));
        assertArrayEquals(new int[]{-64, -64 + UP}, window(-64, 4, -64, 319), "inside the world");
        assertArrayEquals(new int[]{310 - DOWN, 319}, window(310, 0, -64, 319));
        List<int[]> cols = columns(10, -5, 2);
        assertEquals(25, cols.size());
        assertArrayEquals(new int[]{10, -5}, cols.get(0), "nearest first");
        Set<String> seen = new HashSet<>();
        int last = 0;
        for (int[] c : cols) {
            int d = Math.abs(c[0] - 10) + Math.abs(c[1] + 5);
            assertTrue(d >= last, "sorted by distance");
            last = d;
            assertTrue(Math.abs(c[0] - 10) <= 2 && Math.abs(c[1] + 5) <= 2);
            assertTrue(seen.add(c[0] + "," + c[1]), "each column once");
        }
        assertEquals(1, columns(0, 0, 0).size());
        assertArrayEquals(new int[]{5, 6, 3}, centre(5, 5, 3, 0, 1, 0));
    }
}
