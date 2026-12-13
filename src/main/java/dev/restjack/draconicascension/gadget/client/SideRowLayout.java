package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.TextTrim;

import java.util.Arrays;
import java.util.function.ToIntFunction;

/**
 * The Weave I/O side list's rows, as plain numbers so a test checks them (the screen draws with its font).
 * <p>
 * #285: the threads line under the sides is one line with its own room: a rule near the top of its 18 px row and the
 * text under it, clear of the list's bottom edge. It used to be two lines ("Threads 0/2 · up to 8 blocks" over "No
 * threads yet"); two lines and a rule don't fit 18 px, and "0/2" already says there are none, so the how-to moved to
 * its tooltip.
 * <p>
 * #289: every side row on one tab has the same lines. Redstone rows are one line (the side's name; its block is in the
 * row tooltip and the line under the list), picked or not. On the other tabs a side that can take the type shows its
 * block under the name; one that can't, or an empty one, is one line. A thread is always two lines.
 */
final class SideRowLayout {
    private SideRowLayout() {}

    /** A list row, a text line, and the text's top in a one-line row and in a two-line row. */
    static final int ROW = 18, LINE = 9, ONE_Y = 5, TOP_Y = 1, UNDER_Y = 10;
    /** #285: the threads line's rule and its text, from the row's top. */
    static final int FOOT_RULE_Y = 2, FOOT_TEXT_Y = 6;

    /**
     * How many lines a list row shows.
     *
     * @param thread   a thread row (not a side)
     * @param redstone the Redstone tab is open
     * @param can      the side's block can take the open tab's type
     * @param empty    nothing is on that side
     */
    static int lines(boolean thread, boolean redstone, boolean can, boolean empty) {
        if (thread) return 2;
        if (redstone || !can || empty) return 1;
        return 2;
    }

    /**
     * #324: how many lines a side that can't take the open tab's type uses for its "why" ("Grass Block · no items"):
     * one when it fits {@code room}, else two (the block over "no items"). An empty side ("Empty") is always one.
     *
     * @param lineW the one-line text's width
     */
    static int cantLines(int lineW, int room, boolean empty) {
        return empty || lineW <= room ? 1 : 2;
    }

    /**
     * #350: the block's name on the first line of a wrapped can't-take row, in {@code room} px. The full name when it
     * fits; else it drops words from the front (the tier word first: "Draconic Compact Energy Core" reads "Compact
     * Energy Core") while at least two words are left (#499: a two-word name, tier and block, may drop to the block
     * word alone: "Draconic Disenchanter" reads "Disenchanter"); else the full name cut with "...". The row's tooltip
     * always has the full name.
     */
    static String cantName(String name, int room, ToIntFunction<String> widthOf) {
        if (widthOf.applyAsInt(name) <= room) return name;
        String[] words = name.strip().split(" +");
        for (int i = 1; words.length - i >= Math.min(2, words.length - 1); i++) {
            String rest = String.join(" ", Arrays.copyOfRange(words, i, words.length));
            if (widthOf.applyAsInt(rest) <= room) return rest;
        }
        return TextTrim.trim(widthOf, name, room);
    }
}
