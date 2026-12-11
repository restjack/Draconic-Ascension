package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.laserdrill.LaserDrillMath.P;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** #375: the Crystal Laser Drill's numbers, area, break times and size cap (part 1); vein limits, tunnel shape, Ore only, settings, range and the low-energy line (part 2). */
class LaserDrillMathTest {
    private static final LaserDrillMath.Tuning U = LaserDrillMath.Tuning.DEFAULT;

    @Test
    void numbersPerTierAsThePlanSays() {
        int[] width = {3, 5, 7, 9}, range = {12, 16, 24, 32};
        long[] cost = {600, 900, 1_400, 2_000}, cap = {1_000_000, 4_000_000, 16_000_000, 64_000_000};
        for (int t = 0; t < 4; t++) {
            assertEquals(width[t], 2 * LaserDrillMath.maxRadius(U, t) + 1, "width, tier " + t);
            assertEquals(range[t], LaserDrillMath.range(U, t));
            assertEquals(cost[t], LaserDrillMath.cost(U, t, false));
            assertEquals(0, LaserDrillMath.cost(U, t, true), "creative is free");
            assertEquals(cap[t], LaserDrillMath.capacity(U, t));
            assertEquals(cap[t] / 100, LaserDrillMath.receive(U, t), "fills in 100 ticks");
        }
        assertArrayEquals(new int[]{2, 3, 4, 5}, LaserDrillMath.GRID);
        assertEquals(LaserDrillMath.CHAOTIC, LaserDrillMath.tier(99));
        assertEquals(0, LaserDrillMath.tier(-3));
    }

    @Test
    void sizeComesFromTheAoeModuleCappedByTier() {
        assertEquals(0, LaserDrillMath.radius(U, 0, 0, -1), "no AOE module: 1x1");
        assertEquals(1, LaserDrillMath.radius(U, 0, 1, -1), "Draconium AOE in a Drake drill: 3x3");
        assertEquals(1, LaserDrillMath.radius(U, 0, 5, -1), "a Drake drill stays at 3x3");
        assertEquals(4, LaserDrillMath.radius(U, 3, 5, -1), "Chaotic AOE (11x11) capped to 9x9");
        assertEquals(2, LaserDrillMath.radius(U, 3, 5, 2), "the grid slider picks a smaller one");
        assertEquals(1, LaserDrillMath.radius(U, 1, 1, 3), "the slider can't pass the module");
        LaserDrillMath.Tuning even = new LaserDrillMath.Tuning(new int[]{4, 4, 4, 4}, U.range(), U.speed(), U.energyPerBlock(),
                U.capacity(), U.receive(), U.ticksPerHardness(), false, U.veinLimit());
        assertEquals(1, LaserDrillMath.maxRadius(even, 0), "an even width rounds down");
    }

    @Test
    void breakTicksFollowHardnessSpeedAndModules() {
        assertEquals(9, LaserDrillMath.breakTicks(U, 0, 1.5F, 0), "stone at Drake");
        assertEquals(18, LaserDrillMath.breakTicks(U, 0, 3F, 0), "deepslate at Drake");
        assertEquals(300, LaserDrillMath.breakTicks(U, 0, 50F, 0), "obsidian at Drake: 15 s");
        assertEquals(75, LaserDrillMath.breakTicks(U, 3, 50F, 0), "obsidian at Chaotic: 3.75 s");
        assertEquals(120, LaserDrillMath.breakTicks(U, 0, 50F, 1.5), "a Chaotic Speed module: x2.5");
        assertEquals(LaserDrillMath.MIN_TICKS, LaserDrillMath.breakTicks(U, 0, 0F, 0), "instant blocks still take a moment");
        assertEquals(LaserDrillMath.MIN_TICKS, LaserDrillMath.breakTicks(U, 3, 0.5F, 8), "never below the floor");
        assertTrue(LaserDrillMath.breakTicks(U, 1, 1.5F, 0) < LaserDrillMath.breakTicks(U, 0, 1.5F, 0), "Wyvern is faster");
    }

