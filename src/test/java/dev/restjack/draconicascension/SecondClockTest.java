package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #426: the once-a-second timer keeps its position phase, also after a "run soon" (a channel change). */
class SecondClockTest {
    /** The first tick (1-based) on which the clock is due, at most two periods out. */
    private static int firstDue(SecondClock c) {
        for (int t = 1; t <= 2 * SecondClock.PERIOD; t++) if (c.tick()) return t;
        return -1;
    }

    @Test
    void dueOnceEveryPeriodAtItsPhase() {
        for (int hash = -45; hash < 45; hash++) {
            SecondClock c = new SecondClock(hash);
            int first = firstDue(c);
            assertEquals(SecondClock.PERIOD - SecondClock.phase(hash), first, "hash " + hash);
            for (int round = 0; round < 3; round++) {
                for (int t = 1; t < SecondClock.PERIOD; t++) assertFalse(c.tick(), "hash " + hash + ", tick " + t);
                assertTrue(c.tick(), "hash " + hash + ", round " + round);
            }
        }
    }

    @Test
    void soonRunsNextTickAndKeepsThePhase() {
        SecondClock a = new SecondClock(7), b = new SecondClock(7);
        for (int t = 0; t < 5; t++) {
            a.tick();
            b.tick();
        }
        a.soon();
        assertTrue(a.tick(), "the next tick runs");
        b.tick();
        for (int t = 0; t < 60; t++) assertEquals(b.tick(), a.tick(), "same phase as a clock never asked, tick " + t);
    }

    @Test
    void manyBlocksPlacedTogetherSpreadOverTheSecond() {
        // the bench's rows: blocks two apart on a level floor (the old "timer = 19" put all of them on one tick)
        Set<Integer> phases = new HashSet<>();
        for (int x = -20; x <= 20; x += 2)
            for (int z = -20; z <= 20; z += 2) phases.add(SecondClock.phase(x + 31 * 64 + 961 * z)); // BlockPos.hashCode at y 64
        assertTrue(phases.size() >= 10, "phases used: " + phases.size());
    }

    @Test
    void phaseIsInRange() {
        for (int h : new int[]{Integer.MIN_VALUE, -1, 0, 19, 20, Integer.MAX_VALUE}) {
            int p = SecondClock.phase(h);
            assertTrue(p >= 0 && p < SecondClock.PERIOD, "hash " + h);
        }
    }
}
