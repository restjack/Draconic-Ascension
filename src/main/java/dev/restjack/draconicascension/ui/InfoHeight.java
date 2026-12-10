package dev.restjack.draconicascension.ui;

/**
 * #204 (#210): plain-Java height of an Info window's text, so the window grows to its text in both fonts instead of
 * cutting its last paragraph. A paragraph takes 10 px a wrapped row; paragraphs are 3 px apart, or 1 px after a bold
 * heading. {@link SidePanel#textHeight} measures the rows with the screen's font and asks this for the sum.
 */
public final class InfoHeight {
    private InfoHeight() {}

    /** Pixels per wrapped row, and the gaps after a paragraph and after a bold heading. */
    public static final int ROW = 10, GAP = 3, GAP_BOLD = 1;

    /** The text's height: {@code rows[i]} wrapped rows in paragraph i (0 counts as 1), {@code bold[i]} if it is a heading. */
    public static int text(int[] rows, boolean[] bold) {
        int h = 0, gap = 0;
        for (int i = 0; i < rows.length; i++) {
            h += Math.max(1, rows[i]) * ROW;
            gap = bold[i] ? GAP_BOLD : GAP;
            h += gap;
        }
        return Math.max(0, h - gap);
    }

    /**
     * #256: the Info window's Guide row under the scrolling part (a 16 px button, 4 px above it), the gap between the
     * text and the stats card, and a stats card's height for {@code n} rows (as {@code StatRows.height}).
     */
    public static final int GUIDE = 20, STATS_GAP = 4;

    /** #256: a stats card's height: 4 px above the rows, 10 px a row, 2 px below. */
    public static int stats(int n) {
        return 4 + n * ROW + 2;
    }

    /** #256: the Info window's scrolling part: the text ({@code text} px), then the stats card of {@code statRows} rows, if any. */
    public static int content(int text, int statRows) {
        if (statRows <= 0) return text;
        return text + (text > 0 ? STATS_GAP : 0) + stats(statRows);
    }

    /** The window's height: the title band, the text and a 4 px edge, never under {@code min}. */
    public static int window(int title, int text, int min) {
        return Math.max(min, title + text + 4);
    }
}