    @Test
    void crackStages() {
        assertEquals(0, LaserDrillMath.stage(0, 10));
        assertEquals(4, LaserDrillMath.stage(4.5, 10));
        assertEquals(9, LaserDrillMath.stage(9.99, 10));
        assertEquals(9, LaserDrillMath.stage(50, 10));
        assertEquals(9, LaserDrillMath.stage(1, 0));
    }

    @Test
    void areaIsCentredInTheFacePlane() {
        P hit = new P(10, 64, -5);
        List<P> one = LaserDrillMath.area(hit, 1, true, 0, 1);
        assertEquals(List.of(hit), one, "1x1 is the hit block");

        List<P> top = LaserDrillMath.area(hit, 1, true, 1, 1);
        assertEquals(9, top.size());
        assertEquals(hit, top.getFirst(), "hit block first");
        for (P p : top) {
            assertEquals(64, p.y(), "top face: one layer at the hit height");
            assertTrue(Math.abs(p.x() - 10) <= 1 && Math.abs(p.z() + 5) <= 1);
        }
        assertEquals(9, new HashSet<>(top).size(), "no repeats");

        // a wall facing north (z negative): the square is in x and y, depth goes +z, into the wall
        List<P> wall = LaserDrillMath.area(hit, 2, false, 2, 3);
        assertEquals(75, wall.size());
        Set<Integer> zs = new HashSet<>();
        for (P p : wall) {
            zs.add(p.z());
            assertTrue(Math.abs(p.x() - 10) <= 2 && Math.abs(p.y() - 64) <= 2);
        }
        assertEquals(Set.of(-5, -4, -3), zs);

        // a face pointing east (x positive): depth goes -x
        Set<Integer> xs = new HashSet<>();
        for (P p : LaserDrillMath.area(hit, 0, true, 1, 2)) xs.add(p.x());
        assertEquals(Set.of(10, 9), xs);
    }

    // ------------------------------------------------------------------ part 2: modes and settings

    /** A solid block of 10x10x10 around the origin. */
    private static boolean solid(P q) {
        return Math.abs(q.x()) < 5 && Math.abs(q.y()) < 5 && Math.abs(q.z()) < 5;
    }

    @Test
    void veinLimitsByTier() {
        int[] limit = {16, 32, 64, 128};
        for (int t = 0; t < 4; t++) {
            assertEquals(limit[t], LaserDrillMath.veinLimit(U, t), "tier " + t);
            List<P> v = LaserDrillMath.vein(new P(0, 0, 0), LaserDrillMathTest::solid, LaserDrillMath.veinLimit(U, t));
            assertEquals(limit[t], v.size(), "a big vein stops at the limit, tier " + t);
            assertEquals(new P(0, 0, 0), v.getFirst(), "the aimed block first");
            assertEquals(v.size(), new HashSet<>(v).size(), "no repeats");
        }
        // nearest first: the first 27 of a big vein are the 3x3x3 around the start
        for (P q : LaserDrillMath.vein(new P(0, 0, 0), LaserDrillMathTest::solid, 27))
            assertTrue(Math.abs(q.x()) <= 1 && Math.abs(q.y()) <= 1 && Math.abs(q.z()) <= 1, "near first: " + q);
        LaserDrillMath.Tuning big = new LaserDrillMath.Tuning(U.maxSize(), U.range(), U.speed(), U.energyPerBlock(), U.capacity(), U.receive(),
                U.ticksPerHardness(), false, new int[]{0, 5000, 7, 7});
        assertEquals(1, LaserDrillMath.veinLimit(big, 0), "at least one block");
        assertEquals(LaserDrillMath.MAX_VEIN, LaserDrillMath.veinLimit(big, 1), "capped");
    }

