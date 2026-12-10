package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** #81: energy as the fourth Weave type: its save key comes last, and the amounts per move by tier and speed. */
class WeaveEnergyTest {
    @Test
    void typesKeepTheirSaveKeys() {
        assertArrayEquals(new String[]{"r", "i", "f", "e"}, WeaveSides.TYPE_KEYS, "old keys keep their place; energy is added last");
        assertEquals(3, WeaveSides.ENERGY);
        assertEquals(0b1111, WeaveSides.ALL_TYPES);
    }

    @Test
    void perMoveByTier() {
        assertArrayEquals(new int[]{20_000, 160_000, 1_280_000, 10_240_000}, WeaveLogic.ENERGY_PER_MOVE);
        assertEquals(20_000, WeaveLogic.energyPerMove(WeaveLogic.ENERGY_PER_MOVE, WeaveLogic.DRAKE, false));
        assertEquals(10_240_000 * 16, WeaveLogic.energyPerMove(WeaveLogic.ENERGY_PER_MOVE, WeaveLogic.CHAOTIC, true), "Creative: 16 times Chaotic");
        int[] wild = {0, -5, Integer.MAX_VALUE, WeaveLogic.ENERGY_MAX};
        assertEquals(1, WeaveLogic.energyPerMove(wild, 0, false), "at least 1");
        assertEquals(WeaveLogic.ENERGY_MAX, WeaveLogic.energyPerMove(wild, 2, false), "at most the cap");
        assertEquals(WeaveLogic.ENERGY_MAX * 16, WeaveLogic.energyPerMove(wild, 3, true), "the cap times 16 still fits an int");
    }

    @Test
    void speedDividesEnergy() {
        assertEquals(20_000, WeaveSides.perMoveEnergy(20_000, WeaveSides.MAX));
        assertEquals(10_000, WeaveSides.perMoveEnergy(20_000, WeaveSides.HALF));
        assertEquals(5_000, WeaveSides.perMoveEnergy(20_000, WeaveSides.QUARTER));
        assertEquals(1_250, WeaveSides.perMoveEnergy(20_000, WeaveSides.SLOW));
        assertEquals(1, WeaveSides.perMoveEnergy(3, WeaveSides.SLOW), "never 0");
    }
}
