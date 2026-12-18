package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #534: the Jobs tab card's numbers ({@link QuarryJobCard}): which card, progress, percent, time left. */
class QuarryJobCardTest {
    private static int[] piece(int st) {
        return new int[]{0, 0, st, -1, 0};
    }

    @Test
    void cardByState() {
        assertEquals(QuarryJobCard.Kind.RUNNING, QuarryJobCard.kind(true, false, false));
        assertEquals(QuarryJobCard.Kind.RUNNING, QuarryJobCard.kind(true, true, true), "a set job wins");
        assertEquals(QuarryJobCard.Kind.DONE, QuarryJobCard.kind(false, true, true));
        assertEquals(QuarryJobCard.Kind.IDLE, QuarryJobCard.kind(false, true, false), "an old save's finished job without a summary");
        assertEquals(QuarryJobCard.Kind.IDLE, QuarryJobCard.kind(false, false, false));
    }

    @Test
    void progressFromTheMap() {
        int[][] map = {piece(QuarryJobCard.MAP_DONE), piece(QuarryJobCard.MAP_SKIPPED), piece(QuarryJobCard.MAP_WORKING), piece(QuarryJobCard.MAP_WAITING)};
        assertEquals(0.5, QuarryJobCard.progress(map, 4, 0, 16, false, 0, 0), 1e-9, "done and skipped count whole");
        assertEquals(0.625, QuarryJobCard.progress(map, 4, 8, 16, false, 0, 0), 1e-9, "the working piece by its steps");
        assertEquals(0, QuarryJobCard.progress(new int[0][], 0, 0, 16, false, 0, 0), "no job");
        assertEquals(0, QuarryJobCard.progress(new int[0][], 12, 0, 16, false, 0, 0), "no map yet");
        assertEquals(0.25, QuarryJobCard.progress(map, 4, 0, 16, true, 2_000, 8_000), 1e-9, "a fill by blocks");
        assertEquals(0.5, QuarryJobCard.progress(map, 4, 0, 16, true, 2_000, 0), 1e-9, "a fill with no total: by the map");
        assertEquals(1, QuarryJobCard.progress(map, 4, 0, 16, true, 9_000, 8_000), 1e-9, "never past the end");
    }

    @Test
    void percentShowsHundredOnlyAtTheEnd() {
        assertEquals(0, QuarryJobCard.percent(0));
        assertEquals(42, QuarryJobCard.percent(0.429));
        assertEquals(99, QuarryJobCard.percent(0.9999));
        assertEquals(100, QuarryJobCard.percent(1));
    }

    @Test
    void timeLeftAtThePaceSoFar() {
        assertEquals(-1, QuarryJobCard.secondsLeft(20 * 60, 0.005), "too little done to tell");
        assertEquals(-1, QuarryJobCard.secondsLeft(0, 0.5), "no time worked yet");
        assertEquals(60, QuarryJobCard.secondsLeft(20 * 60, 0.5), "a minute for half: a minute more");
        assertEquals(180, QuarryJobCard.secondsLeft(20 * 60, 0.25));
        assertEquals(0, QuarryJobCard.secondsLeft(20 * 60, 1));
    }

    /** #573: a waiting job shows "waiting", not a time left; Restoring on the status line while it puts land back. */
    @Test
    void waitingAndRestoring() {
        assertTrue(QuarryJobCard.waiting(QuarryMath.State.NO_BLOCKS));
        assertTrue(QuarryJobCard.waiting(QuarryMath.State.NO_POWER));
        assertTrue(QuarryJobCard.waiting(QuarryMath.State.OUTPUT_FULL));
        assertFalse(QuarryJobCard.waiting(QuarryMath.State.RUNNING));
        assertFalse(QuarryJobCard.waiting(QuarryMath.State.RESTORING));
        assertFalse(QuarryJobCard.waiting(QuarryMath.State.LOADING));
        assertTrue(QuarryJobCard.restoring(QuarryMath.State.RESTORING));
        assertTrue(QuarryJobCard.restoring(QuarryMath.State.NO_BLOCKS));
        assertFalse(QuarryJobCard.restoring(QuarryMath.State.RUNNING));
    }
}
