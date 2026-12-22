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
        assertArrayEquals(new int[]{4, 5, 7, 8}, LaserDrillMath.GRID, "#400: Drake 4x4, Wyvern 5x5, Draconic 7x7, Chaotic 8x8");
        for (int t = 1; t < 4; t++) assertTrue(LaserDrillMath.GRID[t] >= LaserDrillMath.GRID[t - 1], "grids never shrink up the tiers");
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

    /** #412: each tier's size cap, and the Creative drill's own 15x15 (not Chaotic's 9x9). */
    @Test
    void creativeDrillHasItsOwnSizeCap() {
        int[] width = {3, 5, 7, 9};
        for (int t = 0; t < 4; t++) {
            assertEquals(width[t], LaserDrillMath.maxWidth(U, t, false), "tier " + t);
            assertEquals(LaserDrillMath.maxRadius(U, t), LaserDrillMath.maxRadius(U, t, false), "the old call is the same, tier " + t);
            assertEquals(LaserDrillMath.radius(U, t, 5, -1), LaserDrillMath.radius(U, t, false, 5, -1), "tier " + t);
            assertEquals(15, LaserDrillMath.maxWidth(U, t, true), "Creative, whatever tier it counts as: " + t);
        }
        assertEquals(15, LaserDrillMath.CREATIVE_SIZE);
        assertTrue(LaserDrillMath.CREATIVE_SIZE <= LaserDrillMath.MAX_SIZE);
        // its built-in AOE module reaches the cap, though Draconic's best module (Chaotic, 11x11) is radius 5
        assertEquals(7, LaserDrillMath.radius(U, 3, true, 5, -1), "built-in AOE on: 15x15");
        assertEquals(7, LaserDrillMath.radius(U, 3, true, 1, -1), "any AOE reading counts as the built-in one");
        assertEquals(0, LaserDrillMath.radius(U, 3, true, 0, -1), "built-in AOE switched off: 1x1");
        assertEquals(3, LaserDrillMath.radius(U, 3, true, 5, 3), "the C screen slider picks 7x7");
        assertEquals(7, LaserDrillMath.radius(U, 3, true, 5, 99), "the slider can't pass 15x15");
        assertEquals(4, LaserDrillMath.radius(U, 3, false, 5, -1), "a Chaotic drill stays at 9x9");
        // a config with a bigger Chaotic size still leaves the Creative drill at its own cap
        LaserDrillMath.Tuning big = new LaserDrillMath.Tuning(new int[]{15, 15, 15, 15}, U.range(), U.speed(), U.energyPerBlock(),
                U.capacity(), U.receive(), U.ticksPerHardness(), false, U.veinLimit());
        assertEquals(15, LaserDrillMath.maxWidth(big, 3, true));
        assertEquals(5, LaserDrillMath.radius(big, 3, false, 5, -1), "a normal drill is still held by its module");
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
        assertFalse(d.with(LaserDrillMath.K_FLOOR, 0).keepFloor());
        assertEquals(0, d.with(LaserDrillMath.K_VOLUME, -5).volume());
        assertEquals(d, d.with(LaserDrillMath.K_FILTER, 1), "Filter on / off is kept with the filter (part 4), not here");
        assertEquals(40, new LaserDrillMath.Settings(0, 1, 37, 0, true, 100).clamped().length(), "rounded to a step of 8");
        // #473: the Length key is the tunnel length alone
        LaserDrillMath.Settings t = d.with(LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL).with(LaserDrillMath.K_LENGTH, 32);
        assertEquals(32, t.length());
        assertEquals(LaserDrillMath.DEPTH, t.depth(), "depth stays 1");
        assertEquals(LaserDrillMath.TUNNEL, LaserDrillMath.nextMode(LaserDrillMath.AREA, -1), "wraps");
        assertEquals(90, LaserDrillMath.stepVolume(100, -1));
        assertEquals(100, LaserDrillMath.stepVolume(100, 1));
    }

    @Test
    void rangeSetting() {
        assertEquals(12, LaserDrillMath.range(U, 0, 0), "0 is the full range");
        assertEquals(8, LaserDrillMath.range(U, 0, 8));
        assertEquals(12, LaserDrillMath.range(U, 0, 40), "never past the tier");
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
        LaserDrillMath.Settings off = d.with(LaserDrillMath.K_MAGNET, 0).with(LaserDrillMath.K_MODE, 3).with(LaserDrillMath.K_LENGTH, 40);
        assertFalse(off.magnet(), "other changes keep Magnet off");
    }

    @Test
    void rangeModules() {
        assertEquals(2, LaserDrillMath.rangeBlocks(0), "#400: Drake +2");
        assertEquals(4, LaserDrillMath.rangeBlocks(1));
        assertEquals(8, LaserDrillMath.rangeBlocks(2));
        assertEquals(12, LaserDrillMath.rangeBlocks(3));
        assertEquals(2, LaserDrillMath.rangeBlocks(-1), "clamped to Drake");
        assertEquals(14, LaserDrillMath.maxRange(U, 0, 2), "Drake 12 + a Drake Range module");
        assertEquals(20, LaserDrillMath.maxRange(U, 1, 4), "Wyvern 16 + 4");
        assertEquals(LaserDrillMath.MAX_RANGE, LaserDrillMath.maxRange(U, 3, 100), "never past 64");
        assertEquals(20, LaserDrillMath.range(U, 1, 0, 4), "full with the module");
        assertEquals(18, LaserDrillMath.range(U, 1, 18, 4));
        assertEquals(16, LaserDrillMath.range(U, 1, 18, 0), "without, the tier caps it");
    }

    @Test
    void efficiencyModules() {
        assertArrayEquals(new int[]{8, 15, 30, 45}, LaserDrillMath.EFFICIENCY_PERCENTS, "#400: plain percent, Drake -8% to Chaotic -45%");
        assertEquals(600, LaserDrillMath.cost(U, 0, false, 0));
        assertEquals(552, LaserDrillMath.cost(U, 0, false, LaserDrillMath.efficiencyPercent(0)), "Drake -8%");
        assertEquals(510, LaserDrillMath.cost(U, 0, false, 15), "-15%");
        assertEquals(1_400, LaserDrillMath.cost(U, 3, false, 30), "-30% of 2,000");
        assertEquals(1_100, LaserDrillMath.cost(U, 3, false, 45), "-45%");
        assertEquals(1_100, LaserDrillMath.cost(U, 3, false, 45 + 30 + 8), "never past -45%");
        assertEquals(0, LaserDrillMath.cost(U, 3, true, 45), "creative is free");
        assertEquals(600, LaserDrillMath.cost(U, 0, false, -2));
    }

    @Test
    void riftLinkReach() {
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        LaserDrillMath.Reach ok = LaserDrillMath.Reach.OK, far = LaserDrillMath.Reach.TOO_FAR, other = LaserDrillMath.Reach.OTHER_DIMENSION;
        // #608 round 2: no distance limit; Drake and Wyvern their own dimension, Draconic and Chaotic any
        assertArrayEquals(new int[]{0, 0, 0, 0}, x.linkRange(), "no distance limit by default");
        for (int t = 0; t < 4; t++) assertEquals(ok, LaserDrillMath.reach(x, t, false, true, 1e12), "tier " + t + ": anywhere in the dimension");
        assertEquals(other, LaserDrillMath.reach(x, 0, false, false, 0), "Drake: not another dimension");
        assertEquals(other, LaserDrillMath.reach(x, 1, false, false, 0), "Wyvern: not another dimension");
        assertEquals(ok, LaserDrillMath.reach(x, 2, false, false, 0), "Draconic: any dimension");
        assertEquals(ok, LaserDrillMath.reach(x, 3, false, false, 0), "Chaotic: any dimension");
        assertEquals(LaserDrillMath.LinkDimensions.ANY_WITH_FEE, LaserDrillMath.dimensions(x, 2));
        // a Rift Vault from anywhere, every tier (#608), unless the config's linkVaultAnywhere is off for it
        assertEquals(ok, LaserDrillMath.reach(x, 0, true, false, 0), "Drake: a Rift Vault in another dimension");
        assertEquals(ok, LaserDrillMath.reach(x, 0, true, true, 1e9), "Drake: a Rift Vault far away");
        LaserDrillMath.Extras off = new LaserDrillMath.Extras(new int[]{64, 0, 0, 0}, x.crossDimensionFee(), false, x.pingRange(), x.pingCost(),
                new boolean[]{false, true, true, true});
        assertEquals(other, LaserDrillMath.reach(off, 0, true, false, 0), "Drake off: by the chest rules, not another dimension");
        assertEquals(far, LaserDrillMath.reach(off, 0, true, true, 65 * 65), "Drake off, a server limit of 64: too far");
        assertEquals(ok, LaserDrillMath.reach(off, 1, true, false, 0), "Wyvern still anywhere");
        // a server's own limit: blocks in the same dimension only; -1 (old files) is no limit
        LaserDrillMath.Extras lim = new LaserDrillMath.Extras(new int[]{64, -1, 100, 0}, 50, false);
        assertEquals(ok, LaserDrillMath.reach(lim, 0, false, true, 64 * 64));
        assertEquals(far, LaserDrillMath.reach(lim, 0, false, true, 64 * 64 + 1));
        assertEquals(ok, LaserDrillMath.reach(lim, 1, false, true, 1e12), "-1 = no limit");
        assertEquals(other, LaserDrillMath.reach(lim, 1, false, false, 0), "-1 no longer means any dimension");
        assertEquals(ok, LaserDrillMath.reach(lim, 2, false, false, 0), "the limit doesn't count across dimensions");
        assertEquals(64, LaserDrillMath.limit(lim, 0));
        assertEquals(0, LaserDrillMath.limit(lim, 1));
        // the fee: Draconic pays it when crossing, Chaotic doesn't; never in the same dimension or to a Rift Vault
        assertEquals(0, LaserDrillMath.linkFee(x, 2, false, true, 64), "same dimension is free");
        assertEquals(0, LaserDrillMath.linkFee(x, 2, true, false, 64), "a Rift Vault is free");
        assertEquals(50 * 64, LaserDrillMath.linkFee(x, 2, false, false, 64), "Draconic to another dimension");
        assertEquals(0, LaserDrillMath.linkFee(x, 3, false, false, 64), "Chaotic: no fee");
        var dims = x.withDimensions(LaserDrillMath.LinkDimensions.ANY_WITH_FEE, LaserDrillMath.LinkDimensions.SAME,
                LaserDrillMath.LinkDimensions.ANY, LaserDrillMath.LinkDimensions.SAME);
        assertEquals(ok, LaserDrillMath.reach(dims, 0, false, false, 0), "a server can open Drake to every dimension");
        assertEquals(50, LaserDrillMath.linkFee(dims, 0, false, false, 1), "with the fee");
        assertEquals(0, LaserDrillMath.linkFee(dims, 2, false, false, 1));
        assertEquals(other, LaserDrillMath.reach(dims, 3, false, false, 0));
        assertEquals(LaserDrillMath.LinkDimensions.SAME, LaserDrillMath.dimensions(x.withDimensions((LaserDrillMath.LinkDimensions[]) null), 0),
                "unset: the default");
    }

    @Test
    void smeltXp() {
        assertEquals(0, LaserDrillMath.smeltXp(0.1F, 1, 0.5), "0.1 with a roll of 0.5: none");
        assertEquals(1, LaserDrillMath.smeltXp(0.1F, 1, 0.05), "0.1 with a roll of 0.05: one");
        assertEquals(7, LaserDrillMath.smeltXp(0.7F, 10, 0.99), "whole points always");
        assertEquals(0, LaserDrillMath.smeltXp(-1F, 3, 0));
    }

    // ------------------------------------------------------------------ part 3b

    @Test
    void lightFillAndTankSettings() {
        LaserDrillMath.Settings d = LaserDrillMath.Settings.DEFAULT;
        assertTrue(d.light(), "Light on by default");
        assertEquals(1, d.fill(), "Fill: cobblestone by default");
        assertEquals(LaserDrillMath.TANK_FLUIDS, d.tank(), "Tank: fluids by default");
        LaserDrillMath.Settings old = new LaserDrillMath.Settings(1, 2, 24, 8, false, 50, false, false);
        assertTrue(old.light() && old.fill() == 1 && old.tank() == LaserDrillMath.TANK_FLUIDS, "part 3a's eight settings read 3b's defaults");
        assertFalse(old.magnet() || old.chest(), "and keep their own");
        assertFalse(d.with(LaserDrillMath.K_LIGHT, 0).light());
        assertEquals(4, d.with(LaserDrillMath.K_FILL, 4).fill());
        assertEquals(LaserDrillMath.TANK_XP, d.with(LaserDrillMath.K_TANK, 2).tank());
        assertEquals(LaserDrillMath.FILL_BLOCKS.length, d.with(LaserDrillMath.K_FILL, 99).fill(), "clamped to the list");
        assertEquals(0, d.with(LaserDrillMath.K_FILL, -3).fill(), "below the list: off");
        assertEquals(LaserDrillMath.TANK_FLUIDS, d.with(LaserDrillMath.K_TANK, 7).tank(), "an unknown tank mode reads as fluids");
        LaserDrillMath.Settings kept = d.with(LaserDrillMath.K_LIGHT, 0).with(LaserDrillMath.K_TANK, 0).with(LaserDrillMath.K_MODE, 3).with(LaserDrillMath.K_LENGTH, 40);
        assertFalse(kept.light(), "other changes keep Light off");
        assertEquals(0, kept.tank(), "and Tank off");
    }

    @Test
    void settingKeysAndSteps() {
        assertEquals(LaserDrillMath.KEYS, LaserDrillMath.KEY_NAMES.length);
        assertEquals(new HashSet<>(java.util.Arrays.asList(LaserDrillMath.KEY_NAMES)).size(), LaserDrillMath.KEYS, "each key its own name");
        assertEquals(2, LaserDrillMath.K_LENGTH, "#473: the old Depth number is the tunnel length (sent numbers never change)");
        assertEquals(3, LaserDrillMath.K_RANGE, "#473: Range keeps its number, retired");
        assertEquals(1, LaserDrillMath.stepFill(0, 1));
        assertEquals(0, LaserDrillMath.stepFill(LaserDrillMath.FILL_BLOCKS.length, 1), "wraps to off");
        assertEquals(LaserDrillMath.FILL_BLOCKS.length, LaserDrillMath.stepFill(0, -1), "back from off: the last block");
        assertEquals(LaserDrillMath.TANK_OFF, LaserDrillMath.stepTank(LaserDrillMath.TANK_XP, 1));
        assertEquals(LaserDrillMath.TANK_XP, LaserDrillMath.stepTank(LaserDrillMath.TANK_OFF, -1));
        assertNull(LaserDrillMath.fillBlock(0));
        assertEquals("minecraft:cobblestone", LaserDrillMath.fillBlock(1));
        assertNull(LaserDrillMath.fillBlock(LaserDrillMath.FILL_BLOCKS.length + 1));
    }

    @Test
    void lightPlacer() {
        assertEquals(0, LaserDrillMath.lightAt(0, new int[]{0, 0, 0, 0, 0, 0}));
        assertEquals(11, LaserDrillMath.lightAt(0, new int[]{0, 12, 0, 3, 0, 0}), "a lit neighbour counts, one less");
        assertEquals(14, LaserDrillMath.lightAt(14, new int[]{15, 0, 0, 0, 0, 0}));
        assertTrue(LaserDrillMath.dark(7));
        assertFalse(LaserDrillMath.dark(8), "8 is not dark");
        List<P> torches = List.of(new P(0, 0, 0));
        assertFalse(LaserDrillMath.spaced(torches, new P(0, 0, 5)), "5 blocks is too close");
        assertTrue(LaserDrillMath.spaced(torches, new P(0, 0, 6)), "6 blocks is far enough");
        assertFalse(LaserDrillMath.spaced(torches, new P(3, 3, 3)), "about 5.2 straight: too close");
        assertTrue(LaserDrillMath.spaced(List.of(), new P(0, 0, 0)), "no torches yet");
    }

    @Test
    void fillRingAroundATunnelLayer() {
        P start = new P(0, 64, 0);
        List<P> one = LaserDrillMath.tunnelRing(start, 2, false, 0, 3); // a 1x1 tunnel going +z, layer 3 at z 3
        assertEquals(Set.of(new P(-1, 64, 3), new P(1, 64, 3), new P(0, 63, 3), new P(0, 65, 3)), new HashSet<>(one));
        List<P> three = LaserDrillMath.tunnelRing(start, 2, false, 1, 0);
        assertEquals(12, new HashSet<>(three).size(), "3x3: three on each side, no corners");
        Set<P> layer = new HashSet<>(LaserDrillMath.tunnelLayer(start, 2, false, 1, 0));
        for (P q : three) {
            assertFalse(layer.contains(q), "the ring is outside the tunnel: " + q);
            assertEquals(0, q.z(), "in the layer's plane");
            int a = Math.abs(q.x()), b = Math.abs(q.y() - 64);
            assertTrue(a == 2 && b <= 1 || b == 2 && a <= 1, "one block outside the square, no corner: " + q);
        }
        List<P> down = LaserDrillMath.tunnelRing(start, 1, true, 0, 2); // straight down from a top face
        assertEquals(Set.of(new P(-1, 62, 0), new P(1, 62, 0), new P(0, 62, -1), new P(0, 62, 1)), new HashSet<>(down));
    }

    @Test
    void xpIntoATankAndThePing() {
        assertEquals(7, LaserDrillMath.xpToTank(7, 0, 100));
        assertEquals(3, LaserDrillMath.xpToTank(7, 97, 100), "only the room left");
        assertEquals(0, LaserDrillMath.xpToTank(7, 100, 100), "full: all to the player");
        assertEquals(0, LaserDrillMath.xpToTank(7, 150, 100), "over the cap (a smaller config): none");
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        int[] reach = {8, 16, 24, 32};
        for (int t = 0; t < 4; t++) assertEquals(reach[t], LaserDrillMath.pingRange(x, t));
        assertEquals(10_000, x.pingCost());
        LaserDrillMath.Extras three = new LaserDrillMath.Extras(new int[]{1, 2, 3, 4}, 7, true);
        assertArrayEquals(reach, three.pingRange(), "part 3a's three numbers keep the ping's defaults");
        assertEquals(48, LaserDrillMath.pingRange(new LaserDrillMath.Extras(x.linkRange(), 0, false, new int[]{99, 0, 0, 0}, 0), 0), "at most 48");
        P c = new P(0, 0, 0);
        List<P> near = LaserDrillMath.nearest(List.of(new P(5, 0, 0), new P(1, 0, 0), new P(0, 3, 0)), c, 2);
        assertEquals(List.of(new P(1, 0, 0), new P(0, 3, 0)), near, "nearest first, cut at the limit");
    }

    /** #396: "blocks left" on the mining bar only while a dig is running; #402: the short lines. */
    @Test
    void blocksLeftOnlyWhileDigging() throws java.io.IOException {
        assertFalse(LaserDrillMath.showLeft(0), "aimed at nothing: no \"0 blocks left\"");
        assertFalse(LaserDrillMath.showLeft(-1));
        assertTrue(LaserDrillMath.showLeft(1));
        assertTrue(LaserDrillMath.showLeft(15));
        var lang = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
                java.nio.file.Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        String digging = lang.get("msg.draconicascension.laser_drill.bar").getAsString();
        String left = lang.get("msg.draconicascension.laser_drill.bar.left").getAsString();
        String summary = lang.get("msg.draconicascension.laser_drill.bar.summary").getAsString();
        assertTrue(digging.startsWith(left + " · "), "#402: the dig line is the count, then the energy a block: " + digging);
        assertEquals("%s blocks left", left);
        assertFalse(summary.contains("left"), "the summary has no count: " + summary);
        // #402: short lines; no "free in creative", no energy stored
        for (String k : new String[]{"bar", "bar.left", "bar.summary"}) {
            String v = lang.get("msg.draconicascension.laser_drill." + k).getAsString();
            assertFalse(v.contains("creative") || v.contains("stored"), v);
        }
        assertFalse(lang.has("msg.draconicascension.laser_drill.bar.creative"));
        assertFalse(lang.has("msg.draconicascension.laser_drill.bar.idle"));
        for (String to : new String[]{"to_feet", "to_ender", "to_inventory", "to_link"})
            assertTrue(lang.get("msg.draconicascension.laser_drill.bar." + to).getAsString().startsWith("drops: "), to);
        // the owner's example, "1x1 · range 32 · drops: feet": the longest summary stays short
        String longest = String.format(summary, String.format(lang.get("msg.draconicascension.laser_drill.bar.tunnel").getAsString(), 15, 15, 64),
                64, "drops: ender chest");
        assertTrue(longest.length() <= 56, "fits above the hotbar: " + longest);
    }

    // ------------------------------------------------------------------ #400: power for active modules

    private static final LaserDrillMath.ModuleCosts C = LaserDrillMath.ModuleCosts.DEFAULT;

    private static LaserDrillMath.Load load(int[] range, int fortune, boolean silk, boolean smelt, boolean magnet, boolean xp, int link, boolean filter, int speed) {
        return new LaserDrillMath.Load(range, fortune, silk, smelt, magnet, xp, link, filter, speed, false);
    }

    @Test
    void startingCostsAsTheIssueSays() {
        assertArrayEquals(new int[]{2, 5, 10, 15}, C.range(), "Range: Drake +2%, Wyvern +5%, Draconic +10%, Chaotic +15%");
        assertArrayEquals(new int[]{0, 10, 20, 30}, C.fortune());
        assertEquals(10, C.silk());
        assertEquals(25, C.smelt());
        assertEquals(5, C.magnet());
        assertEquals(5, C.xp());
        assertArrayEquals(new int[]{20, 10, 5, 0}, C.riftLink(), "#608 round 2: Rift Link by drill, high / medium / low / none");
        assertEquals(5, C.filter());
        assertEquals(10, C.speed());
        assertEquals(10, C.tankLink());
        assertEquals(10, C.freeze());
        assertEquals(5, C.fill());
        assertEquals(5, C.light());
        assertEquals(5, C.shears(), "#416: Shears +5%, as Magnet, XP and Filter");
        assertEquals(0, LaserDrillMath.extraPercent(C, LaserDrillMath.Load.NONE), "no modules, no extra");
    }

    @Test
    void shearsCostsAShareOfEveryBlock() {
        // #416: Shears on adds its +5%, like Magnet; off (not in the load) adds nothing
        LaserDrillMath.Load on = new LaserDrillMath.Load(new int[4], 0, false, false, false, false, 0, false, 0, true);
        assertEquals(5, LaserDrillMath.extraPercent(C, on));
        assertEquals(0, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, false, 0, false, 0)));
        assertEquals(10, LaserDrillMath.extraPercent(C, new LaserDrillMath.Load(new int[4], 0, false, false, true, false, 0, false, 0, true)),
                "with Magnet: 5 + 5");
        assertTrue(LaserDrillMath.switchable(LaserModules.SHEARS), "Shears can be switched off on the wheel");
    }

    @Test
    void powerTotalAndEfficiencyLast() {
        // the issue's example: Chaotic, Fortune III, Smelt, Rift Link (#608 round 2: free on Chaotic), Magnet = 160%;
        // with Chaotic Efficiency 88%
        LaserDrillMath.Load l = load(new int[4], 3, false, true, true, false, 4, false, 0);
        assertEquals(60, LaserDrillMath.extraPercent(C, l));
        assertEquals(3_200, LaserDrillMath.perBlock(2_000, 60, 0), "160% of 2,000");
        assertEquals(1_760, LaserDrillMath.perBlock(2_000, 60, 45), "Efficiency last: 3,200 less 45%");
        assertEquals(88, LaserDrillMath.perBlock(100, 60, 45), "88% of the base");
        // Efficiency comes off the total, not the base: 600 x 1.10 x 0.85 = 561, not 600 x 0.85 + 60
        assertEquals(561, LaserDrillMath.perBlock(600, 10, 15));
        assertEquals(LaserDrillMath.perBlock(600, 10, 45), LaserDrillMath.perBlock(600, 10, 99), "Efficiency capped at -45%");
        assertEquals(600, LaserDrillMath.perBlock(600, -5, -5), "nothing below zero");
        assertEquals(0, LaserDrillMath.perBlock(0, 70, 0), "creative (base 0) stays free");
    }

    @Test
    void eachModuleCost() {
        assertEquals(2 + 5 + 5 + 15, LaserDrillMath.extraPercent(C, load(new int[]{1, 2, 0, 1}, 0, false, false, false, false, 0, false, 0)),
                "Range per module and its own tier");
        assertEquals(10, LaserDrillMath.extraPercent(C, load(new int[4], 1, false, false, false, false, 0, false, 0)), "Fortune I");
        assertEquals(30, LaserDrillMath.extraPercent(C, load(new int[4], 9, false, false, false, false, 0, false, 0)), "Fortune caps at III");
        assertEquals(10, LaserDrillMath.extraPercent(C, load(new int[4], 0, true, false, false, false, 0, false, 0)), "Silk Touch");
        assertEquals(5 + 5, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, true, 0, true, 0)), "XP and Filter");
        // #608 round 2: the Rift Link by drill tier (1 Drake to 4 Chaotic), the same in every dimension
        assertEquals(20, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, false, 1, false, 0)), "Rift Link, Drake: high");
        assertEquals(10, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, false, 2, false, 0)), "Rift Link, Wyvern: medium");
        assertEquals(5, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, false, 3, false, 0)), "Rift Link, Draconic: low");
        assertEquals(0, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, false, 4, false, 0)), "Rift Link, Chaotic: none");
        assertEquals(120, LaserDrillMath.workCost(600, 20, 0), "Drake: 120 OP on a 600 OP block");
        assertEquals(90, LaserDrillMath.workCost(900, 10, 0), "Wyvern: 90 OP on a 900 OP block");
        assertEquals(70, LaserDrillMath.workCost(1_400, 5, 0), "Draconic: 70 OP on a 1,400 OP block, lower in OP too");
        assertEquals(80, LaserDrillMath.extraPercent(C, load(new int[4], 0, false, false, false, false, 0, false, 8)), "8 Speed modules");
        assertEquals(0, LaserDrillMath.workPercent(C, 0, 0, 0, 0, 0));
        assertEquals(2 * 10 + 10 + 3 * 5 + 5, LaserDrillMath.workPercent(C, 2, 1, 3, 1, 0), "Tank Link, Freeze, Fill, Light per thing done");
        assertEquals(2 * 10 + 10 + 3 * 5 + 5 + 4 * 5, LaserDrillMath.workPercent(C, 2, 1, 3, 1, 4), "#417: Liquid Void +5% a block cleared");
        assertEquals(60, LaserDrillMath.workCost(600, 10, 0), "10% of a Drake block");
        assertEquals(33, LaserDrillMath.workCost(600, 10, 45), "then Efficiency");
        assertEquals(0, LaserDrillMath.workCost(600, 0, 0));
    }

    @Test
    void rangeCapWithModules() {
        int bonus = 4 * LaserDrillMath.rangeBlocks(3) + LaserDrillMath.rangeBlocks(0);
        assertEquals(LaserDrillMath.MAX_RANGE, LaserDrillMath.maxRange(U, 3, bonus), "Range modules never pass 64");
        assertEquals(32 + 12 + 2, LaserDrillMath.maxRange(U, 3, 14));
    }

    @Test
    void switchableKinds() {
        for (String t : new String[]{"laser_range", "laser_efficiency", "laser_magnet", "laser_filter", "aoe", "speed", "junk_filter",
                "ender_collection", "energy_link", "soulbound"})
            assertTrue(LaserDrillMath.switchable(t), t);
        assertFalse(LaserDrillMath.switchable("energy_storage"), "Energy storage stays on");
        assertFalse(LaserDrillMath.switchable("vacuum"), "modules DA does not read stay on");
        assertTrue(LaserDrillMath.pageOrder("laser_range") < LaserDrillMath.pageOrder("aoe"), "Laser modules first");
        assertEquals(LaserDrillMath.SWITCHABLE.size(), LaserDrillMath.pageOrder("energy_storage"), "the rest last");
    }

    /** #403: break sounds and hum apart, mute keeps both levels, a level change unmutes; an old drill's volume goes to both. */
    @Test
    void soundSettings() {
        LaserDrillMath.Settings d = LaserDrillMath.Settings.DEFAULT;
        assertEquals(100, d.hum());
        assertFalse(d.muted());
        LaserDrillMath.Settings s = d.with(LaserDrillMath.K_VOLUME, 30).with(LaserDrillMath.K_HUM, 60);
        assertEquals(30, s.breakLevel());
        assertEquals(60, s.humLevel());
        LaserDrillMath.Settings m = s.with(LaserDrillMath.K_MUTE, 1);
        assertTrue(m.muted());
        assertEquals(0, m.breakLevel(), "muted: no break sounds");
        assertEquals(0, m.humLevel(), "muted: no hum");
        assertEquals(30, m.volume(), "levels kept");
        assertEquals(60, m.hum(), "levels kept");
        assertEquals(s, m.with(LaserDrillMath.K_MUTE, 0), "unmute gives the same levels back");
        assertFalse(m.with(LaserDrillMath.K_VOLUME, 40).muted(), "a break level change unmutes");
        assertFalse(m.with(LaserDrillMath.K_HUM, 40).muted(), "a hum change unmutes");
        assertTrue(m.with(LaserDrillMath.K_MODE, 2).muted(), "other changes keep mute");
        assertEquals(100, d.with(LaserDrillMath.K_HUM, 250).hum(), "clamped");
        assertEquals(0, d.with(LaserDrillMath.K_HUM, -5).hum(), "clamped");
        // an old drill: no saved hum, so it takes the old volume
        assertEquals(40, LaserDrillMath.hum(null, 40));
        assertEquals(70, LaserDrillMath.hum(70, 40), "a saved hum is kept");
        LaserDrillMath.Settings old = new LaserDrillMath.Settings(0, 1, 16, 0, true, 40, true, true, true, 1, LaserDrillMath.TANK_FLUIDS);
        assertEquals(40, old.hum(), "the eleven-setting form carries the volume into the hum");
        assertEquals(40, old.volume());
        assertFalse(old.muted());
        // part 2's six-setting form too
        assertEquals(50, new LaserDrillMath.Settings(1, 2, 24, 8, false, 50).hum());
    }

    /** #403: which block's break sound a dig plays and how loud (how many: LaserDrillModeGameTests.oneBreakSound). */
    @Test
    void oneBreakSoundPerDig() {
        assertEquals("ore", LaserDrillMath.digSound(List.of("stone", "stone", "ore", "stone"), "ore"), "the aimed block if it broke");
        assertEquals("stone", LaserDrillMath.digSound(List.of("dirt", "stone", "stone", "ore"), "glass"), "else the most common");
        assertEquals("stone", LaserDrillMath.digSound(List.of("dirt", "stone", "stone", "ore"), null), "no aim: the most common");
        assertEquals("dirt", LaserDrillMath.digSound(List.of("dirt", "stone", "stone", "dirt"), null), "a tie: the first");
        assertNull(LaserDrillMath.digSound(List.of(), "stone"), "nothing broke: no sound");
        assertEquals(1F, LaserDrillMath.digLoudness(1));
        assertEquals(1F, LaserDrillMath.digLoudness(0));
        assertEquals(1.1F, LaserDrillMath.digLoudness(2), 1e-6);
        assertEquals(LaserDrillMath.DIG_LOUDER_MAX, LaserDrillMath.digLoudness(49), "a 7x7 is a bit louder, not 49 times");
        assertTrue(LaserDrillMath.digLoudness(5) <= LaserDrillMath.DIG_LOUDER_MAX);
    }

    /** #401: the Creative drill's numbers: 64 blocks of range from its Range modules, its grid fits them all, Fortune or Silk Touch. */
    @Test
    void creativeDrill() {
        int n = LaserDrillMath.creativeRangeModules(U);
        assertEquals(3, n, "32 + 3 x 12 reaches 64");
        assertEquals(LaserDrillMath.MAX_RANGE, LaserDrillMath.maxRange(U, LaserDrillMath.CHAOTIC, n * LaserDrillMath.rangeBlocks(LaserDrillMath.CHAOTIC)));
        LaserDrillMath.Tuning shortBeam = new LaserDrillMath.Tuning(U.maxSize(), new int[]{12, 16, 24, 1}, U.speed(), U.energyPerBlock(),
                U.capacity(), U.receive(), U.ticksPerHardness(), U.mineTileEntities(), U.veinLimit());
        assertEquals(6, LaserDrillMath.creativeRangeModules(shortBeam), "a 1-block Chaotic beam still gets to 64");
        assertTrue(LaserDrillMath.creativeRangeModules(new LaserDrillMath.Tuning(U.maxSize(), new int[]{12, 16, 24, 64}, U.speed(),
                U.energyPerBlock(), U.capacity(), U.receive(), U.ticksPerHardness(), U.mineTileEntities(), U.veinLimit())) >= 1, "always one");

        // AOE 3x3, Junk Filter and Ender Collection 2x2, then the 1x1s: 3 Range, 8 Speed and the 16 other Laser kinds (#416 Shears, #419 Muffler, #417 Liquid Void)
        List<int[]> sizes = new java.util.ArrayList<>(List.of(new int[]{3, 3}, new int[]{2, 2}, new int[]{2, 2}));
        for (int i = 0; i < 3 + LaserDrillMath.CREATIVE_SPEED_MODULES + 16; i++) sizes.add(new int[]{1, 1});
        int[][] at = LaserDrillMath.pack(LaserDrillMath.CREATIVE_GRID, sizes);
        boolean[][] used = new boolean[LaserDrillMath.CREATIVE_GRID][LaserDrillMath.CREATIVE_GRID];
        for (int i = 0; i < sizes.size(); i++) {
            assertNotNull(at[i], "module " + i + " fits");
            for (int dy = 0; dy < sizes.get(i)[1]; dy++)
                for (int dx = 0; dx < sizes.get(i)[0]; dx++) {
                    assertFalse(used[at[i][1] + dy][at[i][0] + dx], "no two modules on one cell");
                    used[at[i][1] + dy][at[i][0] + dx] = true;
                }
        }
        assertArrayEquals(new int[]{0, 0}, at[0], "the biggest top left");
        assertArrayEquals(new int[]{3, 0}, at[1]);
        assertNull(LaserDrillMath.pack(2, List.of(new int[]{3, 3}))[0], "no room: left out");

        // #416: a Creative drill saved before a kind was added: the new kind goes in a free cell, never on a taken one
        boolean[][] taken = new boolean[3][3];
        taken[0][0] = taken[0][1] = taken[0][2] = taken[1][0] = true;
        int[][] more = LaserDrillMath.pack(taken, List.of(new int[]{1, 1}, new int[]{2, 2}, new int[]{1, 1}));
        assertArrayEquals(new int[]{1, 1}, more[0], "the first free cell, reading along the rows");
        assertNull(more[1], "a 2x2 has no room left");
        assertArrayEquals(new int[]{2, 1}, more[2]);
        assertTrue(taken[1][1] && taken[1][2], "the cells it used are marked");

        // Fortune and Silk Touch: only one works
        assertFalse(LaserDrillMath.silkWorks(true, true, true), "both on: Fortune wins");
        assertTrue(LaserDrillMath.silkWorks(true, true, false), "Fortune off: Silk Touch works");
        assertTrue(LaserDrillMath.silkWorks(true, false, true), "no Fortune fitted (any other drill): Silk Touch works");
        assertFalse(LaserDrillMath.silkWorks(false, true, false), "Silk Touch off");
        assertEquals(Set.of("laser_fortune"), LaserDrillMath.switched(Set.of(), "laser_silk", true, true), "Silk Touch on: Fortune off");
        assertEquals(Set.of("laser_silk"), LaserDrillMath.switched(Set.of("laser_fortune"), "laser_fortune", true, true), "and back");
        assertEquals(Set.of("laser_fortune", "laser_silk"), LaserDrillMath.switched(Set.of("laser_silk"), "laser_fortune", false, true), "both may be off");
        assertEquals(Set.of(), LaserDrillMath.switched(Set.of("laser_silk"), "laser_silk", true, false), "one of them alone: nothing else changes");
        assertEquals(Set.of("laser_xp"), LaserDrillMath.switched(Set.of(), "laser_xp", false, true));
    }
}
