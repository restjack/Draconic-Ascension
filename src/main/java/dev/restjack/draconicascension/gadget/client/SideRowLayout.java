package dev.restjack.draconicascension.gadget.client;

/**
 * The Weave I/O side list's rows, as plain numbers so a test checks them (the screen draws with its font).
 * <p>
 * #285: the threads line under the sides is one line with its own room: a rule near the top of its 18 px row and the
 * text under it, clear of the list's bottom edge. It used to be two lines ("Threads 0/2 · up to 8 blocks" over "No
 * threads yet"); two lines and a rule don't fit 18 px, and "0/2" already says there are none, so the how-to moved to
 * its tooltip.
 */
final class SideRowLayout {
    private SideRowLayout() {}

    /** A list row, a text line, and the text's top in a one-line row and in a two-line row. */
    static final int ROW = 18, LINE = 9, ONE_Y = 5, TOP_Y = 1, UNDER_Y = 10;
    /** #285: the threads line's rule and its text, from the row's top. */
    static final int FOOT_RULE_Y = 2, FOOT_TEXT_Y = 6;
}