    @Test
    void veinFollowsEdgesAndCornersOnly() {
        // a diagonal line of ore: joined by corners
        Set<P> ore = Set.of(new P(0, 0, 0), new P(1, 1, 1), new P(2, 2, 2), new P(5, 5, 5));
        List<P> v = LaserDrillMath.vein(new P(0, 0, 0), ore::contains, 16);
        assertEquals(Set.of(new P(0, 0, 0), new P(1, 1, 1), new P(2, 2, 2)), new HashSet<>(v), "corners join; a far ore does not");
        assertEquals(List.of(), LaserDrillMath.vein(new P(9, 9, 9), ore::contains, 16), "not on an ore: nothing");
        assertEquals(List.of(), LaserDrillMath.vein(new P(0, 0, 0), ore::contains, 0), "limit 0: nothing");
    }

    @Test
    void tunnelShape() {
        P start = new P(10, 64, -5);
        // a wall facing north (z negative): the tunnel goes +z, a 3x3 across it
        for (int k = 0; k < 4; k++) {
            List<P> layer = LaserDrillMath.tunnelLayer(start, 2, false, 1, k);
            assertEquals(9, layer.size());
            assertEquals(new P(10, 64, -5 + k), layer.getFirst(), "the line's block first");
            for (P q : layer) {
                assertEquals(-5 + k, q.z(), "one layer, k = " + k);
                assertTrue(Math.abs(q.x() - 10) <= 1 && Math.abs(q.y() - 64) <= 1);
            }
        }
        // the top of a block (y positive): the tunnel goes down
        assertEquals(new P(10, 61, -5), LaserDrillMath.tunnelLayer(start, 1, true, 0, 3).getFirst());
        assertEquals(0, LaserDrillMath.tunnelIndex(start, 2, false, 1, 16, start));
        assertEquals(7, LaserDrillMath.tunnelIndex(start, 2, false, 1, 16, new P(11, 63, 2)), "inside, a corner of layer 7");
        assertEquals(-1, LaserDrillMath.tunnelIndex(start, 2, false, 1, 16, new P(12, 64, 0)), "beside the tunnel");
        assertEquals(-1, LaserDrillMath.tunnelIndex(start, 2, false, 1, 16, new P(10, 64, -6)), "before its start");
        assertEquals(-1, LaserDrillMath.tunnelIndex(start, 2, false, 1, 16, new P(10, 64, 11)), "past its end");
        assertEquals(15, LaserDrillMath.tunnelIndex(start, 2, false, 1, 16, new P(10, 64, 10)), "the last layer");
        // length steps of 8, 8 to 64
        assertEquals(24, LaserDrillMath.stepLength(16, 1));
        assertEquals(8, LaserDrillMath.stepLength(8, -1));
        assertEquals(64, LaserDrillMath.stepLength(64, 1));
    }

    @Test
    void oreOnlyKeepsOres() {
        assertTrue(LaserDrillMath.keeps(LaserDrillMath.ORE, true));
        assertFalse(LaserDrillMath.keeps(LaserDrillMath.ORE, false), "Ore only leaves stone");
        for (int m : new int[]{LaserDrillMath.AREA, LaserDrillMath.VEIN, LaserDrillMath.TUNNEL}) {
            assertTrue(LaserDrillMath.keeps(m, false), "mode " + m + " keeps stone");
            assertTrue(LaserDrillMath.keeps(m, true));
        }
    }

