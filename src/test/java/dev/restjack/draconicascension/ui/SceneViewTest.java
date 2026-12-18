package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #182: the 3D sides view's camera, face picking, turns and warnings. */
class SceneViewTest {
    private static final double SIZE = 150;

    @Test
    void startViewShowsFrontRightAndTop() {
        for (int front = SideFrame.NORTH; front <= SideFrame.EAST; front++) {
            SceneView v = new SceneView().front(front);
            int right = SideFrame.world(SideFrame.RIGHT, front);
            assertTrue(v.faces(front), "front in view, facing " + front);
            assertTrue(v.faces(right), "right in view, facing " + front);
            assertTrue(v.faces(SideFrame.UP), "top in view");
            assertFalse(v.faces(SideFrame.opposite(front)), "back hidden");
            assertFalse(v.faces(SideFrame.world(SideFrame.LEFT, front)), "left hidden");
            assertFalse(v.faces(SideFrame.DOWN), "bottom hidden");
            // the right side is on the right of the screen, the front on the left
            assertTrue(centre(v, right)[0] > 0, "right side drawn right of centre");
            assertTrue(centre(v, front)[0] < 0, "front drawn left of centre");
            assertTrue(centre(v, SideFrame.UP)[1] < 0, "top drawn above centre");
        }
    }

    @Test
    void notMirrored() {
        // from the south (yaw 0, level): east is on the right, up is up
        SceneView v = new SceneView();
        v.yaw = 0;
        v.pitch = 0;
        assertTrue(v.project(1, 0, 0, SIZE)[0] > 0);
        assertTrue(v.project(0, 1, 0, SIZE)[1] < 0);
        assertTrue(v.project(0, 0, 1, SIZE)[2] > 0, "south is toward the camera");
    }

    @Test
    void pickFindsTheFaceUnderTheMouse() {
        SceneView v = new SceneView().front(SideFrame.SOUTH);
        for (int side = 0; side < 6; side++) {
            double[] c = centre(v, side);
            if (v.faces(side)) assertEquals(side, v.pick(c[0], c[1], SIZE), "centre of face " + side);
        }
        assertEquals(-1, v.pick(SIZE, SIZE, SIZE), "far corner is empty");
        // a hidden face is never picked, even where it would project
        double[] back = centre(v, SideFrame.NORTH);
        assertNotEquals(SideFrame.NORTH, v.pick(back[0], back[1], SIZE));
    }

    @Test
    void lookAtTurnsAHiddenSideIntoView() {
        for (int side = 0; side < 6; side++) {
            SceneView v = new SceneView().front(SideFrame.SOUTH);
            v.lookAt(side, 0);
            v.tick(10_000);
            assertFalse(v.turning());
            assertTrue(v.faces(side), "side " + side + " in view after the turn");
        }
    }

    @Test
    void dragAndZoomStayInRange() {
        SceneView v = new SceneView();
        v.drag(0, 10_000);
        assertEquals(89, v.pitch, 1e-9);
        v.scroll(100);
        assertEquals(SceneView.MAX_ZOOM, v.zoom, 1e-9);
        v.scroll(-200);
        assertEquals(SceneView.MIN_ZOOM, v.zoom, 1e-9);
        v.reset();
        assertEquals(1, v.zoom, 1e-9);
    }

    @Test
    void aDragGlidesToAStop() {
        SceneView v = new SceneView();
        for (int k = 0; k < 5; k++) v.drag(10, 0, 1000 + k * 16L);
        double yaw = v.yaw;
        v.letGo(1064);
        v.tick(1080);
        assertTrue(v.yaw > yaw, "keeps turning after the release");
        for (long t = 1096; t < 4000; t += 16) v.tick(t);
        assertFalse(v.gliding(), "eases to a stop");
        double stopped = v.yaw;
        v.tick(5000);
        assertEquals(stopped, v.yaw, 1e-9);
        // a drag held still before the release does not glide
        v.drag(10, 0, 6000);
        v.letGo(6500);
        assertFalse(v.gliding());
    }

    @Test
    void fitShowsTheNeighbours() {
        SceneView v = new SceneView();
        double alone = v.fitZoom(0), all = v.fitZoom(0b111111);
        assertTrue(all < alone, "neighbours need a wider view");
        v.fit(0b111111);
        for (int side = 0; side < 6; side++) {
            int[] d = SceneView.dir(side);
            for (int k = 0; k < 8; k++) {
                double[] p = v.project(d[0] * SceneView.SPREAD + ((k & 1) == 0 ? -0.5 : 0.5), d[1] * SceneView.SPREAD + ((k & 2) == 0 ? -0.5 : 0.5),
                        d[2] * SceneView.SPREAD + ((k & 4) == 0 ? -0.5 : 0.5), 100);
                assertTrue(Math.abs(p[0]) <= 50 && Math.abs(p[1]) <= 50, "side " + side + " corner in the view");
            }
        }
        v.reset();
        assertEquals(all, v.zoom, 1e-9, "the start view keeps the fit zoom");
    }

    @Test
    void fitsAMultiblockAndItsStorage() {
        // #564: the Quarry's 3 x 3 casing, its crystal on top, and storage two blocks out: every corner in the view
        SceneView v = new SceneView().front(SideFrame.SOUTH);
        double[][] blocks = {{-1, 0, -1}, {0, 0, 0}, {1, 0, 1}, {0, 1, 0}, {2, 0, 0}, {0, 0, -2}, {-1, -1, 1}, {1, 1, -1}};
        v.fit(blocks);
        assertTrue(v.zoom >= SceneView.MIN_ZOOM && v.zoom <= SceneView.MAX_ZOOM);
        for (double[] b : blocks)
            for (int k = 0; k < 8; k++) {
                double[] p = v.project(b[0] + ((k & 1) == 0 ? -0.5 : 0.5), b[1] + ((k & 2) == 0 ? -0.5 : 0.5), b[2] + ((k & 4) == 0 ? -0.5 : 0.5), 100);
                assertTrue(Math.abs(p[0]) <= 50 && Math.abs(p[1]) <= 50, "corner of " + java.util.Arrays.toString(b) + " in the view");
            }
        assertTrue(v.fitZoom(new double[][]{{0, 0, 0}}) > v.zoom, "one block alone is zoomed closer");
        v.reset();
        assertEquals(v.startZoom, v.zoom, 1e-9, "the start view keeps the fit zoom");
    }

    @Test
    void warnings() {
        assertFalse(SceneView.warns(SideControl.Mode.OFF, false), "an Off side never warns");
        for (SideControl.Mode m : new SideControl.Mode[]{SideControl.Mode.IN, SideControl.Mode.OUT, SideControl.Mode.BOTH}) {
            assertTrue(SceneView.warns(m, false), m + " into nothing warns");
            assertFalse(SceneView.warns(m, true), m + " into a storage is fine");
        }
    }

    @Test
    void wrapTakesTheShortWay() {
        assertEquals(-10, SceneView.wrap(350), 1e-9);
        assertEquals(10, SceneView.wrap(-350), 1e-9);
    }

    private static double[] centre(SceneView v, int side) {
        int[] d = SceneView.dir(side);
        return v.project(d[0] * 0.5, d[1] * 0.5, d[2] * 0.5, SIZE);
    }
}
