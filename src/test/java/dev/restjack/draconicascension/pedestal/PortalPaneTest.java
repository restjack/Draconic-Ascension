package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.tablet.TabletLogic;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortalPaneTest {
    private static final double HALF = 0.3; // a player's half width

    /** The point {@code n} out from the pane and {@code t} along it (to the right as seen from the pedestal). */
    private static double[] at(PortalPane p, double n, double t) {
        return new double[]{p.cx() + n * p.outX() + t * p.tanX(), p.cz() + n * p.outZ() + t * p.tanZ()};
    }

    private static boolean standing(PortalPane p, double n, double t) {
        double[] a = at(p, n, t);
        return p.gate(a[0], a[1], a[0], a[1], HALF);
    }

    private static boolean moving(PortalPane p, double n0, double t0, double n1, double t1) {
        double[] a = at(p, n0, t0), b = at(p, n1, t1);
        return p.gate(b[0], b[1], a[0], a[1], HALF);
    }

    @Test
    void gatePassesOnThePaneAndRejectsBesideIt() {
        for (double yaw : new double[]{0, 36, 45, 72, 135, 216, 324}) {
            PortalPane p = new PortalPane(10.5, -4.5, yaw, 28, 3);
            String at = "yaw " + yaw;
            assertTrue(standing(p, 0, 0), at);
            assertTrue(standing(p, 0.29, 0), at);
            assertTrue(standing(p, -0.29, 0), "both faces: " + at);
            assertFalse(standing(p, 0.31, 0), "in the cell but off the pane: " + at);
            // corners and past the ends (half width 14 px)
            assertTrue(standing(p, 0.29, 0.87), at);
            assertTrue(standing(p, -0.29, -0.87), at);
            assertFalse(standing(p, 0, 0.88), "past the end: " + at);
            assertFalse(standing(p, 0.2, -0.95), "past the other end: " + at);
        }
    }

    @Test
    void sweptCrossingCounts() {
        for (double yaw : new double[]{0, 36, 45, 72}) {
            PortalPane p = new PortalPane(-3.5, 7.5, yaw, 14, 3);
            String at = "yaw " + yaw;
            assertTrue(moving(p, -1.2, 0.1, 1.2, 0.2), "an elytra jump right over the slab: " + at);
            assertTrue(moving(p, 1.2, -0.3, -0.9, -0.2), "the other way: " + at);
            assertFalse(moving(p, -1, 0.5, 1, 0.6), "crossing the plane past the end: " + at);
            assertFalse(moving(p, 0.5, 0, 1.5, 0), "moving away without crossing: " + at);
        }
    }

    @Test
    void theCellCornerOfATurnedPaneIsInert() {
        // Draconic spot 1 at 45 degrees, pedestal facing south (yaw 0): cell (3, 2) is a trigger cell, but its far corner
        // is half a block off the pane
        PedestalLogic.Spot s = PedestalLogic.spots(PedestalLogic.Tuning.DEFAULT, PedestalLogic.DRACONIC, false).get(1);
        double[] c = PedestalLogic.toWorld(s.centreR(), s.centreF(), 0, 1);
        PortalPane p = new PortalPane(0.5 + c[0], 0.5 + c[1], s.yaw(), s.paneWidthPx(), 3);
        int[] cell = PedestalLogic.toWorld(3, 2, 0, 1);
        double x = 0.5 + cell[0] + 0.45, z = 0.5 + cell[1] + 0.45;
        double[] corner = {x, z};
        // pick the corner of that cell farthest from the pane's plane
        double best = 0;
        for (double dx : new double[]{-0.45, 0.45})
            for (double dz : new double[]{-0.45, 0.45}) {
                double px = 0.5 + cell[0] + dx, pz = 0.5 + cell[1] + dz;
                double n = Math.abs((px - p.cx()) * p.outX() + (pz - p.cz()) * p.outZ());
                if (n > best) {
                    best = n;
                    corner = new double[]{px, pz};
                }
            }
        assertTrue(best > HALF);
        assertFalse(p.gate(corner[0], corner[1], corner[0], corner[1], HALF));
        assertTrue(p.gate(p.cx(), p.cz(), p.cx(), p.cz(), HALF));
    }

    @Test
    void yawAndFrame() {
        assertEquals(0, PortalPane.yawOf(0, 1), 1e-9);    // south
        assertEquals(90, PortalPane.yawOf(-1, 0), 1e-9);  // west
        assertEquals(180, PortalPane.yawOf(0, -1), 1e-9); // north
        assertEquals(270, PortalPane.yawOf(1, 0), 1e-9);  // east
        for (double yaw = 0; yaw < 360; yaw += 15) {
            PortalPane p = new PortalPane(0, 0, yaw, 16, 3);
            // the tangent is the outward direction turned clockwise seen from above (to the viewer's right)
            assertEquals(-p.outZ(), p.tanX(), 1e-9);
            assertEquals(p.outX(), p.tanZ(), 1e-9);
            // the renderer's turn puts local +z on the inward normal and local +x on the tangent
            double th = Math.toRadians(PortalPane.renderTurn(yaw));
            assertEquals(-p.outX(), Math.sin(th), 1e-6, "yaw " + yaw);
            assertEquals(-p.outZ(), Math.cos(th), 1e-6, "yaw " + yaw);
            assertEquals(p.tanX(), Math.cos(th), 1e-6, "yaw " + yaw);
            assertEquals(p.tanZ(), -Math.sin(th), 1e-6, "yaw " + yaw);
        }
    }

    @Test
    void pedestalPaneFacesThePedestal() {
        // pedestal facing north (yaw 180): spot 2 of the Wyvern (90 degrees) stands to the east and looks back west
        PedestalLogic.Spot s = PedestalLogic.spots(PedestalLogic.Tuning.DEFAULT, PedestalLogic.WYVERN, false).get(1);
        double yaw = (180 + s.yaw()) % 360;
        double[] c = PedestalLogic.toWorld(s.centreR(), s.centreF(), 0, -1);
        PortalPane p = new PortalPane(c[0], c[1], yaw, s.paneWidthPx(), 3);
        assertEquals(3, p.cx(), 1e-9);
        assertEquals(0, p.cz(), 1e-9);
        assertEquals(1, p.outX(), 1e-9, "out of the pedestal, to the east");
        assertEquals(0, p.outZ(), 1e-9);
    }

    @Test
    void renderBoxHoldsTheWholeTurnedPane() {
        for (double yaw = 0; yaw < 360; yaw += 9) {
            PortalPane p = new PortalPane(5.5, 2.5, yaw, 46, 3);
            double[] b = p.box(PortalPane.RIM_DEPTH);
            for (double[] c : p.corners(PortalPane.RIM_DEPTH)) {
                assertTrue(c[0] >= b[0] - 1e-9 && c[0] <= b[2] + 1e-9, "x at yaw " + yaw);
                assertTrue(c[1] >= b[1] - 1e-9 && c[1] <= b[3] + 1e-9, "z at yaw " + yaw);
            }
            // both pane ends are inside too
            for (double t : new double[]{-p.halfWidth(), p.halfWidth()}) {
                double[] e = at(p, 0, t);
                assertTrue(e[0] >= b[0] && e[0] <= b[2] && e[1] >= b[1] && e[1] <= b[3], "end at yaw " + yaw);
            }
            assertTrue(b[2] - b[0] <= 2 * p.halfWidth() + 2 * PortalPane.RIM_DEPTH + 1e-9);
        }
    }

    @Test
    void leadIsInTheBottomRowUnderTheCentre() {
        assertEquals(0, PortalPane.leadIndex(1));
        assertEquals(1, PortalPane.leadIndex(2));
        assertEquals(1, PortalPane.leadIndex(3));
        for (PedestalLogic.Spot s : PedestalLogic.spots(PedestalLogic.Tuning.DEFAULT, PedestalLogic.CHAOTIC, false)) {
            assertEquals(PedestalLogic.cellOf(s.centreR()), s.lead()[0]);
            assertEquals(PedestalLogic.cellOf(s.centreF()), s.lead()[1]);
        }
    }

    @Test
    void tabletPanesFaceTheOpener() {
        int[][] faces = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int[] f : faces)
            for (int w = 1; w <= 3; w++) {
                List<TabletLogic.Placement> places = TabletLogic.placements(f[0], f[1], 2, w, 2);
                TabletLogic.Placement at = places.getFirst();
                int[][] bottom = new int[w][];
                for (int i = 0; i < w; i++) bottom[i] = new int[]{at.cells()[i][0], at.cells()[i][2]};
                PortalPane p = PortalPane.tablet(f[0], f[1], bottom, 2);
                String msg = "facing " + f[0] + "," + f[1] + " width " + w;
                assertEquals(new int[]{14, 30, 46}[w - 1], p.widthPx(), msg);
                assertEquals(2, p.rows());
                assertEquals(f[0], p.outX(), 1e-9, "the pane looks away from the opener: " + msg);
                assertEquals(f[1], p.outZ(), 1e-9, msg);
                // centred on the placement's bottom row, 2 blocks out
                assertEquals(2, (p.cx() - 0.5) * f[0] + (p.cz() - 0.5) * f[1], 1e-9, msg);
                // the lead cell holds the centre, or touches it for even widths
                int[] lead = bottom[PortalPane.leadIndex(w)];
                double off = Math.abs(p.cx() - (lead[0] + 0.5)) + Math.abs(p.cz() - (lead[1] + 0.5));
                assertEquals(w % 2 == 1 ? 0 : 0.5, off, 1e-9, msg);
                // the opener (at the feet block's centre) walks straight through it
                assertTrue(p.gate(p.cx(), p.cz(), 0.5, 0.5, HALF), msg);
            }
    }
}
