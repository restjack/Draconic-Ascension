package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #81: Weave designs: which side goes where, how a Tap's design turns, and "keep my colours". */
class WeaveDesignTest {
    private static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5, N = WeaveDesign.NONE;

    @Test
    void turnsClockwiseSeenFromAbove() {
        assertEquals(0, WeaveDesign.turns(NORTH, NORTH));
        assertEquals(1, WeaveDesign.turns(NORTH, EAST));
        assertEquals(2, WeaveDesign.turns(NORTH, SOUTH));
        assertEquals(3, WeaveDesign.turns(NORTH, WEST));
        assertEquals(1, WeaveDesign.turns(WEST, NORTH));
        assertEquals(0, WeaveDesign.turns(UP, NORTH), "up or down: no turn");
        assertEquals(0, WeaveDesign.turns(EAST, DOWN));
    }

    @Test
    void turnSideKeepsUpAndDown() {
        assertEquals(EAST, WeaveDesign.turnSide(NORTH, 1));
        assertEquals(WEST, WeaveDesign.turnSide(SOUTH, 1));
        assertEquals(NORTH, WeaveDesign.turnSide(WEST, 1));
        assertEquals(SOUTH, WeaveDesign.turnSide(NORTH, 2));
        assertEquals(UP, WeaveDesign.turnSide(UP, 3));
        assertEquals(DOWN, WeaveDesign.turnSide(DOWN, 1));
        for (int s = 0; s < 6; s++) assertEquals(s, WeaveDesign.turnSide(s, 4), "four turns is the same side");
    }

    @Test
    void turnOffsetFollowsTheSides() {
        assertArrayEquals(new int[]{1, 0, 0}, WeaveDesign.turnOffset(0, 0, -1, 1), "one north turns to one east");
        assertArrayEquals(new int[]{0, 2, 3}, WeaveDesign.turnOffset(0, 2, -3, 2), "half a turn; up stays");
        assertArrayEquals(new int[]{-2, 0, 0}, WeaveDesign.turnOffset(0, 0, -2, 3));
        assertArrayEquals(new int[]{4, 1, -5}, WeaveDesign.turnOffset(4, 1, -5, 0));
    }

    @Test
    void ioToIoEverySideToTheSameSide() {
        assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5}, WeaveDesign.sideMap(false, -1, false, 0, 0b000101));
    }

    @Test
    void tapToTapFrontToFront() {
        assertArrayEquals(new int[]{N, N, N, N, N, NORTH}, WeaveDesign.sideMap(true, NORTH, true, EAST, 1 << NORTH));
        assertEquals(1, WeaveDesign.threadTurns(true, NORTH, true, EAST));
        assertEquals(0, WeaveDesign.threadTurns(true, NORTH, true, DOWN), "a Tap facing down: threads stay");
    }

    @Test
    void tapToIoLandsOnTheSameWorldSide() {
        assertArrayEquals(new int[]{N, N, N, N, WEST, N}, WeaveDesign.sideMap(true, WEST, false, 0, 1 << WEST));
        assertEquals(0, WeaveDesign.threadTurns(true, WEST, false, 0));
    }

    @Test
    void ioToTapTakesTheMatchingSideElseTheOnlyOne() {
        assertArrayEquals(new int[]{N, N, N, SOUTH, N, N}, WeaveDesign.sideMap(false, -1, true, SOUTH, 1 << SOUTH | 1 << UP), "the side the Tap faces");
        assertArrayEquals(new int[]{N, N, N, UP, N, N}, WeaveDesign.sideMap(false, -1, true, SOUTH, 1 << UP), "the only side in use");
        assertArrayEquals(new int[]{N, N, N, N, N, N}, WeaveDesign.sideMap(false, -1, true, SOUTH, 1 << UP | 1 << EAST), "two other sides: nothing");
        assertArrayEquals(new int[]{N, N, N, N, N, N}, WeaveDesign.sideMap(false, -1, true, SOUTH, 0), "nothing in use: nothing");
    }

    @Test
    void touchingFaceStaysTouching() {
        assertEquals(WEST, WeaveDesign.face(SOUTH, NORTH, EAST, 1), "north side used the south face; on the east side it is the west face");
        assertEquals(EAST, WeaveDesign.face(NORTH, NORTH, EAST, 1), "a face picked by hand turns with the design");
        assertEquals(UP, WeaveDesign.face(UP, NORTH, NORTH, 0));
    }

    @Test
    void keepMyColours() {
        assertEquals(7, WeaveDesign.colour(false, true, 3, 7), "off: the design's colour");
        assertEquals(3, WeaveDesign.colour(true, true, 3, 7), "on: the colour the target end had picked");
        assertEquals(7, WeaveDesign.colour(true, false, 3, 7), "on, but nothing picked there: the design's");
    }

    @Test
    void namesFillOnlyUnnamedColours() {
        assertTrue(WeaveDesign.fillName(false, "", "Ore"));
        assertFalse(WeaveDesign.fillName(false, "Coal", "Ore"), "never overwrite a name");
        assertFalse(WeaveDesign.fillName(true, "", "Ore"), "keep my colours: names stay");
        assertFalse(WeaveDesign.fillName(false, "", ""));
    }
}
