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

    /**
     * #208: the arrows ran into the side names (Solar Crystal Sides, Compact Core). For names from a letter to "Bottom"
     * (31 px), every arrow's outer end, with the cross or head there ({@link SidesIso#TIP}), clears its name's backing by
     * {@link SidesIso#NAME_GAP}; the arrow keeps at least its head's length; names stay inside the drawing, off each
     * other and off the box's visible corners; and a click on a name or an arrow still picks its side.
     */
    @Test
    void arrowsEndShortOfTheirNames() {
        double[][] widths = {{5, 5, 5, 5, 5, 5}, {27, 27, 21, 21, 11, 23}, {31, 31, 31, 31, 31, 31}};
        for (SidesIso iso : ALL)
            for (double hw : iso == SidesIso.VAULT ? new double[]{SidesIso.SINGLE, SidesIso.DOUBLE} : new double[]{SidesIso.SINGLE})
                for (double[] tw : iso.shortNames() ? new double[][]{widths[0]} : widths) {
                    double[][] box = new double[SideFrame.COUNT][];
                    for (int r = 0; r < SideFrame.COUNT; r++) {
                        String what = SideFrame.NAMES[r] + " at size " + iso.size + ", hw " + hw + ", width " + tw[r];
                        double[] a = iso.arrow(r, hw, tw[r]), l = iso.label(r, hw, tw[r]), h = SidesIso.nameHalf(tw[r]);
                        assertTrue(SidesIso.clears(a[2], a[3], l, h), what + ": the arrow runs into its name");
                        assertTrue(Math.hypot(a[2] - a[0], a[3] - a[1]) >= iso.head() - 1e-9, what + ": the arrow is shorter than its head");
                        box[r] = new double[]{l[0] - h[0], l[1] - h[1], l[0] + h[0], l[1] + h[1]};
                        assertTrue(box[r][0] >= -1e-9 && box[r][1] >= -1e-9 && box[r][2] <= iso.size + 1e-9 && box[r][3] <= iso.size + 1e-9, what + ": inside");
                        for (double x : new double[]{-hw, hw}) for (double y : new double[]{-.5, .5}) for (double z : new double[]{-.5, .5}) {
                            double[] p = iso.point(x, y, z);
                            assertFalse(p[0] > box[r][0] && p[0] < box[r][2] && p[1] > box[r][1] && p[1] < box[r][3], what + ": covers a corner of the box");
                        }
                        assertEquals(r, iso.pick(l[0], l[1], hw, tw), what + ": a click on the name");
                        assertEquals(r, iso.pick((a[0] + a[2]) / 2, (a[1] + a[3]) / 2, hw, tw), what + ": a click on the arrow");
                    }
                    for (int i = 0; i < SideFrame.COUNT; i++)
                        for (int j = i + 1; j < SideFrame.COUNT; j++)
                            assertFalse(box[i][0] < box[j][2] && box[j][0] < box[i][2] && box[i][1] < box[j][3] && box[j][1] < box[i][3],
                                    SideFrame.NAMES[i] + " and " + SideFrame.NAMES[j] + " overlap at size " + iso.size);
                }
        // the export's case: before, the name sat 0.25 block past the arrow's end, inside the name's own backing
        SidesIso m = SidesIso.MEDIUM;
        double[] c = m.centre(SideFrame.TOP), h = SidesIso.nameHalf(11);
        assertFalse(SidesIso.clears(c[0], c[1] - m.scale * SidesIso.ARROW_TO, new double[]{c[0], c[1] - m.scale * 1.2}, h));
    }

    @Test
    void theVisibleFacesAreQuadsAndHiddenOnesAreNot() {
        for (int r = 0; r < SideFrame.COUNT; r++)
            assertEquals(SideFrame.hidden(r) ? 0 : 4, SidesIso.VAULT.face(r).length, SideFrame.NAMES[r]);
    }
}