    @Test
    void settingsClampAndStep() {
        LaserDrillMath.Settings d = LaserDrillMath.Settings.DEFAULT;
        assertEquals(LaserDrillMath.AREA, d.mode());
        assertTrue(d.keepFloor(), "keep floor is on by default");
        assertEquals(100, d.volume());
        assertEquals(1, d.depth());
        assertEquals(LaserDrillMath.AREA, d.with(LaserDrillMath.K_MODE, 9).mode(), "a bad mode is Area");
        assertEquals(LaserDrillMath.VEIN, d.with(LaserDrillMath.K_MODE, 2).mode());
        assertEquals(3, d.with(LaserDrillMath.K_DEPTH, 7).depth());
        assertEquals(1, d.with(LaserDrillMath.K_DEPTH, -2).depth());
        assertFalse(d.with(LaserDrillMath.K_FLOOR, 0).keepFloor());
        assertEquals(0, d.with(LaserDrillMath.K_VOLUME, -5).volume());
        assertEquals(d, d.with(LaserDrillMath.K_FILTER, 1), "Filter changes nothing yet");
        assertEquals(40, new LaserDrillMath.Settings(0, 1, 37, 0, true, 100).clamped().length(), "rounded to a step of 8");
        // the Depth slice is the length in Tunnel mode, and each keeps its own
        LaserDrillMath.Settings t = d.with(LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL).withDepthSlice(32);
        assertEquals(32, t.length());
        assertEquals(1, t.depth(), "depth kept");
        assertEquals(LaserDrillMath.TUNNEL, LaserDrillMath.nextMode(LaserDrillMath.AREA, -1), "wraps");
        assertEquals(90, LaserDrillMath.stepVolume(100, -1));
        assertEquals(100, LaserDrillMath.stepVolume(100, 1));
    }

    @Test
    void rangeSetting() {
        assertEquals(12, LaserDrillMath.range(U, 0, 0), "0 is the full range");
        assertEquals(8, LaserDrillMath.range(U, 0, 8));
        assertEquals(12, LaserDrillMath.range(U, 0, 40), "never past the tier");
        assertEquals(8, LaserDrillMath.stepRange(U, 0, 12, -1));
        assertEquals(4, LaserDrillMath.stepRange(U, 0, 4, -1), "one step is the least");
        assertEquals(0, LaserDrillMath.stepRange(U, 0, 8, 1), "back to full is kept as 0");
        assertEquals(28, LaserDrillMath.stepRange(U, 3, 32, -1));
    }

    @Test
    void lowEnergyLine() {
        assertTrue(LaserDrillMath.low(99, 1000));
        assertFalse(LaserDrillMath.low(100, 1000), "10% is not below 10%");
        assertFalse(LaserDrillMath.low(0, 0), "no store, no warning");
        assertTrue(LaserDrillMath.low(6_399_999, 64_000_000));
    }

    // ------------------------------------------------------------------ part 3

    @Test
    void magnetAndChestSettings() {
        LaserDrillMath.Settings d = LaserDrillMath.Settings.DEFAULT;
        assertTrue(d.magnet(), "Magnet on by default");
        assertTrue(d.chest(), "Chest on by default");
        assertFalse(d.with(LaserDrillMath.K_MAGNET, 0).magnet());
        assertTrue(d.with(LaserDrillMath.K_MAGNET, 0).chest(), "the other stays");
        assertFalse(d.with(LaserDrillMath.K_CHEST, 0).chest());
        LaserDrillMath.Settings old = new LaserDrillMath.Settings(1, 2, 24, 8, false, 50);
        assertTrue(old.magnet() && old.chest(), "part 2's six settings read Magnet and Chest as on");
        LaserDrillMath.Settings off = d.with(LaserDrillMath.K_MAGNET, 0).with(LaserDrillMath.K_DEPTH, 3).with(LaserDrillMath.K_MODE, 3).withDepthSlice(40);
        assertFalse(off.magnet(), "other changes keep Magnet off");
    }

