package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #511 part 1: the Crystal Quarry's numbers, lane shape and cursor (no game needed). */
class QuarryMathTest {
    private static final QuarryMath.Tuning U = QuarryMath.Tuning.DEFAULT;

    @Test
    void tierNumbersAsDecided() {
        assertArrayEquals(new double[]{2, 4, 16, 64, 128}, U.speed());
        assertArrayEquals(new long[]{5_000, 4_000, 3_200, 2_500, 0}, U.opPerBlock());
        assertArrayEquals(new int[]{1, 1, 2, 3, 3}, U.laneWidth());
        assertArrayEquals(new int[]{1, 1, 2, 3, 3}, QuarryMath.HEADS);
        assertEquals(144, U.maxChunks());
        assertFalse(U.onlyOwnerOnline());
    }

    @Test
    void costHasTheDistanceFee() {
        assertEquals(5_000, QuarryMath.cost(U, QuarryMath.DRAKE, 0));
        assertEquals(5_100, QuarryMath.cost(U, QuarryMath.DRAKE, 1));
        assertEquals(6_000, QuarryMath.cost(U, QuarryMath.DRAKE, 10)); // +2% a chunk
        assertEquals(2_750, QuarryMath.cost(U, QuarryMath.CHAOTIC, 10)); // +1% a chunk
        assertEquals(0, QuarryMath.cost(U, QuarryMath.CREATIVE, 50));
        assertEquals(3, QuarryMath.distance(-3, 2)); // chunks away: the larger of the two
    }

    @Test
    void laneStartsNextToTheControllerAndGoesOut() {
        QuarryMath.Lane north = new QuarryMath.Lane(QuarryMath.NORTH, 1, 3, false);
        assertEquals(3, north.total());
        assertArrayEquals(new int[]{0, -1}, north.offset(0));
        assertArrayEquals(new int[]{0, -3}, north.offset(2));
        QuarryMath.Lane east = new QuarryMath.Lane(QuarryMath.EAST, 1, 2, false);
        assertArrayEquals(new int[]{1, 0}, east.offset(0));
        assertArrayEquals(new int[]{2, 0}, east.offset(1));
    }

    @Test
    void wideLaneIsCentredAndTurnComesBackOneWidthOver() {
        QuarryMath.Lane l = new QuarryMath.Lane(QuarryMath.NORTH, 3, 2, true);
        assertEquals(12, l.total());
        // the first row across: west, middle, east (centred on the controller's chunk)
        assertArrayEquals(new int[]{-1, -1}, l.offset(0));
        assertArrayEquals(new int[]{0, -1}, l.offset(1));
        assertArrayEquals(new int[]{1, -1}, l.offset(2));
        // the way back: three chunks to the east, from the far end
        assertArrayEquals(new int[]{2, -2}, l.offset(6));
        assertArrayEquals(new int[]{4, -1}, l.offset(11));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < l.total(); i++) assertTrue(seen.add(l.offset(i)[0] + "," + l.offset(i)[1]), "each chunk once");
        // even width: the extra chunk on the right
        QuarryMath.Lane two = new QuarryMath.Lane(QuarryMath.NORTH, 2, 1, false);
        assertArrayEquals(new int[]{0, -1}, two.offset(0));
        assertArrayEquals(new int[]{1, -1}, two.offset(1));
    }

    @Test
    void capCountsTheWholeArea() {
        assertEquals(144, QuarryMath.maxLength(U, QuarryMath.DRAKE, false));
        assertEquals(72, QuarryMath.maxLength(U, QuarryMath.DRAKE, true));
        assertEquals(48, QuarryMath.maxLength(U, QuarryMath.CHAOTIC, false));
        assertEquals(24, QuarryMath.maxLength(U, QuarryMath.CREATIVE, true));
        assertTrue(QuarryMath.fits(U, new QuarryMath.Lane(QuarryMath.NORTH, 3, 24, true)));
        assertFalse(QuarryMath.fits(U, new QuarryMath.Lane(QuarryMath.NORTH, 3, 25, true)));
    }

    @Test
    void cursorGoesTopDownLayerByLayer() {
        QuarryMath.Cursor c = new QuarryMath.Cursor();
        assertTrue(c.begin(5, 4));
        List<Integer> ys = new ArrayList<>();
        boolean done = false;
        int steps = 0;
        while (!done) {
            ys.add(c.y);
            done = c.advance(4);
            steps++;
        }
        assertEquals(2 * QuarryMath.CELLS, steps, "two layers of 256 blocks");
        assertEquals(5, ys.get(0));
        assertEquals(4, ys.get(ys.size() - 1));
        assertEquals(1, c.index, "on to the next chunk");
        assertFalse(c.started());
        assertFalse(c.begin(3, 4), "nothing above the floor: skipped to the next chunk");
        assertEquals(2, c.index);
    }

    @Test
    void floorAndStates() {
        assertEquals(-64, QuarryMath.floor(QuarryMath.FLOOR_BEDROCK, -64, 319));
        assertEquals(-64, QuarryMath.floor(-200, -64, 319));
        assertEquals(12, QuarryMath.floor(12, -64, 319));
        assertEquals(2, QuarryMath.loadedChunks(QuarryMath.State.RUNNING));
        assertEquals(1, QuarryMath.loadedChunks(QuarryMath.State.NO_POWER));
        assertEquals(1, QuarryMath.loadedChunks(QuarryMath.State.OUTPUT_FULL));
        assertEquals(0, QuarryMath.loadedChunks(QuarryMath.State.FINISHED));
        assertEquals(0, QuarryMath.loadedChunks(QuarryMath.State.OWNER_AWAY));
        for (QuarryMath.State s : QuarryMath.State.values()) assertEquals(s, QuarryMath.State.of(s.ordinal()));
    }
}
