package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #556: the running frame's maths ({@link QuarryBorder}). */
class QuarryBorderTest {
    private static final int[] PIECE = {16, 32, 31, 47, 80, -60};

    @Test
    void outlineIsLevelOverTheHighestCorner() {
        assertEquals(72.1, QuarryBorder.topY(new int[]{64, 72, 66, 70}), 1e-9);
        double[][] b = QuarryBorder.beams(PIECE, 72.1, QuarryBorder.NO_DEPTH);
        for (int i = 0; i < 4; i++) {
            assertEquals(72.1, b[i][1], 1e-9, "edge " + i + " starts at the outline's height");
            assertEquals(72.1, b[i][4], 1e-9, "edge " + i + " ends at the outline's height");
        }
    }

    @Test
    void edgesRunRoundThePieceOuterSides() {
        double[][] b = QuarryBorder.beams(PIECE, 70, QuarryBorder.NO_DEPTH);
        assertArrayEquals(new double[]{16, 70, 32, 32, 70, 32}, b[0], 1e-9, "north");
        assertArrayEquals(new double[]{32, 70, 32, 32, 70, 48}, b[1], 1e-9, "east");
        assertArrayEquals(new double[]{32, 70, 48, 16, 70, 48}, b[2], 1e-9, "south");
        assertArrayEquals(new double[]{16, 70, 48, 16, 70, 32}, b[3], 1e-9, "west");
    }

    @Test
    void cornerBeamsGoDownToTheLayerBeingMined() {
        assertNull(QuarryBorder.beams(PIECE, 70, QuarryBorder.NO_DEPTH)[4], "no head yet: no corner beams");
        assertNull(QuarryBorder.beams(PIECE, 70, 70)[4], "not dug under the outline yet");
        double[][] b = QuarryBorder.beams(PIECE, 70.1, 40);
        for (int i = 4; i < 8; i++) {
            assertEquals(70.1, b[i][1], 1e-9);
            assertEquals(40, b[i][4], 1e-9, "down to the layer");
            assertEquals(b[i][0], b[i][3], 1e-9, "straight down");
            assertEquals(b[i][2], b[i][5], 1e-9, "straight down");
        }
        assertEquals(-60, QuarryBorder.beams(PIECE, 70, -64)[4][4], 1e-9, "never under the piece's bottom");
    }

    @Test
    void depthKeepsTheDeepestLayer() {
        int d = QuarryBorder.NO_DEPTH;
        d = QuarryBorder.deeper(d, 60);
        d = QuarryBorder.deeper(d, 62);
        assertEquals(60, d);
        assertEquals(55, QuarryBorder.deeper(d, 55));
    }

    /** #592: the reused-array form writes the same beams and says how many: 4 edges, or 8 with the corner beams. */
    @Test
    void intoMatchesAndCounts() {
        double[][] out = new double[8][6];
        assertEquals(4, QuarryBorder.beamsInto(PIECE, 70, QuarryBorder.NO_DEPTH, out));
        double[][] fresh = QuarryBorder.beams(PIECE, 70, 40);
        assertEquals(8, QuarryBorder.beamsInto(PIECE, 70, 40, out));
        for (int i = 0; i < 8; i++) assertArrayEquals(fresh[i], out[i], 1e-9, "beam " + i);
    }
}
