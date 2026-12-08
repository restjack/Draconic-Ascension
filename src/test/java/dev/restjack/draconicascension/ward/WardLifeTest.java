package dev.restjack.draconicascension.ward;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Ward Crystal Oxygen and Food (#110, moved from the Field Crystal; the first four cases were FieldLifeSupportTest). */
class WardLifeTest {
    @Test
    void foodBufferGrowsWithTier() {
        assertEquals(640, WardLife.foodCapacity(0, 640));
        assertEquals(2560, WardLife.foodCapacity(3, 640));
    }

    @Test
    void foodItemsThatFit() {
        assertEquals(10, WardLife.foodItemsThatFit(0, 640, 6, 10));
        assertEquals(1, WardLife.foodItemsThatFit(637, 640, 6, 10)); // one more item while any room is left
        assertEquals(0, WardLife.foodItemsThatFit(640, 640, 6, 10));
        assertEquals(0, WardLife.foodItemsThatFit(0, 640, 0, 10)); // not food
    }

    @Test
    void feedingCostsOpPerPoint() {
        assertEquals(6, WardLife.feed(14, 100, 1_000_000, 20_000)); // tops up to 20
        assertEquals(3, WardLife.feed(14, 3, 1_000_000, 20_000)); // limited by the store
        assertEquals(2, WardLife.feed(14, 100, 40_000, 20_000)); // limited by OP
        assertEquals(0, WardLife.feed(20, 100, 1_000_000, 20_000)); // not hungry
        assertEquals(6, WardLife.feed(14, 100, 0, 0)); // free when the config cost is 0
        assertEquals(3F, WardLife.saturationShare(12F, 40, 10), 1e-6);
        assertEquals(0F, WardLife.saturationShare(12F, 0, 10), 1e-6);
    }

    @Test
    void oxygenOnlyWhenShortAndPaid() {
        assertTrue(WardLife.refillAir(100, 300, 5000, 2000));
        assertFalse(WardLife.refillAir(300, 300, 5000, 2000));
        assertFalse(WardLife.refillAir(100, 300, 1999, 2000));
    }

    @Test
    void playersNeverTakeTheWardsOwnNextSecond() {
        assertEquals(0, WardLife.spendable(20_000, 1_000)); // exactly one second of draw
        assertEquals(5_000, WardLife.spendable(25_000, 1_000));
        assertEquals(0, WardLife.spendable(10_000, 1_000));
        assertEquals(7, WardLife.spendable(7, 0));
        // a ward with just one second left can't refill air
        assertFalse(WardLife.refillAir(100, 300, WardLife.spendable(21_999, 1_000), 2_000));
        assertTrue(WardLife.refillAir(100, 300, WardLife.spendable(22_000, 1_000), 2_000));
    }

    @Test
    void reserveGrowsTheBufferOnlyForWhatIsOn() {
        WardLife.Tuning t = WardLife.Tuning.DEFAULT;
        assertEquals(0, WardLife.reserve(t, false, false));
        assertEquals(2_000L * 20 * WardLife.OXYGEN_RESERVE_SECONDS, WardLife.reserve(t, true, false));
        assertEquals(20_000L * 20, WardLife.reserve(t, false, true));
        WardLife.Tuning off = new WardLife.Tuning(false, 2_000, false, 20_000, 640);
        assertEquals(0, WardLife.reserve(off, true, true)); // turned off in the config
    }

    @Test
    void oldFieldFoodComesBackAsTheSamePoints() {
        for (int p = 0; p < 200; p++) {
            int[] n = WardLife.foodAsItems(p);
            assertEquals(p, n[0] * WardLife.BEEF_POINTS + n[1] * WardLife.KELP_POINTS, "points " + p);
            assertTrue(n[1] < WardLife.BEEF_POINTS);
        }
        assertArrayEquals(new int[]{0, 0}, WardLife.foodAsItems(-5));
        assertArrayEquals(new int[]{147, 4}, WardLife.foodAsItems(1_180));
    }

    @Test
    void oldSwitchesCarryOverOnlyToTheSameOwnersWard() {
        assertEquals(WardLogic.OXYGEN | WardLogic.FOOD, WardLife.carryOver(true, true, true));
        assertEquals(WardLogic.FOOD, WardLife.carryOver(false, true, true));
        assertEquals(0, WardLife.carryOver(false, false, true));
        assertEquals(0, WardLife.carryOver(true, true, false));
    }

    @Test
    void lifeFlagsAreNewOptionsThatPresetsLeaveAlone() {
        assertTrue(WardLogic.validOpt(WardLogic.OXYGEN));
        assertTrue(WardLogic.validOpt(WardLogic.FOOD));
        assertEquals(0, WardLogic.DEFAULT_OPTS & (WardLogic.OXYGEN | WardLogic.FOOD), "off on a new crystal");
        assertEquals(0, WardLogic.PRESET_MASK & (WardLogic.OXYGEN | WardLogic.FOOD));
        int opts = WardLogic.DEFAULT_OPTS | WardLogic.OXYGEN | WardLogic.FOOD;
        for (int p = 0; p < 3; p++) {
            int after = WardLogic.applyPreset(opts, p);
            assertTrue(WardLogic.has(after, WardLogic.OXYGEN) && WardLogic.has(after, WardLogic.FOOD), "preset " + p);
        }
    }
}
