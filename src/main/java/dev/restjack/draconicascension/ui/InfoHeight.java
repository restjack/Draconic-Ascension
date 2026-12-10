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

    /** The window's height: the title band, the text and a 4 px edge, never under {@code min}. */
    public static int window(int title, int text, int min) {
        return Math.max(min, title + text + 4);
    }
}
