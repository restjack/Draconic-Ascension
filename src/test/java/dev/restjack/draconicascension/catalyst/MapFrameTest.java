package dev.restjack.draconicascension.catalyst;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #10 slice 3: the Network Map's top-down view maths. */
class MapFrameTest {
    private static final double E = 1e-9;

    @Test
    void fitShowsEveryPointInsideThePadding() {
        MapFrame f = new MapFrame().size(180, 110).fit(new int[][]{{-40, 10}, {120, 60}, {30, -25}});
        for (int[] p : new int[][]{{-40, 10}, {120, 60}, {30, -25}}) {
            for (double dx : new double[]{0, 1}) {
                double x = f.screenX(p[0] + dx), y = f.screenY(p[1] + dx);
                assertTrue(x >= MapFrame.PAD - E && x <= 180 - MapFrame.PAD + E, "x inside: " + x);
                assertTrue(y >= MapFrame.PAD - E && y <= 110 - MapFrame.PAD + E, "y inside: " + y);
            }
        }
        assertEquals(40.5, f.centreX(), E);
        assertEquals(18, f.centreZ(), E);
    }

    @Test
    void fitOnOnePointShowsAChunk() {
        MapFrame f = new MapFrame().size(180, 110).fit(new int[][]{{5, 5}});
        assertEquals((110 - 2 * MapFrame.PAD) / MapFrame.MIN_SPAN, f.scale(), E, "a lone Monitor: one chunk across");
        assertEquals(90, f.screenX(5.5), E, "in the middle");
        assertEquals(55, f.screenY(5.5), E);
        assertEquals(new MapFrame().size(180, 110).fit(0, 0, 0, 0).scale(), new MapFrame().size(180, 110).fit(new int[0][]).scale(), E);
    }

    @Test
    void scaleStaysInItsLimits() {
        assertEquals(MapFrame.MIN_SCALE, new MapFrame().size(100, 100).fit(-1_000_000, 0, 1_000_000, 0).scale(), E);
        MapFrame f = new MapFrame().size(100, 100).fit(0, 0, 0, 0);
        for (int i = 0; i < 50; i++) f.zoomAt(50, 50, 1.25);
        assertEquals(MapFrame.MAX_SCALE, f.scale(), E);
        for (int i = 0; i < 100; i++) f.zoomAt(50, 50, 0.8);
        assertEquals(MapFrame.MIN_SCALE, f.scale(), E);
    }

    @Test
    void zoomKeepsThePointUnderTheMouse() {
        MapFrame f = new MapFrame().size(180, 110).fit(0, 0, 100, 60);
        double wx = f.worldX(37), wz = f.worldZ(81);
        f.zoomAt(37, 81, 1.25).zoomAt(37, 81, 1.25);
        assertEquals(wx, f.worldX(37), 1e-6);
        assertEquals(wz, f.worldZ(81), 1e-6);
        assertEquals(37, f.screenX(wx), 1e-6);
    }

    @Test
    void panFollowsTheMouse() {
        MapFrame f = new MapFrame().size(180, 110).fit(0, 0, 100, 60);
        double before = f.screenX(50);
        f.pan(12, -7);
        assertEquals(before + 12, f.screenX(50), E);
        assertEquals(f.screenY(30), new MapFrame().size(180, 110).fit(0, 0, 100, 60).screenY(30) - 7, E);
    }

    @Test
    void screenAndWorldRoundTrip() {
        MapFrame f = new MapFrame().size(180, 110).fit(-300, 200, -100, 260).zoomAt(10, 10, 1.6).pan(3, 4);
        for (double x : new double[]{-250, -100.5, 0}) assertEquals(x, f.worldX(f.screenX(x)), 1e-9);
        for (double z : new double[]{210, 255.25}) assertEquals(z, f.worldZ(f.screenY(z)), 1e-9);
    }

    @Test
    void chunksInViewAndGrid() {
        MapFrame f = new MapFrame().size(160, 160).fit(0, 0, 31, 31); // chunks 0..1 both ways, with some padding
        int[] v = f.chunksInView();
        assertTrue(v[0] <= 0 && v[1] <= 0 && v[2] >= 1 && v[3] >= 1);
        assertTrue(v[0] >= -1 && v[2] <= 2, "only a padding's worth past the points");
        assertTrue(f.gridShown());
        assertFalse(new MapFrame().size(100, 100).fit(-5000, -5000, 5000, 5000).gridShown(), "cells under 4 px: no grid");
        int[] neg = new MapFrame().size(200, 200).fit(-16, -16, -1, -1).chunksInView();
        assertEquals(-2, neg[0], "the padding reaches into chunk -2");
        assertEquals(0, neg[2], "and just past 0 on the east");
    }

    @Test
    void nearestPointWithinRadius() {
        MapFrame f = new MapFrame().size(180, 110).fit(0, 0, 100, 60);
        int[][] pts = {{0, 0}, {50, 30}, null, {100, 60}};
        assertEquals(1, f.nearest(pts, f.screenX(50.5) + 2, f.screenY(30.5) - 1, 6));
        assertEquals(3, f.nearest(pts, f.screenX(100.5), f.screenY(60.5), 6));
        assertEquals(-1, f.nearest(pts, f.screenX(25), f.screenY(15), 6), "nothing near: none");
    }
}
