package dev.restjack.draconicascension.ui;

/**
 * #232 (#204): plain-Java layout of an Info window ({@link SidePanel#info}) whose text can be taller than the room. The
 * window grows to its text, past the block window up to the screen's height (less {@link #EDGE} px each side); what is
 * still too tall scrolls, with the flat scroll bar and the mouse wheel (one {@link InfoHeight#ROW} a notch). A window that
 * fits its block window is centred on it under the block window's title band (#275).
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
     * #275: the block window's title band, kept clear by the Info window: Brandon's Core's heading sits 4 px down and is
     * 8 px high, then a 2 px gap.
     */
    public static final int BAND = 14;

    /**
     * The window's top: centred on the block window ({@code rootTop}, {@code rootH}) under its title band ({@link #BAND},
     * #275: it used to be centred on the whole block window, so a tall Info box covered the title). A window taller than
     * the room under the band starts right under the band, and is moved up only as far as it must to stay on the screen.
     */
    public static int top(double rootTop, double rootH, int h, int screen) {
        double below = rootTop + BAND, room = rootH - BAND;
        if (h <= room) return (int) (below + Math.round((room - h) / 2));
        return Math.max(Math.min(EDGE, screen - h), Math.min((int) below, screen - EDGE - h));
    }

    /**
     * #208: as {@link #top(double, double, int, int)}, but the window's top edge never cuts one of the rows in
     * {@code whole} ({y0, y1}: the row's first and last pixel, from the block window's top; null: none). A top edge on
     * such a row moves up to cover the row wholly, if that stays under the title band; else down to just under the row,
     * if the window still ends in the block window; else it stays. (Ward Info cut the Wards list's header row in half.)
     */
    public static int top(double rootTop, double rootH, int h, int screen, int[][] whole) {
        int t = top(rootTop, rootH, h, screen);
        if (whole == null) return t;
        for (int[] row : whole) {
            int y0 = (int) Math.round(rootTop) + row[0], y1 = (int) Math.round(rootTop) + row[1];
            if (t < y0 || t > y1) continue;
            if (y0 - 1 >= rootTop + BAND) return y0 - 1;
            if (y1 + 1 + h <= rootTop + rootH) return y1 + 1;
            return t;
        }
        return t;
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
