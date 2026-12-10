package dev.restjack.draconicascension.gadget.client;

/**
 * #247: the Pedestal Points page's button widths from their labels, so no label is trimmed in either font. A flat
 * button keeps 3 px each side of its label ({@code FlatButton}); {@link #PAD} adds a pixel more. Plain numbers, so a
 * test checks it; the page measures the labels with its font.
 */
final class PointsLayout {
    private PointsLayout() {}

    /** A button's width over its label's. */
    static final int PAD = 8;
    /** The search field and the sort button share the list's width, 2 px apart; the sort button is at least 22 px. */
    static final int LIST_W = 120, GAP = 2, SORT_MIN = 22;
    /** The Spot row: Spot, the 16 px favourite toggle, Icon and Remove across the details' width (163 px). */
    static final int ROW_W = 163, FAV_W = 16, ICON_MIN = 24, REMOVE_MIN = 30, SPOT_MIN = 40;

    /** A button wide enough for a label {@code textW} px wide, and at least {@code min}. */
    static int fit(int textW, int min) {
        return Math.max(min, textW + PAD);
    }

    /** The sort button's width for its widest label (so it does not jump when the sort changes). */
    static int sortW(int widestLabel) {
        return Math.min(LIST_W / 2, fit(widestLabel, SORT_MIN));
    }

    /** The search field's width beside a sort button {@code sortW} wide. */
    static int searchW(int sortW) {
        return LIST_W - GAP - sortW;
    }

    /**
     * The Spot row's widths: {Spot, favourite, Icon, Remove}. Icon and Remove fit their labels; Spot takes the rest
     * (it holds the longest words, "Spot: none"). Gaps: 2 px, 3 px before Remove.
     */
    static int[] spotRow(int iconLabel, int removeLabel) {
        int icon = fit(iconLabel, ICON_MIN), remove = fit(removeLabel, REMOVE_MIN);
        int spot = Math.max(SPOT_MIN, ROW_W - GAP - FAV_W - GAP - icon - 3 - remove);
        return new int[]{spot, FAV_W, icon, remove};
    }

    /** The x of each part of {@link #spotRow} from the row's left. */
    static int[] spotRowX(int[] w) {
        int spot = 0, fav = spot + w[0] + GAP, icon = fav + w[1] + GAP, remove = icon + w[2] + 3;
        return new int[]{spot, fav, icon, remove};
    }
}
