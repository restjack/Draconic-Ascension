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
}
