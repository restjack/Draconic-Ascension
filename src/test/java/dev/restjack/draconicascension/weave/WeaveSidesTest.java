package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #187: the side model's rules without a game (modes, speeds, power steps, where old saves go). */
class WeaveSidesTest {
    @Test
    void modes() {
        assertEquals(WeaveSides.OFF, WeaveSides.mode(false, false));
        assertEquals(WeaveSides.MODE_IN, WeaveSides.mode(true, false));
        assertEquals(WeaveSides.MODE_OUT, WeaveSides.mode(false, true));
        assertEquals(WeaveSides.BOTH, WeaveSides.mode(true, true));
        for (int m = 0; m < WeaveSides.MODES; m++) {
            assertEquals(m, WeaveSides.mode(WeaveSides.has(m, WeaveSides.IN), WeaveSides.has(m, WeaveSides.OUT)));
        }
        assertEquals(WeaveSides.OFF, WeaveSides.mode(7), "a broken saved mode is Off");
        assertEquals(WeaveSides.OFF, WeaveSides.mode(-1));
        assertEquals(WeaveSides.MODE_IN, WeaveSides.step(WeaveSides.OFF, 1));
        assertEquals(WeaveSides.OFF, WeaveSides.step(WeaveSides.BOTH, 1));
        assertEquals(WeaveSides.BOTH, WeaveSides.step(WeaveSides.OFF, -1));
    }

    @Test
    void speedsNeverPassTheTier() {
        for (int tier = 0; tier < 4; tier++) {
            for (boolean fluid : new boolean[]{false, true}) {
                int max = WeaveLogic.perMove(fluid, tier);
                assertEquals(max, WeaveSides.perMove(fluid, tier, WeaveSides.MAX));
                int last = max;
                for (int s = 1; s < WeaveSides.SPEEDS; s++) {
                    int n = WeaveSides.perMove(fluid, tier, s);
                    assertTrue(n >= 1 && n <= last, "speed " + s + " tier " + tier + ": " + n);
                    last = n;
                }
            }
        }
        assertEquals(2, WeaveSides.perMove(false, 0, WeaveSides.QUARTER));
        assertEquals(1, WeaveSides.perMove(false, 0, WeaveSides.SLOW), "at least 1");
        assertEquals(4, WeaveSides.perMove(false, 3, WeaveSides.SLOW));
        assertEquals(128, WeaveSides.perSecond(false, 3, WeaveSides.MAX), "64 items / 10 ticks is 128 items/s");
        // #190: a fluid end moves at least a bucket, so a cauldron works at every tier and speed
        assertEquals(1000, WeaveSides.perMove(true, 0, WeaveSides.HALF));
        assertEquals(1000, WeaveSides.perMove(true, 0, WeaveSides.SLOW));
        assertEquals(2000, WeaveSides.perMove(true, 1, WeaveSides.HALF));
        assertEquals(1000, WeaveSides.perMove(true, 1, WeaveSides.QUARTER));
        assertEquals(1000, WeaveSides.perMove(true, 1, WeaveSides.SLOW), "Wyvern Slow was 250 mB");
        assertEquals(4000, WeaveSides.perMove(true, 3, WeaveSides.SLOW));
        assertEquals(2000, WeaveSides.perSecond(true, 0, WeaveSides.SLOW), "1 B / 10 ticks is 2 B/s");
        assertEquals(WeaveSides.MAX, WeaveSides.speed(-4));
        assertEquals(WeaveSides.SLOW, WeaveSides.speed(40));
    }

    @Test
    void buckets() {
        assertTrue(WeaveSides.buckets(1000));
        assertTrue(WeaveSides.buckets(64000));
        assertFalse(WeaveSides.buckets(250));
        assertFalse(WeaveSides.buckets(1500));
    }

    @Test
    void powerSteps() {
        assertEquals(15, WeaveSides.nextPower(WeaveSides.POWER_SAME, 1));
        assertEquals(8, WeaveSides.nextPower(15, 1));
        assertEquals(1, WeaveSides.nextPower(8, 1));
        assertEquals(WeaveSides.POWER_SAME, WeaveSides.nextPower(1, 1));
        assertEquals(1, WeaveSides.nextPower(WeaveSides.POWER_SAME, -1));
        assertEquals(15, WeaveSides.nextPower(5, 1), "a level set another way starts again");
        assertEquals(15, WeaveSides.power(40));
        assertEquals(0, WeaveSides.power(-2));
    }

    @Test
    void oldSavesKeepTheirDirection() {
        assertEquals(WeaveSides.OUT, WeaveSides.oldDirection(true, true, WeaveLogic.IN));
        assertEquals(WeaveSides.IN, WeaveSides.oldDirection(true, false, WeaveLogic.OUT));
        assertEquals(WeaveSides.IN, WeaveSides.oldDirection(false, false, WeaveLogic.IN));
        assertEquals(WeaveSides.OUT, WeaveSides.oldDirection(false, false, WeaveLogic.OUT));
        assertEquals(WeaveSides.OUT, WeaveSides.oldDirection(false, false, WeaveLogic.STOCK), "Stock keeps its amount on the Out side");
        assertEquals(WeaveSides.MODE_IN, WeaveSides.oldMode(true, WeaveSides.IN));
        assertEquals(WeaveSides.MODE_OUT, WeaveSides.oldMode(true, WeaveSides.OUT));
        assertEquals(WeaveSides.OFF, WeaveSides.oldMode(false, WeaveSides.OUT));
    }
}
