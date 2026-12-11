package dev.restjack.draconicascension.ui;

/**
 * The widest a screen tooltip's text may be (#370): {@link #MAX} at most, and no wider than the room on the side the
 * vanilla positioner puts it (right of the mouse, or flipped to its left when the right side is too narrow), so a long
 * line wraps instead of running past the screen edge. Plain Java; {@link WrappedTooltip} draws with it.
 */
public final class TooltipWidth {
    private TooltipWidth() {}

    /** The widest a tooltip's text gets on a wide screen (pixels), close to an item tooltip's width. */
    public static final int MAX = 200;
    /** The narrowest wrap (pixels), so a mouse near the edge of a tiny window still gets readable lines. */
    public static final int MIN = 60;
    /** The vanilla positioner's gaps: the text starts 12 right of the mouse, or ends 24 left of it, and keeps 4 from the edge. */
    static final int RIGHT_GAP = 12, LEFT_GAP = 24, EDGE = 4;

    /** The wrap width for a screen {@code screenWidth} wide with the mouse at {@code mouseX}. */
    public static int of(int screenWidth, int mouseX) {
        int right = screenWidth - mouseX - RIGHT_GAP - EDGE, left = mouseX - LEFT_GAP - EDGE;
        return Math.max(MIN, Math.min(MAX, Math.max(right, left)));
    }
}
