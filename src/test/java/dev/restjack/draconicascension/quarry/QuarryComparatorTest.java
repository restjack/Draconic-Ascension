package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #520 option 8: the comparator modes, Job progress (unchanged from #515) and Power store (vanilla-style fill). */
class QuarryComparatorTest {
    @Test
    void storeReadsLikeAVanillaContainer() {
        assertEquals(0, QuarryComparator.store(0, 1_000_000), "empty");
        assertEquals(1, QuarryComparator.store(1, 1_000_000), "a little: 1");
        assertEquals(1, QuarryComparator.store(71_428, 1_000_000), "just under a fourteenth: still 1");
        assertEquals(2, QuarryComparator.store(71_429, 1_000_000), "a fourteenth: 2");
        assertEquals(8, QuarryComparator.store(500_000, 1_000_000), "half: 8");
        assertEquals(14, QuarryComparator.store(999_999, 1_000_000), "one short of full: 14");
        assertEquals(15, QuarryComparator.store(1_000_000, 1_000_000), "full: 15");
        assertEquals(15, QuarryComparator.store(2_000_000, 1_000_000), "over full (the store just shrank): 15");
        assertEquals(0, QuarryComparator.store(5, 0), "no store");
        assertEquals(0, QuarryComparator.store(-5, 100), "below empty");
        assertEquals(14, QuarryComparator.store(Long.MAX_VALUE - 1, Long.MAX_VALUE), "a huge store, not quite full");
    }

    @Test
    void storeRisesStepByStep() {
        int last = 0;
        for (long s = 0; s <= 14_000; s += 7) {
            int v = QuarryComparator.store(s, 14_000);
            assertTrue(v >= last && v <= last + 1, s + ": " + v + " after " + last);
            last = v;
        }
        assertEquals(15, last);
    }

    @Test
    void jobModeIsTheOldReading() {
        for (int p = -5; p <= 105; p++)
            for (boolean job : new boolean[]{false, true})
                for (boolean done : new boolean[]{false, true})
                    assertEquals(QuarryMath.comparator(job, done, p), QuarryComparator.signal(QuarryComparator.JOB, job, done, p, 500, 1_000));
        assertEquals(0, QuarryComparator.signal(QuarryComparator.JOB, false, false, 0, 1_000, 1_000), "no job: 0 whatever the store");
        assertEquals(15, QuarryComparator.signal(QuarryComparator.STORE, false, false, 0, 1_000, 1_000), "store mode: full store, no job");
        assertEquals(0, QuarryComparator.signal(QuarryComparator.STORE, true, true, 50, 0, 1_000), "store mode: empty, whatever the job");
    }

    @Test
    void unknownModesLoadAsJob() {
        assertEquals(QuarryComparator.JOB, QuarryComparator.load(0));
        assertEquals(QuarryComparator.STORE, QuarryComparator.load(1));
        assertEquals(QuarryComparator.JOB, QuarryComparator.load(7));
        assertEquals(QuarryComparator.JOB, QuarryComparator.load(-1));
        assertEquals(QuarryComparator.KEYS.length, 2);
    }
}
