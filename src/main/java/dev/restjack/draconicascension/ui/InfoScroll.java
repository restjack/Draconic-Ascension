package dev.restjack.draconicascension.ui;

/**
 * #232 (#204): plain-Java layout of an Info window ({@link SidePanel#info}) whose text can be taller than the room. The
 * window grows to its text, past the block window up to the screen's height (less {@link #EDGE} px each side); what is
 * still too tall scrolls, with the flat scroll bar and the mouse wheel (one {@link InfoHeight#ROW} a notch). A window that
 * fits its block window keeps the height and place it always had (centred on the block window).
 */
public final class InfoScroll {
    private InfoScroll() {}

    /** The gap kept between a grown Info window and the screen's top and bottom edge. */
    public static final int EDGE = 4;

    /** The window's height: the height it asks for ({@code asked}), at most the screen's height less the edges. */
    public static int window(int asked, int screen) {
        return Math.max(0, Math.min(asked, screen - 2 * EDGE));
    }

    /**
     * The window's top: centred on the block window ({@code rootTop}, {@code rootH}) as before; a window taller than the
     * block window is moved so it stays on the screen.
     */
    public static int top(double rootTop, double rootH, int h, int screen) {
        int centred = (int) (rootTop + Math.round((rootH - h) / 2));
        if (h <= rootH) return centred;
        return Math.max(Math.min(EDGE, screen - h), Math.min(centred, screen - EDGE - h));
    }

    /** How far the text can scroll: the part of {@code need} px of text that does not fit {@code room} px; 0 when it fits. */
    public static int maxScroll(int need, int room) {
        return Math.max(0, need - room);
    }

    /** {@code scroll} kept between 0 and {@link #maxScroll}. */
    public static int clamp(int scroll, int need, int room) {
        return Math.max(0, Math.min(scroll, maxScroll(need, room)));
    }

    /** The scroll bar's place (0 top, 1 bottom) for {@code scroll}. */
    public static double pos(int scroll, int need, int room) {
        int max = maxScroll(need, room);
        return max == 0 ? 0 : clamp(scroll, need, room) / (double) max;
    }

    /** The scroll for the bar's place {@code pos} (0 top, 1 bottom), in whole pixels. */
    public static int scroll(double pos, int need, int room) {
        return (int) Math.round(Math.max(0, Math.min(1, pos)) * maxScroll(need, room));
    }

    /** The bar's length as a share of its track: the room over the text, at most 1. */
    public static double ratio(int need, int room) {
        return need <= 0 ? 1 : Math.min(1, room / (double) need);
    }

    /** One mouse-wheel notch as a share of the bar's travel: one text row. */
    public static double step(int need, int room) {
        int max = maxScroll(need, room);
        return max == 0 ? 0 : Math.min(1, InfoHeight.ROW / (double) max);
    }
}
