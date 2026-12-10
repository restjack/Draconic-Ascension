package dev.restjack.draconicascension.pedestal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WheelGeoTest {
    private static final double R = (WheelGeo.INNER + WheelGeo.OUTER) / 2; // middle of the outer ring

    /** The outer segment at angle a (degrees clockwise from up), mid-ring. */
    private static int at(double a, int n) {
        WheelGeo.Hit h = WheelGeo.hit(WheelGeo.x(a, R), WheelGeo.y(a, R), n, 3, false);
        return h.ring() == WheelGeo.OUTER_RING ? h.index() : -1;
    }

    @Test
    void anglesGoClockwiseFromUp() {
        assertEquals(0, WheelGeo.angle(0, -10), 1e-9);
        assertEquals(90, WheelGeo.angle(10, 0), 1e-9);
        assertEquals(180, WheelGeo.angle(0, 10), 1e-9);
        assertEquals(270, WheelGeo.angle(-10, 0), 1e-9);
    }

    @Test
    void oneSpotIsTheWholeRing() {
        for (int a = 0; a < 360; a += 15) assertEquals(0, at(a, 1));
    }

    @Test
    void fourSpots() {
        assertEquals(0, at(0, 4));
        assertEquals(1, at(90, 4));
        assertEquals(2, at(180, 4));
        assertEquals(3, at(270, 4));
        assertEquals(0, at(359, 4));
        assertEquals(0, at(40, 4));
        assertEquals(1, at(50, 4));
    }

    @Test
    void eightTenAndTwentySpots() {
        for (int n : new int[]{8, 10, 20}) {
            for (int i = 0; i < n; i++) assertEquals(i, at(WheelGeo.mid(i, n), n), n + " spots, segment " + i);
        }
        assertEquals(7, at(-45, 8));
        assertEquals(19, at(342, 20));
    }

    @Test
    void gapsBetweenSegmentsHitNothing() {
        assertEquals(-1, at(45, 4)); // the border between 0 and 1
        assertEquals(-1, at(18, 10));
        assertEquals(-1, at(9, 20));
        assertEquals(0, at(9 - WheelGeo.GAP, 20));
        assertTrue(WheelGeo.end(0, 4) < WheelGeo.start(1, 4));
        assertEquals(WheelGeo.GAP, WheelGeo.start(1, 4) - WheelGeo.end(0, 4), 1e-9);
    }

    @Test
    void innerRingAndCentre() {
        double r = (WheelGeo.HUB + WheelGeo.INNER) / 2;
        WheelGeo.Hit h = WheelGeo.hit(0, -r, 8, 3, false);
        assertEquals(WheelGeo.INNER_RING, h.ring());
        assertEquals(0, h.index());
        h = WheelGeo.hit(WheelGeo.x(120, r), WheelGeo.y(120, r), 8, 3, false);
        assertEquals(1, h.index());
        h = WheelGeo.hit(WheelGeo.x(240, r), WheelGeo.y(240, r), 8, 3, false);
        assertEquals(2, h.index());
        assertEquals(WheelGeo.CENTRE, WheelGeo.hit(3, 4, 8, 3, false).ring());
        assertEquals(WheelGeo.NONE, WheelGeo.hit(0, -r, 8, 0, false).ring()); // no inner ring
    }

    @Test
    void outsideTheWheel() {
        assertEquals(WheelGeo.NONE, WheelGeo.hit(0, -(WheelGeo.OUTER + 5), 8, 3, false).ring());
        WheelGeo.Hit far = WheelGeo.hit(0, -(WheelGeo.OUTER + 50), 8, 3, true); // the tablet's hold-and-release wheel
        assertEquals(WheelGeo.OUTER_RING, far.ring());
        assertEquals(0, far.index());
    }

    @Test
    void labels() {
        assertEquals(2, WheelGeo.labelMode(1));
        assertEquals(2, WheelGeo.labelMode(4));
        assertEquals(1, WheelGeo.labelMode(8));
        assertEquals(1, WheelGeo.labelMode(10));
        assertEquals(0, WheelGeo.labelMode(20));
    }

    /** The inner segment at angle a, mid inner ring, with the inner ring turned by {@code rot}. */
    private static int innerAt(double a, int n, double rot) {
        double r = (WheelGeo.HUB + WheelGeo.INNER) / 2;
        WheelGeo.Hit h = WheelGeo.hit(WheelGeo.x(a, r), WheelGeo.y(a, r), 8, n, true, rot);
        return h.ring() == WheelGeo.INNER_RING ? h.index() : -1;
    }

    @Test
    void innerRotationPutsBackLeftAndHomeRight() {
        // job 07's tablet wheel: 2 inner segments turned 270 degrees, segment 0 (Back) on the left, 1 (Home) on the right
        assertEquals(0, innerAt(270, 2, 270));
        assertEquals(1, innerAt(90, 2, 270));
        assertEquals(0, innerAt(200, 2, 270));
        assertEquals(1, innerAt(20, 2, 270));
        assertEquals(270, WheelGeo.mid(0, 2, 270), 1e-9);
        assertEquals(450, WheelGeo.mid(1, 2, 270), 1e-9);
        assertEquals(WheelGeo.start(0, 2) + 270, WheelGeo.start(0, 2, 270), 1e-9);
    }

    @Test
    void noRotationIsUnchanged() {
        assertEquals(0, innerAt(0, 2, 0));
        assertEquals(1, innerAt(180, 2, 0));
        for (int a = 0; a < 360; a += 7) {
            double r = (WheelGeo.HUB + WheelGeo.INNER) / 2;
            assertEquals(WheelGeo.hit(WheelGeo.x(a, r), WheelGeo.y(a, r), 8, 3, false),
                    WheelGeo.hit(WheelGeo.x(a, r), WheelGeo.y(a, r), 8, 3, false, 0), "angle " + a);
        }
    }

    // ---- #247: where a spot's number sits

    /** The middle of the outer ring, where a label is centred; the number's radius. */
    private static final double LABEL_R = (WheelGeo.INNER + WheelGeo.OUTER) / 2, NUM_R = WheelGeo.OUTER - 7;

    /** The turn for a label centred in segment i of n: the icon over {@code lines} lines of text {@code tw} px wide (pixel font). */
    private static double turn(int i, int n, int lines, double tw) {
        double a = WheelGeo.mid(i, n), lx = WheelGeo.x(a, LABEL_R), ly = WheelGeo.y(a, LABEL_R), w = Math.max(16, tw);
        double top = ly - (lines == 2 ? 17 : 13), bottom = ly + (lines == 2 ? 17 : 12);
        return WheelGeo.numberTurn(a, n, NUM_R, 6, lx - w / 2, top, lx + w / 2, bottom);
    }

    private static boolean clear(int i, int n, int lines, double tw, double t) {
        double a = WheelGeo.mid(i, n), lx = WheelGeo.x(a, LABEL_R), ly = WheelGeo.y(a, LABEL_R), w = Math.max(16, tw);
        double top = ly - (lines == 2 ? 17 : 13), bottom = ly + (lines == 2 ? 17 : 12);
        return WheelGeo.numberClear(a + t, NUM_R, 6, lx - w / 2, top, lx + w / 2, bottom);
    }

    @Test
    void oneSpotsNumberStaysNextToItsLabel() {
        // was 0.32 of the whole ring: 115 degrees, at the right edge
        double t = turn(0, 1, 2, 47);
        assertTrue(t <= WheelGeo.NUMBER_MAX_TURN, "turned " + t);
        assertTrue(t <= 20, "the 1 sits near its label, turned " + t);
        assertTrue(clear(0, 1, 2, 47, t));
        assertEquals(0, turn(0, 1, 1, 23), 1e-9, "above a one-line label the number needs no turn");
    }

    @Test
    void eightSpotsNumberClearsATwoLineName() {
        // "Team" / "pedestal" in the pixel font, 47 px; the old 14.4 degree turn put the 5 on "pedestal"
        assertFalse(clear(4, 8, 2, 47, 0.32 * 360 / 8), "the old place overlapped");
        for (int i = 0; i < 8; i++) {
            double t = turn(i, 8, 2, 47);
            assertTrue(clear(i, 8, 2, 47, t), "spot " + (i + 1) + " number on its label, turned " + t);
            assertTrue(WheelGeo.mid(i, 8) + t < WheelGeo.end(i, 8), "spot " + (i + 1) + " number left its segment");
        }
    }

    @Test
    void theTurnNeverLeavesTheSegmentOrPassesTheCap() {
        for (int n = 1; n <= 10; n++)
            for (int i = 0; i < n; i++) {
                double t = turn(i, n, 2, 90);
                assertTrue(t >= 0 && t <= WheelGeo.NUMBER_MAX_TURN, n + " spots: turned " + t);
                assertTrue(n == 1 || WheelGeo.mid(i, n) + t + Math.toDegrees(4.0 / NUM_R) <= WheelGeo.end(i, n) + 1e-9,
                        n + " spots, spot " + i + ": the number runs past the segment");
            }
    }
}
