package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #592: the server bench's slow ticks against the quarries' piece changes and sweeps ({@link TickMarks}). */
class TickMarksTest {
    @Test
    void namesTheSlowTicks() {
        long[] ns = {1_000_000, 19_700_000, 2_000_000, 3_000_000, 1_500_000};
        int[] pieces = {0, 1, 0, 0, 0}, sweeps = {0, 1, 0, 0, 0};
        TickMarks.Summary s = TickMarks.summarize(ns, pieces, sweeps, 3);
        assertEquals(1, s.markedTicks());
        assertEquals(19.7, s.markedMaxMs(), 1e-9);
        assertEquals(3.0, s.otherMaxMs(), 1e-9);
        assertEquals(3, s.slowest().size());
        assertEquals(new TickMarks.Tick(1, 19.7, 1, 1), s.slowest().get(0));
        assertEquals(3, s.slowest().get(1).tick());
        assertFalse(s.slowest().get(1).marked());
        assertTrue(TickMarks.text(s).contains("piece 1, sweep 1"), TickMarks.text(s));
    }

    @Test
    void shortMarksAndEmpty() {
        TickMarks.Summary s = TickMarks.summarize(new long[]{5_000_000, 1_000_000}, new int[0], new int[]{0, 2}, 5);
        assertEquals(1, s.markedTicks(), "a sweep alone marks a tick");
        assertEquals(2, s.slowest().size());
        TickMarks.Summary none = TickMarks.summarize(new long[0], new int[0], new int[0], 5);
        assertEquals(0, none.markedTicks());
        assertEquals(0, none.slowest().size());
    }

    @Test
    void changesAndCounters() {
        int[] before = {7, 8, 9}, now = {7, 1, 2};
        assertEquals(2, TickMarks.changed(before, now));
        assertArrayEquals(now, before, "kept for the next tick");
        assertEquals(0, TickMarks.changed(before, new int[]{7, 1, 2}));
        int[] sw = {0, 3, 1};
        assertEquals(3, TickMarks.grown(sw, new int[]{1, 5, 1}));
        assertEquals(0, TickMarks.grown(sw, new int[]{0, 5, 1}), "a counter never counts down");
    }
}
