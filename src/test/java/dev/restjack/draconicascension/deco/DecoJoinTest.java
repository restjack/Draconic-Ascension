package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.deco.DecoJoin.Piece;
import dev.restjack.draconicascension.deco.DecoJoin.Side;
import dev.restjack.draconicascension.deco.DecoJoin.Stack;
import org.junit.jupiter.api.Test;

/** Issue #71: the join rules (neighbour mask to face pieces, lantern pillars). */
class DecoJoinTest {
    private static int mask(Side... sides) {
        int m = 0;
        for (Side s : sides) m |= s.bit();
        return m;
    }

    @Test
    void aLoneBlockKeepsTheOldLook() {
        for (Side face : Side.values()) {
            Side[][] ax = DecoJoin.axes(face);
            for (Side du : ax[0])
                for (Side dv : ax[1]) {
                    assertEquals(Piece.OLD, DecoJoin.piece(0, face, du, dv, false), face + " " + du + " " + dv);
                    assertEquals(Piece.CORNER, DecoJoin.piece(0, face, du, dv, true), "own frame: the corner is the old texture");
                }
        }
    }

    @Test
    void aRowOfTwo() {
        int west = mask(Side.EAST); // the west block of a row running east
        assertEquals(Piece.U, DecoJoin.piece(west, Side.NORTH, Side.EAST, Side.UP, false), "the half towards the other block is an edge");
        assertEquals(Piece.CORNER, DecoJoin.piece(west, Side.NORTH, Side.WEST, Side.UP, false), "the far half is a group corner");
        assertEquals(Piece.U, DecoJoin.piece(west, Side.UP, Side.EAST, Side.SOUTH, false), "the top face too");
        assertEquals(Piece.OLD, DecoJoin.piece(west, Side.WEST, Side.NORTH, Side.UP, false), "the end face has no joined side: old look");
        assertEquals(Piece.CORNER, DecoJoin.piece(west, Side.WEST, Side.NORTH, Side.UP, true), "a lamp's end face is its corner piece");
    }

    @Test
    void aColumnUsesTheVPiece() {
        assertEquals(Piece.V, DecoJoin.piece(mask(Side.UP), Side.SOUTH, Side.WEST, Side.UP, true));
        assertEquals(Piece.V, DecoJoin.piece(mask(Side.UP), Side.EAST, Side.NORTH, Side.UP, true));
        assertEquals(Piece.V, DecoJoin.piece(mask(Side.SOUTH), Side.UP, Side.EAST, Side.SOUTH, true), "floors: v runs north to south");
    }

    @Test
    void theMiddleOfAThreeByThreeWall() {
        int middle = mask(Side.WEST, Side.EAST, Side.UP, Side.DOWN);
        Side[][] ax = DecoJoin.axes(Side.NORTH);
        for (Side du : ax[0])
            for (Side dv : ax[1]) {
                assertEquals(Piece.MIDDLE, DecoJoin.piece(middle, Side.NORTH, du, dv, false));
                assertEquals(Piece.MIDDLE, DecoJoin.piece(middle, Side.SOUTH, du, dv, true));
            }
        // the wall's top middle block: the top halves of its front are edges along u
        int top = mask(Side.WEST, Side.EAST, Side.DOWN);
        assertEquals(Piece.U, DecoJoin.piece(top, Side.NORTH, Side.WEST, Side.UP, false));
        assertEquals(Piece.MIDDLE, DecoJoin.piece(top, Side.NORTH, Side.WEST, Side.DOWN, false));
    }

    @Test
    void sidesOutOfTheFaceAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> DecoJoin.piece(0, Side.UP, Side.UP, Side.NORTH, false));
        assertThrows(IllegalArgumentException.class, () -> DecoJoin.piece(0, Side.NORTH, Side.DOWN, Side.WEST, false), "u first");
    }

    @Test
    void sides() {
        for (Side s : Side.values()) assertEquals(s, s.opposite().opposite());
        assertEquals(Side.SOUTH, Side.NORTH.opposite());
        assertEquals("west", Side.WEST.key());
    }

    @Test
    void lanternPillars() {
        assertEquals(Stack.SINGLE, DecoJoin.stack(false, false));
        assertEquals(Stack.BOTTOM, DecoJoin.stack(false, true));
        assertEquals(Stack.MIDDLE, DecoJoin.stack(true, true));
        assertEquals(Stack.TOP, DecoJoin.stack(true, false));
    }
}
