package dev.restjack.draconicascension.gadget.client;

/**
 * #239: the Weave Relay page's layout from its wrapped text (style guide 1b: grow, don't cut). The description under
 * the heading takes as many lines as it wraps to and the links list starts under it; the range line under the list
 * wraps too. When the text grows, the list shows fewer rows (it scrolls) so the page still fits its window. Plain
 * numbers, so a test checks it; the screen measures the lines with its font.
 */
final class RelayLayout {
    private RelayLayout() {}

    /** The heading band, where the description starts, a text line, a list row and the most rows shown. */
    static final int HEAD_H = 13, TEXT_Y = 17, LINE = 9, RH = 18, MAX_ROWS = 7;
    /** Space under the description's last line and around the range line (style guide 1b: 4 to 6 px between groups). */
    static final int GAP = 4;

    /** The list box's top for a description of {@code lines} lines (2 lines: 42, as before #239). */
    static int boxY(int lines) {
        return TEXT_Y + 2 + Math.max(1, lines) * LINE + GAP + 1;
    }

    /** The list box's height for {@code rows} rows. */
    static int boxH(int rows) {
        return rows * RH + 2;
    }

    /** How many rows the list shows on a page {@code h} px high, with the range line taking {@code rangeLines} lines. */
    static int rows(int h, int descLines, int rangeLines) {
        int room = h - boxY(descLines) - 2 - GAP - Math.max(1, rangeLines) * LINE;
        return Math.max(1, Math.min(MAX_ROWS, room / RH));
    }

    /** The range line's top: under the list box. */
    static int rangeY(int descLines, int rows) {
        return boxY(descLines) + boxH(rows) + GAP;
    }
}
