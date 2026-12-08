package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #87 (from the Rift Vault's run 2f / 2g): the drawing's arrows, names and click picks, at every size. */
class SidesIsoTest {
    private static final List<SidesIso> ALL = List.of(SidesIso.VAULT, SidesIso.MEDIUM, SidesIso.SMALL);

    @Test
    void sizes() {
        assertEquals(112, SidesIso.VAULT.size);
        assertEquals(92, SidesIso.MEDIUM.size);
        assertEquals(66, SidesIso.SMALL.size);
        assertFalse(SidesIso.VAULT.shortNames());
        assertFalse(SidesIso.MEDIUM.shortNames());
        assertTrue(SidesIso.SMALL.shortNames(), "too small for words");
        assertEquals(7, SidesIso.VAULT.pickRange(), 1e-9);
        assertEquals(6, SidesIso.VAULT.head(), 1e-9);
    }

    @Test
    void arrowsPointOutAndStayInTheDrawing() {
        for (SidesIso iso : ALL)
            for (int r = 0; r < SideFrame.COUNT; r++) {
                double[] a = iso.arrow(r), c = iso.centre(r), l = iso.label(r);
                assertTrue(Math.hypot(a[2] - c[0], a[3] - c[1]) > Math.hypot(a[0] - c[0], a[1] - c[1]), SideFrame.NAMES[r] + " points away from the box");
                for (double v : new double[]{a[0], a[1], a[2], a[3], l[0], l[1]})
                    assertTrue(v >= 0 && v <= iso.size, SideFrame.NAMES[r] + " inside the drawing: " + v + " at size " + iso.size);
            }
        double[] f = SidesIso.normal(SideFrame.FRONT), b = SidesIso.normal(SideFrame.BACK);
        assertEquals(-f[0], b[0], 1e-9);
        assertEquals(-f[1], b[1], 1e-9);
        assertTrue(SidesIso.normal(SideFrame.TOP)[1] < 0, "top points up the screen");
    }

    @Test
    void clicksPickTheirSide() {
        for (SidesIso iso : ALL) {
            for (int r = 0; r < SideFrame.COUNT; r++) {
                double[] a = iso.arrow(r), l = iso.label(r);
                assertEquals(r, iso.pick((a[0] + a[2]) / 2, (a[1] + a[3]) / 2), "arrow of " + SideFrame.NAMES[r] + " at size " + iso.size);
                assertEquals(r, iso.pick(l[0], l[1]), "label of " + SideFrame.NAMES[r] + " at size " + iso.size);
            }
            double[] front = iso.point(0, -0.2, 0.5), right = iso.point(0.5, -0.2, 0);
            assertEquals(SideFrame.FRONT, iso.pick(front[0], front[1]), "a click on the front face");
            assertEquals(SideFrame.RIGHT, iso.pick(right[0], right[1]), "a click on the right face");
            assertEquals(-1, iso.pick(1, 1), "a corner of the drawing picks nothing");
        }
    }

    /** Run 2g: the double vault is one long box; its Left and Right arrows sit further out, the rest as on a single. */
    @Test
    void doubleBoxIsWider() {
        SidesIso iso = SidesIso.VAULT;
        double[] r1 = iso.arrow(SideFrame.RIGHT, SidesIso.SINGLE), r2 = iso.arrow(SideFrame.RIGHT, SidesIso.DOUBLE);
        assertTrue(r2[0] > r1[0], "the Right arrow moves right");
        assertTrue(iso.arrow(SideFrame.LEFT, SidesIso.DOUBLE)[0] < iso.arrow(SideFrame.LEFT)[0]);
        assertArrayEquals(iso.arrow(SideFrame.TOP), iso.arrow(SideFrame.TOP, SidesIso.DOUBLE), 1e-9);
        for (int rel = 0; rel < SideFrame.COUNT; rel++) {
            double[] a = iso.arrow(rel, SidesIso.DOUBLE), l = iso.label(rel, SidesIso.DOUBLE);
            assertTrue(a[2] >= 0 && a[2] <= iso.size && l[0] >= 0 && l[0] <= iso.size, "inside the drawing: side " + rel);
            assertEquals(rel, iso.pick(a[2], a[3], SidesIso.DOUBLE), "its arrow picks it: side " + rel);
        }
        double[] c = iso.centre(SideFrame.FRONT, SidesIso.DOUBLE);
        assertEquals(SideFrame.FRONT, iso.pick(c[0] - 15, c[1], SidesIso.DOUBLE), "the long front face");
    }

    @Test
    void theVisibleFacesAreQuadsAndHiddenOnesAreNot() {
        for (int r = 0; r < SideFrame.COUNT; r++)
            assertEquals(SideFrame.hidden(r) ? 0 : 4, SidesIso.VAULT.face(r).length, SideFrame.NAMES[r]);
    }
}
