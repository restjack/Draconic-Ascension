package dev.restjack.draconicascension.gadget.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #247: the Points page's buttons are as wide as their labels, in the wider pixel font too. */
class PointsLayoutTest {
    /** Pixel-font widths: "A-Z" 17, "Spot: none" 52, "Icon" 21, "Remove" 35, "Sure?" 29. A flat button keeps 3 px each side. */
    private static final int A_Z = 17, SPOT_NONE = 52, ICON = 21, REMOVE = 35;

    @Test
    void sortButtonHoldsItsWidestLabel() {
        int sort = PointsLayout.sortW(A_Z);
        assertTrue(sort - 6 >= A_Z, "A-Z is trimmed in a " + sort + " px button");
        assertEquals(PointsLayout.LIST_W, PointsLayout.searchW(sort) + PointsLayout.GAP + sort, "search and sort fill the list's width");
        assertEquals(PointsLayout.SORT_MIN, PointsLayout.sortW(5), "a short label keeps the old 22 px");
        assertTrue(PointsLayout.searchW(PointsLayout.sortW(200)) >= PointsLayout.LIST_W / 2 - PointsLayout.GAP, "the search field keeps half the width");
    }

    @Test
    void spotRowFitsItsLabelsAndTheDetailsWidth() {
        int[] w = PointsLayout.spotRow(ICON, REMOVE), x = PointsLayout.spotRowX(w);
        assertTrue(w[0] - 6 >= SPOT_NONE, "Spot: none is trimmed in a " + w[0] + " px button");
        assertTrue(w[2] - 6 >= ICON);
        assertTrue(w[3] - 6 >= REMOVE);
        assertEquals(PointsLayout.FAV_W, w[1]);
        assertEquals(PointsLayout.ROW_W, x[3] + w[3], "the row ends at the details' right edge");
        for (int k = 1; k < 4; k++) assertTrue(x[k] >= x[k - 1] + w[k - 1] + 2, "part " + k + " touches the one before");
    }

    @Test
    void smoothFontLabelsKeepTheirMinimums() {
        int[] w = PointsLayout.spotRow(18, 30);
        assertTrue(w[2] >= PointsLayout.ICON_MIN && w[3] >= PointsLayout.REMOVE_MIN);
        assertEquals(PointsLayout.ROW_W, PointsLayout.spotRowX(w)[3] + w[3]);
    }
}
