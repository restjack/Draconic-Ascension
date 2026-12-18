package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #521: the Swarm look's maths ({@link QuarrySwarm}). */
class QuarrySwarmTest {
    @Test
    void curveRunsFromEndToEndOverTheTop() {
        double[] a = {0, 70, 0}, b = {16, 60, 0};
        assertArrayEquals(a, QuarrySwarm.curve(a, b, 0), 1e-9);
        assertArrayEquals(b, QuarrySwarm.curve(a, b, 1), 1e-9);
        double[] mid = QuarrySwarm.curve(a, b, 0.5);
        assertEquals(8, mid[0], 1e-9);
        assertTrue(mid[1] > 70, "it arcs over both ends: " + mid[1]);
        assertArrayEquals(b, QuarrySwarm.curve(a, b, 3), 1e-9, "clamped");
    }

    @Test
    void flightTakesFlyTicksAndStops() {
        float out = 0;
        for (int i = 0; i < QuarrySwarm.FLY_TICKS; i++) out = QuarrySwarm.fly(out, true);
        assertEquals(1F, out, 1e-4);
        assertEquals(1F, QuarrySwarm.fly(out, true));
        for (int i = 0; i < QuarrySwarm.FLY_TICKS; i++) out = QuarrySwarm.fly(out, false);
        assertEquals(0F, out, 1e-4);
        assertEquals(0F, QuarrySwarm.fly(0, false));
    }

    @Test
    void crystalShrinksWithShardsOutAndPulses() {
        double home = QuarrySwarm.crystalSize(0, true, 0), two = QuarrySwarm.crystalSize(0, true, 2);
        assertEquals(QuarrySwarm.CRYSTAL_SIZE, home, 1e-9);
        assertTrue(two < home && two > home * 0.7, "a little smaller with two clusters out");
        double lo = Double.MAX_VALUE, hi = 0;
        for (int t = 0; t < 100; t++) {
            lo = Math.min(lo, QuarrySwarm.crystalSize(t, true, 0));
            hi = Math.max(hi, QuarrySwarm.crystalSize(t, true, 0));
        }
        assertTrue(hi - lo > QuarrySwarm.CRYSTAL_SIZE * QuarrySwarm.PULSE, "it pulses");
    }

    @Test
    void ratesAndColoursFollowTheState() {
        assertTrue(QuarrySwarm.spinRate(true, false) > QuarrySwarm.spinRate(false, false), "faster while mining");
        assertTrue(QuarrySwarm.spinRate(true, true) < QuarrySwarm.spinRate(true, false), "slower on low power");
        assertTrue(QuarrySwarm.orbitRate(true) < QuarrySwarm.orbitRate(false), "shards slow on low power");
        assertEquals(QuarryFrame.PURPLE, QuarrySwarm.rgb(false, false));
        assertEquals(QuarryFrame.ORANGE, QuarrySwarm.rgb(false, true));
        assertEquals(QuarryFrame.GREEN, QuarrySwarm.rgb(true, true));
        assertEquals(2 * Math.PI / 3, QuarrySwarm.shardAngle(0, 1) - QuarrySwarm.shardAngle(0, 0), 1e-9);
        int shown = 0;
        for (long t = 0; t < 100; t++) {
            assertTrue(QuarrySwarm.sparkShows(t, false));
            if (QuarrySwarm.sparkShows(t, true)) shown++;
        }
        assertTrue(shown > 20 && shown < 80, "low power: the sparks flicker (" + shown + " of 100)");
    }

    @Test
    void crystalSitsLowAndClearsTheBlockUnderIt() {
        // #558: smaller and lower than #521's first picks, still over the Quarry Crystal block (top 2 blocks up)
        assertTrue(QuarrySwarm.CRYSTAL_SIZE < 0.9 && QuarrySwarm.CRYSTAL_HIGH < 3.5);
        assertTrue(QuarrySwarm.crystalBottom() >= 2 + QuarrySwarm.CLEAR, "bottom at " + QuarrySwarm.crystalBottom());
        for (int t = 0; t < 200; t++) {
            double bottom = QuarrySwarm.CRYSTAL_HIGH - QuarrySwarm.crystalSize(t, true, 0);
            assertTrue(bottom >= QuarrySwarm.crystalBottom() - 1e-9, "the biggest pulse is the lowest point");
        }
        // the core's ends and their glow (a beam's end glow is twice its width) stay inside the crystal's tips
        double s = QuarrySwarm.CRYSTAL_SIZE;
        assertTrue(QuarrySwarm.CORE_SPAN * s + 2 * QuarrySwarm.CORE_WIDTH * s <= s + 1e-9);
    }

    @Test
    void linkArcRunsFromTheCrystalToTheHeadOverTheTop() {
        double[] home = {0.5, 67, 0.5}, head = {20.5, 63, 9.5};
        double[][] p = QuarrySwarm.arc(home, head, QuarrySwarm.ARC_FULL);
        assertEquals(QuarrySwarm.ARC_FULL + 1, p.length);
        assertArrayEquals(home, p[0], 1e-9);
        assertArrayEquals(head, p[p.length - 1], 1e-9);
        double top = Double.NEGATIVE_INFINITY;
        for (double[] q : p) top = Math.max(top, q[1]);
        assertTrue(top > 67, "it bows over both ends: " + top);
        for (int i = 1; i < p.length; i++) {
            double d = Math.sqrt(Math.pow(p[i][0] - p[i - 1][0], 2) + Math.pow(p[i][1] - p[i - 1][1], 2) + Math.pow(p[i][2] - p[i - 1][2], 2));
            assertTrue(d > 0.5 && d < 6, "no beam too short to draw or too long to look curved: " + d);
        }
        // the same curve the sparks drift home along (the curve is the same both ways)
        double[] mid = QuarrySwarm.curve(head, home, 0.5), back = QuarrySwarm.curve(home, head, 0.5);
        assertArrayEquals(back, mid, 1e-9);
    }

