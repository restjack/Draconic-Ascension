package dev.restjack.draconicascension.fieldcrystal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Oxygen and Food toggles (DA 1.4.0). */
class FieldLifeSupportTest {
    @Test
    void foodBufferGrowsWithTier() {
        assertEquals(640, FieldLogic.foodCapacity(0, 640));
        assertEquals(2560, FieldLogic.foodCapacity(3, 640));
    }

    @Test
    void foodItemsThatFit() {
        assertEquals(10, FieldLogic.foodItemsThatFit(0, 640, 6, 10));
        assertEquals(1, FieldLogic.foodItemsThatFit(637, 640, 6, 10)); // one more item while any room is left
        assertEquals(0, FieldLogic.foodItemsThatFit(640, 640, 6, 10));
        assertEquals(0, FieldLogic.foodItemsThatFit(0, 640, 0, 10)); // not food
    }

    @Test
    void feedingCostsOpPerPoint() {
        assertEquals(6, FieldLogic.feed(14, 100, 1_000_000, 20_000)); // tops up to 20
        assertEquals(3, FieldLogic.feed(14, 3, 1_000_000, 20_000)); // limited by the store
        assertEquals(2, FieldLogic.feed(14, 100, 40_000, 20_000)); // limited by OP
        assertEquals(0, FieldLogic.feed(20, 100, 1_000_000, 20_000)); // not hungry
        assertEquals(6, FieldLogic.feed(14, 100, 0, 0)); // free when the config cost is 0
        assertEquals(3F, FieldLogic.saturationShare(12F, 40, 10), 1e-6);
        assertEquals(0F, FieldLogic.saturationShare(12F, 0, 10), 1e-6);
    }

    @Test
    void oxygenOnlyWhenShortAndPaid() {
        assertTrue(FieldLogic.refillAir(100, 300, 5000, 2000));
        assertFalse(FieldLogic.refillAir(300, 300, 5000, 2000));
        assertFalse(FieldLogic.refillAir(100, 300, 1999, 2000));
    }
}
