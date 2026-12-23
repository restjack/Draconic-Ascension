package dev.restjack.draconicascension.weave.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #217: link beams and Binder threads start and end on each crystal's gem: a Tap's small gem whatever its facing, an I/O's big one. */
class WeaveGemPointTest {
    private static final float PX = 1F / 16F, EPS = 1e-6F;
    /** The I/O diamond's pavilion depth and crown height (WeaveRenderer), and the Tap model's emitter top and box depth, from the faced block. */
    private static final float PAVILION = 4 * PX, CROWN = 2 * PX, TAP_EMITTER_TOP = 3 * PX, TAP_DEPTH = 8 * PX, IO_EMITTER_TOP = 6.5F * PX;
    /** Direction steps by ordinal: down, up, north, south, west, east. */
    private static final int[][] STEP = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** How far a point in the block is from the face the Tap is placed on (the faced block's side). */
    private static float fromFace(float[] p, int[] d) {
        float along = (p[0] - 0.5F) * d[0] + (p[1] - 0.5F) * d[1] + (p[2] - 0.5F) * d[2]; // toward the faced block
        return 0.5F - along;
    }

    @Test
    void tapGemPointSitsOnItsGemForEveryFacing() {
        float s = WeaveGemPoint.TAP_GEM_SCALE;
        for (int side = 0; side < 6; side++) {
            int[] d = STEP[side];
            float[] g = WeaveGemPoint.of(side);
            for (int a = 0; a < 3; a++)
                if (d[a] == 0) assertEquals(0.5F, g[a], EPS, "facing " + side + ": on the emitter's axis");
            float girdle = fromFace(g, d);
            assertEquals(6.5F * PX, girdle, EPS, "facing " + side + ": the girdle 6.5 px from the faced block");
            float tip = girdle - s * PAVILION, top = girdle + s * CROWN;
            assertTrue(tip > TAP_EMITTER_TOP, "facing " + side + ": the gem's point is over the emitter, not in it");
            assertTrue(top <= TAP_DEPTH, "facing " + side + ": the gem is inside the Tap's box");
        }
    }

    @Test
    void ioAndRelayPointIsTheBigGemsGirdle() {
        float[] g = WeaveGemPoint.of(-1);
        assertArrayEquals(new float[]{0.5F, 13.5F * PX, 0.5F}, g, EPS);
        assertTrue(g[1] - PAVILION > IO_EMITTER_TOP, "over the I/O's emitter");
        assertArrayEquals(g, WeaveGemPoint.of(6), EPS, "a bad facing falls back to the I/O point");
    }

    @Test
    void beamFromAnIoEndsOnTheTapGemNotAboveIt() {
        // the in-game case: an I/O draws the beam to a Tap facing down onto a chest, one block lower and two to the side
        float[] end = WeaveGemPoint.beamEnd(-2, -1, 0, 0);
        assertArrayEquals(new float[]{-1.5F, -1 + 6.5F * PX, 0.5F}, end, EPS);
    }

    @Test
    void aBeamIsTheSameLineWhicheverEndDrawsIt() {
        int[][] offsets = {{0, -1, 0}, {3, 2, -4}, {-5, 0, 1}, {0, 7, 0}};
        for (int a = -1; a < 6; a++)
            for (int b = -1; b < 6; b++)
                for (int[] o : offsets) {
                    float[] fromA = WeaveGemPoint.of(a), toB = WeaveGemPoint.beamEnd(o[0], o[1], o[2], b);
                    float[] fromB = WeaveGemPoint.of(b), toA = WeaveGemPoint.beamEnd(-o[0], -o[1], -o[2], a);
                    for (int k = 0; k < 3; k++) {
                        assertEquals(fromA[k], toA[k] + o[k], EPS, "A's end, drawn by B");
                        assertEquals(toB[k], fromB[k] + o[k], EPS, "B's end, drawn by A");
                    }
                }
    }

    @Test
    void aSunkCrystalsGemMovesDownAtBothEndsOfItsBeams() { // #668
        float[] g = WeaveGemPoint.of(-1, 8);
        assertArrayEquals(new float[]{0.5F, WeaveGemPoint.GIRDLE_Y - 8 * PX, 0.5F}, g, EPS, "an I/O on a bottom slab");
        assertArrayEquals(WeaveGemPoint.of(0), WeaveGemPoint.of(0, 8), EPS, "a Tap never sinks");
        int[][] offsets = {{0, -1, 0}, {3, 2, -4}};
        for (int sa = 0; sa <= 15; sa += 5)
            for (int sb = 0; sb <= 15; sb += 3)
                for (int[] o : offsets) {
                    float[] fromA = WeaveGemPoint.of(-1, sa), toB = WeaveGemPoint.beamEnd(o[0], o[1], o[2], -1, sb);
                    float[] fromB = WeaveGemPoint.of(-1, sb), toA = WeaveGemPoint.beamEnd(-o[0], -o[1], -o[2], -1, sa);
                    for (int k = 0; k < 3; k++) {
                        assertEquals(fromA[k], toA[k] + o[k], EPS, "A's end, drawn by B");
                        assertEquals(toB[k], fromB[k] + o[k], EPS, "B's end, drawn by A");
                    }
                }
    }
}
