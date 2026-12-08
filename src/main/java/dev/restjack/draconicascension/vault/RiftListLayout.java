package dev.restjack.draconicascension.vault;

/**
 * Where everything sits on the Vault Tablet / Vault Terminal list (design A, issue #1), in GUI pixels from the window's
 * top left. No Minecraft types, so {@code RiftListLayoutTest} checks that it fits 320 x 240 and the texts fit their
 * places. The window has a fixed size, so it is the same at every GUI scale (scale 4 on a 1080p screen leaves 480 x
 * 270, which it fits too).
 */
public final class RiftListLayout {
    private RiftListLayout() {}

    /** Window, padding, content width; the frame's glow and accent line add {@link #FRAME} on each side. */
    public static final int W = 314, H = 231, P = 6, CW = W - 2 * P, FRAME = 2;
    /** Small text (the second lines, numbers, hints) is drawn at 3/4 size. */
    public static final float SMALL = 0.75F;

    // header
    public static final int TITLE_Y = 5, BAR_Y = 17, BAR_H = 4, LINE2_Y = 25;
    /** Gap between the charge numbers and the bar. */
    public static final int BAR_GAP = 5, BAR_MIN = 150;
    // tools: search, sort, reverse
    public static final int TOOLS_Y = 35, TOOLS_H = 13, SORT_W = 74, DIR_W = 13, TOOL_GAP = 2;
    // filter chips
    public static final int CHIPS_Y = 51, CHIP_H = 11, CHIP_PAD = 9, CHIP_GAP = 1;
    // the list
    public static final int LIST_Y = 65, LIST_H = 149, ROW = 19, GAP = 1, SECT = 11, SCROLLBAR = 5;
    // the pop-up hint (over the list's bottom) and the footer
    public static final int TOAST_H = 12, FOOT_Y = H - 13, FOOT_H = 11;
    // a row's parts, from the row's left
    public static final int STAR_X = 4, KEYS_X = 14, NAME_X = 28, FILL_W = 66, WHERE_W = 50, ACTS_W = 16, COL_GAP = 4;
    /** The narrowest name column allowed (with the scrollbar showing). */
    public static final int NAME_MIN = 120;

    public record Rect(int x, int y, int w, int h) {
        public int right() {
            return x + w;
        }

        public int bottom() {
            return y + h;
        }

        public boolean overlaps(Rect o) {
            return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
        }

        public boolean inside(Rect o) {
            return x >= o.x && y >= o.y && right() <= o.right() && bottom() <= o.bottom();
        }
    }

    public static int searchW() {
        return CW - SORT_W - DIR_W - 2 * TOOL_GAP;
    }

    public static Rect search() {
        return new Rect(P, TOOLS_Y, searchW(), TOOLS_H);
    }

    public static Rect sort() {
        return new Rect(P + searchW() + TOOL_GAP, TOOLS_Y, SORT_W, TOOLS_H);
    }

    public static Rect dir() {
        return new Rect(P + CW - DIR_W, TOOLS_Y, DIR_W, TOOLS_H);
    }

    public static Rect list() {
        return new Rect(P, LIST_Y, CW, LIST_H);
    }

    public static Rect footer() {
        return new Rect(P, FOOT_Y + 1, CW, FOOT_H);
    }

    /** The row width: the content width, less the scrollbar when the list scrolls. */
    public static int rowW(boolean scrolls) {
        return CW - (scrolls ? SCROLLBAR : 0);
    }

    /** A row's columns (x from the row's left): name, fill bar, where, the hover actions. */
    public record Cols(int nameX, int nameW, int fillX, int whereX, int actsX) {}

    public static Cols cols(int rowW) {
        int actsX = rowW - ACTS_W - 1;
        int whereX = actsX - 2 - WHERE_W;
        int fillX = whereX - COL_GAP - FILL_W;
        return new Cols(NAME_X, fillX - COL_GAP - NAME_X, fillX, whereX, actsX);
    }

    /** Width of a small text given its full-size width. */
    public static int small(int fullWidth) {
        return (int) Math.ceil(fullWidth * SMALL);
    }

    /** The full-size width a small text may have to fit {@code w} small pixels. */
    public static int unsmall(int w) {
        return (int) (w / SMALL);
    }

    /** A filter chip: its label (full size) and count (small). */
    public static int chipW(int labelW, int countFullW) {
        return labelW + small(countFullW) + CHIP_PAD;
    }

    /** Does the window, with its frame, fit a screen of this many GUI pixels? */
    public static boolean fits(int screenW, int screenH) {
        return W + 2 * FRAME <= screenW && H + 2 * FRAME <= screenH;
    }
}