    @Test
    void rangeModules() {
        assertEquals(4, LaserDrillMath.rangeBonus(1));
        assertEquals(12, LaserDrillMath.rangeBonus(3));
        assertEquals(0, LaserDrillMath.rangeBonus(-1));
        assertEquals(20, LaserDrillMath.maxRange(U, 1, 4), "Wyvern 16 + 4");
        assertEquals(LaserDrillMath.MAX_RANGE, LaserDrillMath.maxRange(U, 3, 100), "never past 64");
        assertEquals(20, LaserDrillMath.range(U, 1, 0, 4), "full with the module");
        assertEquals(18, LaserDrillMath.range(U, 1, 18, 4));
        assertEquals(16, LaserDrillMath.range(U, 1, 18, 0), "without, the tier caps it");
        assertEquals(0, LaserDrillMath.stepRange(U, 1, 4, 16, 1), "16 + a step is the full 20, kept as 0");
        assertEquals(16, LaserDrillMath.stepRange(U, 1, 8, 12, 1), "steps of 4 up to the new range");
        assertEquals(LaserDrillMath.stepRange(U, 1, 12, -1), LaserDrillMath.stepRange(U, 1, 0, 12, -1), "no bonus is part 2's step");
    }

    @Test
    void efficiencyModules() {
        assertEquals(600, LaserDrillMath.cost(U, 0, false, 0));
        assertEquals(510, LaserDrillMath.cost(U, 0, false, 1), "-15%");
        assertEquals(1_400, LaserDrillMath.cost(U, 3, false, 2), "-30% of 2,000");
        assertEquals(1_100, LaserDrillMath.cost(U, 3, false, 3), "-45%");
        assertEquals(1_100, LaserDrillMath.cost(U, 3, false, 9), "never past -45%");
        assertEquals(0, LaserDrillMath.cost(U, 3, true, 3), "creative is free");
        assertEquals(600, LaserDrillMath.cost(U, 0, false, -2));
    }

    @Test
    void riftLinkReach() {
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        assertEquals(LaserDrillMath.Reach.OK, LaserDrillMath.reach(x, 0, false, true, 64 * 64));
        assertEquals(LaserDrillMath.Reach.TOO_FAR, LaserDrillMath.reach(x, 0, false, true, 64 * 64 + 1));
        assertEquals(LaserDrillMath.Reach.OTHER_DIMENSION, LaserDrillMath.reach(x, 0, false, false, 1));
        assertEquals(LaserDrillMath.Reach.OK, LaserDrillMath.reach(x, 1, false, true, 256 * 256));
        assertEquals(LaserDrillMath.Reach.TOO_FAR, LaserDrillMath.reach(x, 1, false, true, 300 * 300));
        assertEquals(LaserDrillMath.Reach.OK, LaserDrillMath.reach(x, 2, false, true, 1e12), "Draconic: the whole dimension");
        assertEquals(LaserDrillMath.Reach.OTHER_DIMENSION, LaserDrillMath.reach(x, 2, false, false, 0));
        assertEquals(LaserDrillMath.Reach.OK, LaserDrillMath.reach(x, 3, false, false, 0), "Chaotic: any dimension");
        assertEquals(LaserDrillMath.Reach.OK, LaserDrillMath.reach(x, 1, true, false, 0), "a Rift Vault from Wyvern up, anywhere");
        assertEquals(LaserDrillMath.Reach.OTHER_DIMENSION, LaserDrillMath.reach(x, 0, true, false, 0), "not from a Drake drill");
        assertEquals(0, LaserDrillMath.linkFee(x, false, true, 64), "same dimension is free");
        assertEquals(0, LaserDrillMath.linkFee(x, true, false, 64), "a Rift Vault is free");
        assertEquals(50 * 64, LaserDrillMath.linkFee(x, false, false, 64));
    }

    @Test
    void smeltXp() {
        assertEquals(0, LaserDrillMath.smeltXp(0.1F, 1, 0.5), "0.1 with a roll of 0.5: none");
        assertEquals(1, LaserDrillMath.smeltXp(0.1F, 1, 0.05), "0.1 with a roll of 0.05: one");
        assertEquals(7, LaserDrillMath.smeltXp(0.7F, 10, 0.99), "whole points always");
        assertEquals(0, LaserDrillMath.smeltXp(-1F, 3, 0));
    }
}