    @Test
    void linkArcShowsAtFullAndLightOnly() {
        assertEquals(QuarrySwarm.ARC_FULL, QuarrySwarm.arcSegments(QuarryFrame.Look.FULL));
        assertEquals(QuarrySwarm.ARC_LIGHT, QuarrySwarm.arcSegments(QuarryFrame.Look.LIGHT));
        assertEquals(0, QuarrySwarm.arcSegments(QuarryFrame.Look.OFF));
        assertEquals(0, QuarrySwarm.arc(new double[]{0, 0, 0}, new double[]{1, 1, 1}, 0).length);
        assertEquals(0F, QuarrySwarm.arcPower(QuarryFrame.Look.OFF, 5, 0, 8, false));
        assertTrue(QuarrySwarm.ARC_FULL <= 8 && QuarrySwarm.ARC_LIGHT < QuarrySwarm.ARC_FULL, "beams per head stay few (FPS with many quarries)");
    }

    @Test
    void linkArcPulseRunsOutToTheHead() {
        int n = QuarrySwarm.ARC_FULL;
        // Light: steady; Full: always at least Light's glow, and the brightest beam moves from the crystal toward the head
        for (int seg = 0; seg < n; seg++) assertEquals(0.6F, QuarrySwarm.arcPower(QuarryFrame.Look.LIGHT, seg * 3, seg, n, false));
        int last = -1;
        for (int step = 0; step < n; step++) {
            double t = (step + 0.5) / n * QuarrySwarm.ARC_PULSE_TICKS;
            int best = 0;
            for (int seg = 0; seg < n; seg++) {
                float pw = QuarrySwarm.arcPower(QuarryFrame.Look.FULL, t, seg, n, false);
                assertTrue(pw >= 0.6F - 1e-6 && pw <= 1F);
                if (pw > QuarrySwarm.arcPower(QuarryFrame.Look.FULL, t, best, n, false)) best = seg;
            }
            assertTrue(best > last, "the pulse moves out: " + best + " after " + last);
            last = best;
        }
        // low power: dimmer
        for (int t = 0; t < 60; t++)
            for (int seg = 0; seg < n; seg++)
                assertTrue(QuarrySwarm.arcPower(QuarryFrame.Look.FULL, t, seg, n, true) <= QuarrySwarm.arcPower(QuarryFrame.Look.FULL, t, seg, n, false) + 1e-6);
    }

    @Test
    void crystalBodyIsTheCrystalsShapeFacingOut() {
        // #555: 8 triangles, the crystal's own shape a little bigger, each front face looking away from the middle
        double x = 10.5, y = 70, z = -3.5, size = 0.6, spin = 0.7;
        double[][][] tri = QuarrySwarm.crystalBody(x, y, z, size, spin);
        assertEquals(8, tri.length);
        double s = size * QuarrySwarm.BODY_GROW, top = Double.NEGATIVE_INFINITY, bottom = Double.POSITIVE_INFINITY;
        for (double[][] t : tri) {
            assertEquals(3, t.length);
            double[] u = sub(t[1], t[0]), v = sub(t[2], t[0]);
            double[] n = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
            double[] c = {(t[0][0] + t[1][0] + t[2][0]) / 3 - x, (t[0][1] + t[1][1] + t[2][1]) / 3 - y, (t[0][2] + t[1][2] + t[2][2]) / 3 - z};
            assertTrue(n[0] * c[0] + n[1] * c[1] + n[2] * c[2] > 0, "front face out (culling keeps the outside)");
            for (double[] p : t) {
                top = Math.max(top, p[1]);
                bottom = Math.min(bottom, p[1]);
            }
        }
        assertEquals(y + s, top, 1e-9);
        assertEquals(y - s, bottom, 1e-9);
        // it is bigger than the edges it covers: each middle corner sits on the edges' corner direction, further out
        double ang = spin, r = size * QuarrySwarm.WAIST;
        double[] corner = tri[0][2];
        assertEquals(Math.atan2(Math.sin(ang), Math.cos(ang)), Math.atan2(corner[2] - z, corner[0] - x), 1e-9);
        assertTrue(Math.hypot(corner[0] - x, corner[2] - z) > r);
        // and it holds the core with its end glow
        assertTrue(QuarrySwarm.CORE_SPAN * size + 2 * QuarrySwarm.CORE_WIDTH * size < s);
        assertTrue(QuarrySwarm.BODY_ALPHA > 0 && QuarrySwarm.BODY_ALPHA < 0.3F, "a faint glow, not a solid block");
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    /** #592: the reused-array forms give the same points as the plain ones. */
    @Test
    void intoFormsMatch() {
        double[] home = {0.5, 67, 0.5}, head = {20.5, 70, -8.5};
        double[] out = new double[3];
        for (double f : new double[]{0, 0.3, 1}) assertArrayEquals(QuarrySwarm.curve(home, head, f), QuarrySwarm.curveInto(home, head, f, out), 1e-12);
        double[][] pts = new double[QuarrySwarm.ARC_FULL + 1][3];
        for (int n : new int[]{QuarrySwarm.ARC_LIGHT, QuarrySwarm.ARC_FULL}) {
            assertEquals(n + 1, QuarrySwarm.arcInto(home, head, n, pts));
            double[][] p = QuarrySwarm.arc(home, head, n);
            for (int i = 0; i <= n; i++) assertArrayEquals(p[i], pts[i], 1e-12);
        }
        assertEquals(0, QuarrySwarm.arcInto(home, head, 0, pts));
    }
}
