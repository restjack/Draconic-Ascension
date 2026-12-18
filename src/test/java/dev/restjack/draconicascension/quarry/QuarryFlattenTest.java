package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #586: the Flatten shape's plain rules: the fill floor and its cap, the top a filled column gets, the plan. */
class QuarryFlattenTest {
    @Test
    void floorIsTheHighestBlockUnderTheLevel() {
        assertEquals(60, QuarryFlatten.floor(64, 32, y -> y <= 60), "ground at 60: filled 61 to 64");
        assertEquals(64, QuarryFlatten.floor(64, 32, y -> true), "ground at the level: nothing to fill");
        // a cave under the ground stays: the floor is the ground's top, not the cave's
        assertEquals(60, QuarryFlatten.floor(64, 32, y -> y <= 60 && (y > 55 || y < 50)));
    }

    @Test
    void deeperThanTheCapIsLeft() {
        assertEquals(32, QuarryFlatten.floor(64, 32, y -> y <= 32), "exactly the cap deep: filled");
        assertEquals(QuarryFlatten.DEEP, QuarryFlatten.floor(64, 32, y -> y <= 31), "one more: left open");
        assertEquals(QuarryFlatten.DEEP, QuarryFlatten.floor(64, 2, y -> y <= 61), "a test's own cap");
    }

    @Test
    void topIsTheBiomesSurface() {
        assertEquals("minecraft:grass_block", QuarryFlatten.top("minecraft:grass_block"));
        assertEquals("minecraft:sand", QuarryFlatten.top("minecraft:sand"), "a desert keeps its sand");
        assertEquals("minecraft:red_sand", QuarryFlatten.top("minecraft:red_sand"));
        assertEquals("minecraft:snow_block", QuarryFlatten.top("minecraft:snow_block"));
        assertEquals("minecraft:grass_block", QuarryFlatten.top("minecraft:gravel"), "a lake bed gets grass");
        assertEquals("minecraft:grass_block", QuarryFlatten.top("minecraft:clay"));
        assertEquals("minecraft:grass_block", QuarryFlatten.top("minecraft:stone"), "bare stone gets grass");
        assertEquals("minecraft:grass_block", QuarryFlatten.top("minecraft:oak_planks"));
    }

    @Test
    void flattenPlanMinesAboveTheLevel() {
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.FLAT).onSide(QuarryMath.EAST).resized(20, 1, 20);
        s = s.withBox(s.side(), s.bx(), -3, s.bz(), s.bw(), s.bh(), s.bl());
        QuarryMath.Plan p = QuarryMath.plan(s, QuarryMath.Tuning.DEFAULT, QuarryMath.WYVERN, 0, 64, 0, -64, 319);
        assertEquals(61, QuarryMath.flatY(s, 64, -64, 319), "level 3 under the quarry");
        assertEquals(62, p.bounds()[1], "mined down to just above it");
        assertEquals(319, p.bounds()[4], "from the sky");
        assertEquals(318, QuarryMath.flatY(s.withBox(s.side(), s.bx(), 900, s.bz(), s.bw(), s.bh(), s.bl()), 64, -64, 319), "under the world's top");
        assertTrue(s.boxArea(), "a Box's area rows");
        assertEquals("box_too_wide", QuarryMath.refusal(s.resized(200, 1, 20), p, QuarryMath.Tuning.DEFAULT, QuarryMath.WYVERN), "the tier's box side");
    }

    @Test
    void cutCountsOnlyWhatIsAboveTheLevel() {
        assertEquals(5, QuarryFlatten.cut(59, 64, y -> true), "ground up to 64: 60 to 64");
        assertEquals(0, QuarryFlatten.cut(59, 59, y -> true), "ground at the level: nothing");
        assertEquals(0, QuarryFlatten.cut(59, 40, y -> true), "ground under the level: nothing");
        assertEquals(4, QuarryFlatten.cut(59, 64, y -> y != 62), "a cave cell is air: free");
        assertEquals(0, QuarryFlatten.fill(59, 59));
        assertEquals(7, QuarryFlatten.fill(59, 52));
        assertEquals(0, QuarryFlatten.fill(59, QuarryFlatten.DEEP), "a hole past the cap is left open");
    }

    /**
     * #586 fix: the case the owner saw, a 25 x 25 Flatten at Y 59: the sky box was 625 x 260 = 162,500 blocks. On low land
     * (ground at 62 for most of it, a dip to 56 in one row, one ravine) it is the land over the level and the fill under it.
     */
    @Test
    void estimateIsFromTheGroundNotTheSky() {
        int level = 59, maxY = 319;
        long cost = 100, fillCost = QuarryRestore.blockCost(cost, QuarryModules.Costs.DEFAULT.restore());
        assertEquals(10, fillCost, "the fill costs the Restore's 10% of a mined block");
        QuarryFlatten.Tally t = new QuarryFlatten.Tally();
        for (int x = 0; x < 25; x++)
            for (int z = 0; z < 25; z++) {
                if (z == 0 && x == 0) t.column(0, QuarryFlatten.DEEP, level, cost, fillCost); // the ravine
                else if (z == 0) t.column(0, 56, level, cost, fillCost); // 3 to fill
                else t.column(QuarryFlatten.cut(level, 62, y -> true), level, level, cost, fillCost); // 3 to cut
            }
        QuarryFlatten.Estimate e = t.done();
        assertEquals(600 * 3, e.cut());
        assertEquals(24 * 3, e.fill());
        assertEquals(1, e.deep());
        assertEquals(0, e.unloaded());
        assertEquals(600 * 3 * 100, e.cutOp());
        assertEquals(24 * 3 * 10, e.fillOp());
        assertEquals(1_872, e.blocks());
        assertTrue(e.blocks() * 50 < 625L * (maxY - level), "far under the sky box");
        assertEquals(94, e.seconds(20), "a cut and a placed block each take one block's time");
        assertEquals(0, e.seconds(0));
        assertEquals(e, QuarryFlatten.Estimate.load(e.save()), "sent to the screen and back");
        assertNull(QuarryFlatten.Estimate.load(new long[3]));
    }

    @Test
    void unloadedPieceCountsSolidToTheSky() {
        QuarryFlatten.Tally t = new QuarryFlatten.Tally();
        t.unloaded(256, 59, 319, 100);
        QuarryFlatten.Estimate e = t.done();
        assertEquals(256L * 260, e.cut(), "the most it can be");
        assertEquals(0, e.fill());
        assertEquals(256L * 260 * 100, e.cutOp());
        assertEquals(1, e.unloaded());
    }
}
