package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Run 2f: the isometric drawing on the settings page: arrows outside the box, inside the drawing, and the click picks. */
class VaultIsoTest {
    @Test
    void arrowsPointOutAndStayInTheDrawing() {
        for (int r = 0; r < VaultSides.COUNT; r++) {
            double[] a = VaultIso.arrow(r), c = VaultIso.centre(r), l = VaultIso.label(r);
            assertTrue(Math.hypot(a[2] - c[0], a[3] - c[1]) > Math.hypot(a[0] - c[0], a[1] - c[1]), VaultSides.NAMES[r] + " points away from the box");
            for (double v : new double[]{a[0], a[1], a[2], a[3], l[0], l[1]})
                assertTrue(v >= 0 && v <= VaultIso.SIZE, VaultSides.NAMES[r] + " inside the drawing: " + v);
        }
        // opposite sides point opposite ways
        double[] f = VaultIso.normal(VaultSides.FRONT), b = VaultIso.normal(VaultSides.BACK);
        assertEquals(-f[0], b[0], 1e-9);
        assertEquals(-f[1], b[1], 1e-9);
        assertTrue(VaultIso.normal(VaultSides.TOP)[1] < 0, "top points up the screen");
    }

    @Test
    void clicksPickTheirSide() {
        for (int r = 0; r < VaultSides.COUNT; r++) {
            double[] a = VaultIso.arrow(r), l = VaultIso.label(r);
            assertEquals(r, VaultIso.pick((a[0] + a[2]) / 2, (a[1] + a[3]) / 2), "arrow of " + VaultSides.NAMES[r]);
            assertEquals(r, VaultIso.pick(l[0], l[1]), "label of " + VaultSides.NAMES[r]);
        }
        double[] front = VaultIso.point(0, -0.2, 0.5), right = VaultIso.point(0.5, -0.2, 0);
        assertEquals(VaultSides.FRONT, VaultIso.pick(front[0], front[1]), "a click on the front face");
        assertEquals(VaultSides.RIGHT, VaultIso.pick(right[0], right[1]), "a click on the right face");
        assertEquals(-1, VaultIso.pick(1, 1), "a corner of the drawing picks nothing");
    }

    @Test
    void theBoxTextureSharesTheScale() {
        // iso_single.png is drawn with scale 22 and its centre at (32, 34) inside its 64x64 (tools/make_vault_gui.py)
        assertEquals(VaultIso.BOX_X + 32, VaultIso.CX, 1e-9);
        assertEquals(VaultIso.BOX_Y + 34, VaultIso.CY, 1e-9);
        assertEquals(22, VaultIso.SCALE, 1e-9);
    }

    /** Run 2g: the double vault is one long box; its Left and Right arrows sit further out, the rest as on a single. */
    @Test
    void doubleBoxIsWider() {
        double[] r1 = VaultIso.arrow(VaultSides.RIGHT, VaultIso.SINGLE), r2 = VaultIso.arrow(VaultSides.RIGHT, VaultIso.DOUBLE);
        assertTrue(r2[0] > r1[0], "the Right arrow moves right");
        double[] l2 = VaultIso.arrow(VaultSides.LEFT, VaultIso.DOUBLE);
        assertTrue(l2[0] < VaultIso.arrow(VaultSides.LEFT)[0]);
        assertArrayEquals(VaultIso.arrow(VaultSides.TOP), VaultIso.arrow(VaultSides.TOP, VaultIso.DOUBLE), 1e-9);
        for (int rel = 0; rel < VaultSides.COUNT; rel++) {
            double[] a = VaultIso.arrow(rel, VaultIso.DOUBLE), l = VaultIso.label(rel, VaultIso.DOUBLE);
            assertTrue(a[2] >= 0 && a[2] <= VaultIso.SIZE && l[0] >= 0 && l[0] <= VaultIso.SIZE, "inside the drawing: side " + rel);
            assertEquals(rel, VaultIso.pick(a[2], a[3], VaultIso.DOUBLE), "its arrow picks it: side " + rel);
        }
        double[] c = VaultIso.centre(VaultSides.FRONT, VaultIso.DOUBLE);
        assertEquals(VaultSides.FRONT, VaultIso.pick(c[0] - 15, c[1], VaultIso.DOUBLE), "the long front face");
    }
}
