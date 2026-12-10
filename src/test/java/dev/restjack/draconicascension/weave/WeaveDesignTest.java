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
    void playerTurnsFromCopyToPasteFacing() {
        assertEquals(0, WeaveDesign.playerTurns(NORTH, NORTH));
        assertEquals(1, WeaveDesign.playerTurns(NORTH, EAST), "#319: copied facing north, pasted facing east: a quarter turn");
        assertEquals(2, WeaveDesign.playerTurns(EAST, WEST));
        assertEquals(3, WeaveDesign.playerTurns(SOUTH, EAST));
        assertEquals(0, WeaveDesign.playerTurns(-1, EAST), "a design from before #319 has no facing: no turn");
        assertEquals(0, WeaveDesign.playerTurns(NORTH, -1), "no player: no turn");
    }

    @Test
    void ioToIoTurnsByThePlayerAndKeepsUpAndDown() {
        // design side NORTH goes on EAST after a quarter turn; up and down stay
        assertArrayEquals(new int[]{DOWN, UP, WEST, EAST, SOUTH, NORTH}, WeaveDesign.sideMap(false, -1, false, 0, 0b111111, 1));
        assertArrayEquals(new int[]{DOWN, UP, SOUTH, NORTH, EAST, WEST}, WeaveDesign.sideMap(false, -1, false, 0, 0, 2));
        assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5}, WeaveDesign.sideMap(false, -1, false, 0, 0, 0), "no turn: the same sides");
        assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5}, WeaveDesign.sideMap(false, -1, false, 0, 0, 4), "four turns: the same sides");
        assertEquals(1, WeaveDesign.threadTurns(false, -1, false, 0, 1), "the threads turn with it");
        assertEquals(3, WeaveDesign.threadTurns(false, -1, false, 0, -1));
    }

    @Test
    void everyDesignSideLandsOnceWhateverTheTurn() {
        for (int t = 0; t < 4; t++) {
            int[] map = WeaveDesign.sideMap(false, -1, false, 0, 0, t);
            int seen = 0;
            for (int target = 0; target < 6; target++) {
                seen |= 1 << map[target];
                assertEquals(WeaveDesign.turnSide(map[target], t), target, "design side " + map[target] + " turned lands on " + target);
            }
            assertEquals(63, seen, "nothing lost or doubled, turn " + t);
        }
    }

    @Test
    void tapAndIoMixTurnByThePlayer() {
        assertArrayEquals(new int[]{N, N, N, N, SOUTH, N}, WeaveDesign.sideMap(true, SOUTH, false, 0, 1 << SOUTH, 1), "Tap south, a quarter turn: on the I/O's west");
        assertArrayEquals(new int[]{N, N, N, N, N, NORTH}, WeaveDesign.sideMap(false, -1, true, EAST, 1 << NORTH | 1 << UP, 1), "I/O to a Tap facing east: the design's north");
        assertArrayEquals(new int[]{N, N, N, N, N, UP}, WeaveDesign.sideMap(false, -1, true, EAST, 1 << UP, 1), "else the only side in use");
        assertArrayEquals(new int[]{N, N, N, N, N, NORTH}, WeaveDesign.sideMap(true, NORTH, true, EAST, 1 << NORTH, 3), "Tap to Tap ignores the player");
        assertEquals(1, WeaveDesign.threadTurns(true, NORTH, true, EAST, 3));
        assertEquals(2, WeaveDesign.threadTurns(true, NORTH, false, 0, 2));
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
