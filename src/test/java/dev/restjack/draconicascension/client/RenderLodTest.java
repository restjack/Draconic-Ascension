package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Job 21 R1-R3: the LOD distances, the beam distance and the nearest-N pick (Field Crystal arcs, Catalyst lines). */
class RenderLodTest {
    @Test
    void distancesAreTheAgreedOnes() {
        assertEquals(40, RenderLod.ANIMATED);
        assertEquals(64, RenderLod.CATALYST_MODEL);
        assertEquals(32, RenderLod.CORE_SHELL);
    }

    @Test
    void withinCountsTheEdgeAndNothingPastIt() {
        assertTrue(RenderLod.within(0, RenderLod.ANIMATED));
        assertTrue(RenderLod.within(40 * 40, RenderLod.ANIMATED));
        assertFalse(RenderLod.within(40 * 40 + 0.01, RenderLod.ANIMATED));
        assertTrue(RenderLod.within(63.9 * 63.9, RenderLod.CATALYST_MODEL));
        assertFalse(RenderLod.within(64.1 * 64.1, RenderLod.CATALYST_MODEL));
        assertFalse(RenderLod.within(33 * 33, RenderLod.CORE_SHELL));
    }

    /** #223: the crystal far ramp ends at the range; 64 is the old ramp exactly. */
    @Test
    void crystalFarEndsAtTheRange() {
        assertEquals(0, RenderLod.crystalFar(0, 48));
        assertEquals(1, RenderLod.crystalFar(48 * 48 + 5, 48));
        assertEquals(1, RenderLod.crystalFar(100 * 100, 48));
        assertTrue(RenderLod.crystalFar(47 * 47, 48) < 1, "still animated just inside the range");
        for (double d : new double[]{0, 10, 400, 2000, 4100, 5000})
            assertEquals((float) Math.max(0, Math.min(1, (d - 5) / 4096)), RenderLod.crystalFar(d, 64), "64 is the old ramp");
    }

    /** #223 FPS bench: range 0 (the far-look step, under the config's minimum) is the far look at every distance, never NaN. */
    @Test
    void crystalFarRangeZeroIsAlwaysFar() {
        for (double d : new double[]{0, 4, 5, 6, 100, 10000}) assertEquals(1, RenderLod.crystalFar(d, 0));
    }

    /** #223: every crystal renderer takes its far factor from the one ramp, so "Animated range" reaches all of them. */
    @Test
    void noRendererKeepsItsOwnFarRamp() throws java.io.IOException {
        try (var files = java.nio.file.Files.walk(java.nio.file.Path.of("src/main/java/dev/restjack/draconicascension"))) {
            for (var f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String src = java.nio.file.Files.readString(f);
                assertFalse(src.contains("- 5) / 4096"), f + " has its own far ramp; use CrystalCache.far");
            }
        }
    }

    @Test
    void segmentDistanceUsesTheNearestPoint() {
        // a long beam passing right by the player is near, though both ends are far
        assertEquals(1, RenderLod.segmentDistSq(0, 1, 0, -100, 0, 0, 100, 0, 0), 1e-9);
        // past an end: distance to that end
        assertEquals(25, RenderLod.segmentDistSq(13, 4, 0, 0, 0, 0, 10, 0, 0), 1e-9);
        assertEquals(25, RenderLod.segmentDistSq(-3, 4, 0, 0, 0, 0, 10, 0, 0), 1e-9);
        // a zero-length segment is a point
        assertEquals(3, RenderLod.segmentDistSq(1, 1, 1, 0, 0, 0, 0, 0, 0), 1e-9);
    }

    @Test
    void nearestKeepsEverythingUpToTheLimitInOrder() {
        assertArrayEquals(new int[]{0, 1, 2}, RenderLod.nearest(new double[]{9, 1, 5}, 3));
        assertArrayEquals(new int[]{0, 1, 2}, RenderLod.nearest(new double[]{9, 1, 5}, 32));
        assertArrayEquals(new int[0], RenderLod.nearest(new double[0], 32));
    }

