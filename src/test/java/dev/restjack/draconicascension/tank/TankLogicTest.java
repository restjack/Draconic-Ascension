package dev.restjack.draconicascension.tank;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Rift Tank rules (#11): sides and modes, rates, costs, numbers. */
class TankLogicTest {
    private static final TankLogic.Tuning U = TankLogic.DEFAULT;

    @Test
    void sidesAndDrainMode() {
        assertTrue(TankLogic.mayInsert(TankLogic.IN, TankLogic.NORMAL));
        assertTrue(TankLogic.mayInsert(TankLogic.BOTH, TankLogic.NORMAL));
        assertFalse(TankLogic.mayInsert(TankLogic.OUT, TankLogic.NORMAL));
        assertFalse(TankLogic.mayInsert(TankLogic.BOTH, TankLogic.DRAIN), "drain only takes nothing in");
        assertTrue(TankLogic.mayExtract(TankLogic.OUT));
        assertTrue(TankLogic.mayExtract(TankLogic.BOTH));
        assertFalse(TankLogic.mayExtract(TankLogic.IN));
        assertFalse(TankLogic.mayExtract(TankLogic.OFF));
    }

    @Test
    void ratesStayInTheTiersRange() {
        assertEquals(TankLogic.RATE_STEP, TankLogic.rate(0, 500));
        assertEquals(500, TankLogic.rate(99_999, 500));
        assertEquals(750, TankLogic.rate(750, 1000));
    }

    @Test
    void onlyTheTopTiersCrossDimensions() {
        assertFalse(U.crosses(TankLogic.DRAKE));
        assertFalse(U.crosses(TankLogic.WYVERN));
        assertTrue(U.crosses(TankLogic.DRACONIC));
        assertTrue(U.crosses(TankLogic.CHAOTIC));
        assertEquals(0, TankLogic.crossCost(U, TankLogic.DRACONIC, 1000, false), "free at home");
        assertEquals(2000, TankLogic.crossCost(U, TankLogic.DRACONIC, 1000, true));
        assertEquals(1000, TankLogic.crossCost(U, TankLogic.CHAOTIC, 1000, true));
    }

    @Test
    void pushCostRoundsUpPerBucket() {
        assertEquals(0, TankLogic.pushCost(U, 0));
        assertEquals(1, TankLogic.pushCost(U, 1));
        assertEquals(100, TankLogic.pushCost(U, 1000));
        assertEquals(150, TankLogic.pushCost(U, 1500));
    }

    @Test
    void comparatorAndPercent() {
        assertEquals(0, TankLogic.comparator(0, 1000));
        assertEquals(1, TankLogic.comparator(1, 1000));
        assertEquals(15, TankLogic.comparator(1000, 1000));
        assertEquals(1, TankLogic.percent(1, 1_000_000), "a drop shows as 1%");
        assertEquals(100, TankLogic.percent(1000, 1000));
        assertEquals(0, TankLogic.percent(0, 1000));
    }

    @Test
    void amountsInEachUnit() {
        assertEquals("182,400 mB", TankLogic.amount(182_400, TankLogic.UNIT_MB));
        assertEquals("182 B", TankLogic.amount(182_400, TankLogic.UNIT_B));
        assertEquals("1.5 B", TankLogic.amount(1_500, TankLogic.UNIT_B));
        assertEquals("0.18 kB", TankLogic.amount(182_400, TankLogic.UNIT_KB));
    }

    @Test
    void tiersGrow() {
        for (int t = 1; t < TankLogic.TIERS; t++) {
            assertTrue(U.fluids(t) > U.fluids(t - 1));
            assertTrue(U.capacity(t) > U.capacity(t - 1));
            assertTrue(U.cardSlots()[t] >= U.cardSlots()[t - 1]);
        }
        assertEquals(U.capacity(TankLogic.DRAKE) / TankLogic.MB_PER_POINT, TankLogic.xpCap(U, TankLogic.DRAKE));
    }

    @Test
    void statusOrder() {
        assertEquals(TankLogic.ST_NOT_LINKED, TankLogic.status(true, false, true, false, false, false));
        assertEquals(TankLogic.ST_OWNER_LEFT, TankLogic.status(true, true, false, false, false, false));
        assertEquals(TankLogic.ST_NO_POWER, TankLogic.status(true, true, true, true, false, false));
        assertEquals(TankLogic.ST_FULL, TankLogic.status(true, true, true, false, false, true));
        assertEquals(TankLogic.ST_READY, TankLogic.status(true, true, true, true, true, false));
    }

    @Test
    void alertTriggers() {
        assertTrue(TankLogic.alertBad(true, 90, 95));
        assertFalse(TankLogic.alertBad(true, 90, 50));
        assertTrue(TankLogic.alertBad(false, 10, 5));
        assertFalse(TankLogic.alertBad(false, 10, 50));
    }
}
