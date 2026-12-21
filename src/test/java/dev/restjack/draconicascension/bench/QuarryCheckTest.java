package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #611: the server bench's working-quarry start step and its blocks rule ({@link QuarryCheck}). */
class QuarryCheckTest {
    static final List<PerfPlan.QuarryJob> JOBS = PerfPlan.QUARRY_JOBS;
    static final int RESTORER = indexOfRestorer();

    static int indexOfRestorer() {
        for (int i = 0; i < JOBS.size(); i++) if (JOBS.get(i).restore()) return i;
        throw new AssertionError("no restorer");
    }

    @Test
    void opensOnlyOnceEveryQuarryWasSeenAtWork() {
        QuarryCheck.Start s = new QuarryCheck.Start(3, 100);
        assertFalse(s.open());
        s.atWork(0, 5);
        s.atWork(2, 7);
        assertFalse(s.open(), "one quarry not yet seen: the timing must not start");
        assertEquals(List.of(1), s.never());
        s.atWork(0, 9); // seen again: its first tick is kept
        assertFalse(s.open());
        s.atWork(1, 40);
        assertTrue(s.open());
        assertEquals(40, s.openedAt());
        assertArrayEquals(new long[]{5, 40, 7}, s.seenTicks());
        assertFalse(s.timedOut(1000), "an open step never times out");
    }

    @Test
    void timesOutAtTheLimitNamingTheQuarry() {
        QuarryCheck.Start s = new QuarryCheck.Start(JOBS.size(), QuarryCheck.START_LIMIT_TICKS);
        for (int i = 0; i < JOBS.size(); i++) if (i != 3) s.atWork(i, 10);
        assertFalse(s.timedOut(QuarryCheck.START_LIMIT_TICKS - 1));
        assertTrue(s.timedOut(QuarryCheck.START_LIMIT_TICKS));
        assertEquals(List.of(3), s.never());
        assertTrue(QuarryCheck.name(3, JOBS.get(3)).startsWith("quarry 4 ("), QuarryCheck.name(3, JOBS.get(3)));
        assertTrue(QuarryCheck.name(RESTORER, JOBS.get(RESTORER)).contains("the restorer"));
    }

    static long[] blocks(long miner, long restorer) {
        long[] b = new long[JOBS.size()];
        for (int i = 0; i < b.length; i++) b[i] = JOBS.get(i).restore() ? restorer : miner;
        return b;
    }

    @Test
    void validWhenEveryQuarryDidItsShare() {
        long[] b = blocks(1000, 30); // the restorer fills slower: only held to more than 0
        b[firstMiner()] = 500; // exactly half the median: still valid
        QuarryCheck.Verdict v = QuarryCheck.blocks(b, JOBS);
        assertTrue(v.valid(), v.why().toString());
        assertEquals(1000, v.minerMedian());
    }

    @Test
    void invalidWhenAQuarryDidNone() {
        long[] b = blocks(1000, 0);
        QuarryCheck.Verdict v = QuarryCheck.blocks(b, JOBS);
        assertFalse(v.valid());
        assertEquals(1, v.why().size());
        assertTrue(v.why().get(0).contains("the restorer") && v.why().get(0).contains("did 0 blocks"), v.why().toString());
        b = blocks(1000, 30);
        b[firstMiner()] = 0;
        assertFalse(QuarryCheck.blocks(b, JOBS).valid());
    }

    @Test
    void invalidWhenAMinerIsFarBelowTheOthers() {
        long[] b = blocks(1000, 30);
        int m = firstMiner();
        b[m] = 499;
        QuarryCheck.Verdict v = QuarryCheck.blocks(b, JOBS);
        assertFalse(v.valid());
        assertEquals(List.of(QuarryCheck.name(m, JOBS.get(m)) + " mined 499, under half the miners' median 1000.0"), v.why());
    }

    @Test
    void median() {
        assertEquals(0, QuarryCheck.median(new long[0]));
        assertEquals(3, QuarryCheck.median(new long[]{5, 1, 3}));
        assertEquals(2.5, QuarryCheck.median(new long[]{4, 1, 3, 2}));
    }

    static int firstMiner() {
        return RESTORER == 0 ? 1 : 0;
    }
}