    @Test
    void nearestPicksTheSmallestInIndexOrder() {
        assertArrayEquals(new int[]{1, 3}, RenderLod.nearest(new double[]{9, 1, 5, 2}, 2));
        // ties go to the lower index
        assertArrayEquals(new int[]{0, 2}, RenderLod.nearest(new double[]{4, 7, 4, 4}, 2));
        assertArrayEquals(new int[0], RenderLod.nearest(new double[]{1, 2}, 0));
    }

    @Test
    void nearestThirtyTwoOfFortyMachines() {
        // R3: 40 machines, the 32 nearest get arcs, none of the 8 farthest does
        double[] d = new double[40];
        Random r = new Random(7);
        for (int i = 0; i < d.length; i++) d[i] = r.nextDouble() * 1000;
        int[] pick = RenderLod.nearest(d, 32);
        assertEquals(32, pick.length);
        double cut = RenderLod.cutoff(d, pick);
        int below = 0;
        for (double v : d) if (v <= cut) below++;
        assertEquals(32, below);
        for (int i = 1; i < pick.length; i++) assertTrue(pick[i] > pick[i - 1]);
    }

    @Test
    void cutoffIsTheFarthestPicked() {
        double[] d = {9, 1, 5, 2};
        assertEquals(2, RenderLod.cutoff(d, RenderLod.nearest(d, 2)));
        assertEquals(-1, RenderLod.cutoff(d, new int[0]));
    }

    /** #425: a round band keeps its full segments up close and in previews, and only drops them under half a 4K pixel. */
    @Test
    void roundSegmentsDropOnlyUnderHalfAPixel() {
        assertEquals(32, RenderLod.roundSegments(0.135, 0, 32), "the shape export and screen previews: full");
        assertEquals(32, RenderLod.roundSegments(0.135, 1, 32), "one block away: full");
        int last = 32;
        for (double d = 0.5; d < 200; d += 0.5) {
            int n = RenderLod.roundSegments(0.135, d * d, 32);
            assertTrue(n == 12 || n == 16 || n == 24 || n == 32, "a step: " + n);
            assertTrue(n <= last, "never more segments further away");
            last = n;
            if (n < 32) {
                double sagitta = 0.135 * (1 - Math.cos(Math.PI / n));
                assertTrue(sagitta <= d * RenderLod.PIXEL_AT_ONE_BLOCK / 2, "under half a pixel at " + d);
            }
        }
        assertEquals(12, last, "far away: the fewest");
        assertEquals(8, RenderLod.roundSegments(0.135, 100 * 100, 8), "never more than full");
        // a pixel at 2160 high and 70 degrees: about 1/1543 of a block one block away
        assertEquals(2 * Math.tan(Math.toRadians(35)) / 2160, RenderLod.PIXEL_AT_ONE_BLOCK, 1e-12);
    }

    /** #425: the bench's pedestals (4 to 20 blocks) draw their gyro rings with half the segments or fewer from about 9 blocks. */
    @Test
    void benchPedestalRingsAreCheaper() {
        assertEquals(24, RenderLod.roundSegments(0.135, 5 * 5, 32));
        assertEquals(16, RenderLod.roundSegments(0.135, 9 * 9, 32));
        assertEquals(12, RenderLod.roundSegments(0.135, 20 * 20, 32));
    }

    /** #480: a renderer that draws the whole block reaches past the chunks round it; never under the game's 64. */
    @Test
    void wholeBlockViewCoversTheRenderDistance() {
        assertEquals(64, RenderLod.DEFAULT_VIEW);
        assertEquals(64, RenderLod.wholeBlockView(0));
        assertEquals(64, RenderLod.wholeBlockView(-3));
        for (int chunks = 2; chunks <= 32; chunks++) {
            int v = RenderLod.wholeBlockView(chunks);
            double corner = Math.sqrt(2) * (chunks + 1) * 16;
            assertTrue(v >= corner, chunks + " chunks: " + v + " reaches the far corner " + corner);
        }
        assertEquals(12 * 16 * 2 + 32, RenderLod.wholeBlockView(12));
        assertTrue(RenderLod.LANDMARK_VIEW > RenderLod.DEFAULT_VIEW);
    }
}
