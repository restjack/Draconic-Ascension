package dev.restjack.draconicascension.compactcore;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompactCoreLogicTest {
    @Test
    void sidesCycleBothWays() {
        assertEquals(CompactCoreLogic.SIDE_OUT, CompactCoreLogic.nextSide(CompactCoreLogic.SIDE_IN, 1));
        assertEquals(CompactCoreLogic.SIDE_OFF, CompactCoreLogic.nextSide(CompactCoreLogic.SIDE_IN, -1));
        assertEquals(CompactCoreLogic.SIDE_IN, CompactCoreLogic.nextSide(CompactCoreLogic.SIDE_OFF, 1));
    }

    @Test
    void transferBudgetIsSharedAcrossOutputs() {
        assertEquals(1000, CompactCoreLogic.outBudget(1000, 0, 5000));
        assertEquals(400, CompactCoreLogic.outBudget(1000, 600, 5000));
        assertEquals(300, CompactCoreLogic.outBudget(1000, 0, 300)); // never more than stored
        assertEquals(0, CompactCoreLogic.outBudget(1000, 1000, 5000));
        assertEquals(250, CompactCoreLogic.share(1000, 4));
        assertEquals(1, CompactCoreLogic.share(3, 4));
        assertEquals(0, CompactCoreLogic.share(0, 4));
        assertEquals(0, CompactCoreLogic.share(100, 0));
    }

    @Test
    void upgradeKeepsEnergy() {
        assertEquals(64_000_000L, CompactCoreLogic.carry(64_000_000L, 1_000_000_000L));
        assertEquals(100L, CompactCoreLogic.carry(500L, 100L));
        assertEquals(0L, CompactCoreLogic.carry(-5L, 100L));
    }

    @Test
    void comparator() {
        assertEquals(0, CompactCoreLogic.comparator(0, 100));
        assertEquals(1, CompactCoreLogic.comparator(1, 100));
        assertEquals(14, CompactCoreLogic.comparator(99, 100));
        assertEquals(15, CompactCoreLogic.comparator(100, 100));
        assertEquals(15, CompactCoreLogic.comparator(16_000_000_000L, 16_000_000_000L));
    }

    @Test
    void timeToFullOrEmpty() {
        assertEquals(10, CompactCoreLogic.ticksTo(0, 100, 10));
        assertEquals(5, CompactCoreLogic.ticksTo(50, 100, -10));
        assertEquals(-1, CompactCoreLogic.ticksTo(50, 100, 0));
        assertEquals("12s", CompactCoreLogic.duration(240));
        assertEquals("3m 20s", CompactCoreLogic.duration(4000));
        assertEquals("1h 04m", CompactCoreLogic.duration(20 * 3840));
        assertEquals("-", CompactCoreLogic.duration(-1));
    }

    @Test
    void redstoneGatesOutputs() {
        assertTrue(CompactCoreLogic.outputAllowed(CompactCoreLogic.RS_IGNORE, false));
        assertFalse(CompactCoreLogic.outputAllowed(CompactCoreLogic.RS_HIGH, false));
        assertTrue(CompactCoreLogic.outputAllowed(CompactCoreLogic.RS_LOW, false));
    }
}
