package dev.restjack.draconicascension.ui;

/**
 * The rule for the channel list's empty text (#415): "No channels you may use: make one at a Rift Crystal." on the
 * pick page. It shows while there are no channels, also when the list has the "No channel" row ({@link ChannelPicker}
 * always has it, so before #415 the list was never empty and the text never showed). Then it sits under that row, in
 * up to two lines, in the same dim list text. Plain Java ({@code ChannelEmptyNoteTest}).
 */
public final class ChannelEmptyNote {
    private ChannelEmptyNote() {}

    /** A row of {@link ChannelList} (px). */
    static final int ROW = 12;
    /** The text's top in an empty list box, and its left and right margins (px). */
    static final int TOP = 6, SIDE = 4;
    /** One line of text (px). */
    static final int LINE = 10;

    /** Whether the empty text shows: no channels, whether or not the list has the "No channel" row. */
    static boolean shows(int channels) {
        return channels <= 0;
    }

    /** The text's top inside the list box: under the "No channel" row when there is one. */
    static int top(boolean offerNone) {
        return offerNone ? TOP + ROW : TOP;
    }

    /** Lines the text may take: two under the "No channel" row (the box has room), else one as before. */
    static int lines(boolean offerNone) {
        return offerNone ? 2 : 1;
    }

    /** The text's width in a list box {@code listW} wide. */
    static int width(double listW) {
        return (int) Math.floor(listW) - 2 * SIDE;
    }
}
