package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;

/**
 * List colours (#177): the one place for the colours of the sunken list boxes (channel lists, card lists, filter lists,
 * graphs, stats boxes). They follow Brandon's Core's light / dark theme, so no screen keeps its own {@code LIST_BG}.
 * <p>
 * Dark theme: the near-black box the screens had before (unchanged). Light theme: a light box with dark text.
 * A screen's own accent colours (values, flows, tiers) drawn as text on the box go through {@link #on}: as given on
 * dark, darkened on light until they read on the light box. Read the colours each frame (method references such as
 * {@code ListColours::bg}), so a theme switch in Settings shows at once. {@code ListColoursTest} checks the contrast.
 */
public final class ListColours {
    private ListColours() {}

    /** Dark theme: box, edge, text, grey text, hover tint. */
    public static final int DARK_BG = 0xFF1A1A1A, DARK_EDGE = 0xFF555555, DARK_TEXT = 0xFFD0D0D0, DARK_DIM = 0xFF909090,
            DARK_HOVER = 0x30FFFFFF;
    /** Light theme: a box a little lighter than the window ({@code Palette.BG} light 0xC6C6C6), edge as a slot's. */
    public static final int LIGHT_BG = 0xFFE6E6E6, LIGHT_EDGE = 0xFF8B8B8B, LIGHT_TEXT = 0xFF202020, LIGHT_DIM = 0xFF505050,
            LIGHT_HOVER = 0x20000000;
    /** The value colour (numbers, the picked row) before {@link #on}: aqua on dark, dark blue on light. */
    public static final int VALUE = 0xFF7FD8FF;
    /**
     * #187: the picked row, the same in both themes so it never reads like a hover: a light lilac fill, dark text on
     * it ({@link #PICKED_TEXT}, {@link #PICKED_DIM} for its second line) and a green bar at its left edge.
     */
    public static final int PICKED = 0xFFD9D2F2, PICKED_TEXT = 0xFF202020, PICKED_DIM = 0xFF4A4A5A, PICKED_BAR = 0xFF46B35A;
    /** {@link #on} darkens an accent until it has this contrast with the light box (WCAG body text). */
    public static final double MIN_CONTRAST = 4.5;

    public static int bg() {
        return bg(BCConfig.darkMode);
    }

    public static int edge() {
        return edge(BCConfig.darkMode);
    }

    /** Plain text in a list row. */
    public static int text() {
        return text(BCConfig.darkMode);
    }

    /** Grey text: column heads, empty-list lines, second columns (the same as {@code GadgetView.dim()}). */
    public static int dim() {
        return dim(BCConfig.darkMode);
    }

    /** #465: a row's note on the right (see {@link #note(boolean, boolean, boolean)}), in the current theme. */
    public static int note(boolean usable, boolean lit) {
        return note(usable, lit, BCConfig.darkMode);
    }

    /** Numbers and the picked row. */
    public static int value() {
        return on(VALUE);
    }

    /** #187: the picked row's fill (see {@link #PICKED}). */
    public static int picked() {
        return PICKED;
    }

    /** #187: text on the picked row. */
    public static int pickedText() {
        return PICKED_TEXT;
    }

    /** #187: grey text on the picked row. */
    public static int pickedDim() {
        return PICKED_DIM;
    }

    /** #187: the green bar at the picked row's left edge. */
    public static int pickedBar() {
        return PICKED_BAR;
    }

    /** The see-through tint over a hovered row. */
    public static int hover() {
        return BCConfig.darkMode ? DARK_HOVER : LIGHT_HOVER;
    }

    /** A screen's own text colour on the list box: as given on the dark theme, darkened to read on the light one. */
    public static int on(int darkColour) {
        return on(darkColour, BCConfig.darkMode);
    }

    // ------------------------------------------------------------------ plain logic (tests)

    public static int bg(boolean dark) {
        return dark ? DARK_BG : LIGHT_BG;
    }

    public static int edge(boolean dark) {
        return dark ? DARK_EDGE : LIGHT_EDGE;
    }

    public static int text(boolean dark) {
        return dark ? DARK_TEXT : LIGHT_TEXT;
    }

    public static int dim(boolean dark) {
        return dark ? DARK_DIM : LIGHT_DIM;
    }

    /**
     * #465: the note on the right of a list row that is not picked: grey, or the plain text colour when the list lights
     * its notes ({@code lit}, the Enchanter's library: the learned level) and the row is usable. A grey row's note stays grey.
     */
    public static int note(boolean usable, boolean lit, boolean dark) {
        return usable && lit ? text(dark) : dim(dark);
    }

    /**
     * The accent for the theme: unchanged on dark; on light, its red, green and blue scaled down together (same hue)
     * until the contrast with {@link #LIGHT_BG} is at least {@link #MIN_CONTRAST}. A grey becomes {@link #LIGHT_TEXT} (light
     * greys and white) or {@link #LIGHT_DIM}, so {@code on(DARK_TEXT)} is {@link #text} and {@code on(DARK_DIM)} is {@link #dim}.
     * Alpha is kept.
     */
    public static int on(int colour, boolean dark) {
        if (dark || contrast(colour, LIGHT_BG) >= MIN_CONTRAST) return colour;
        int a = colour & 0xFF000000, r = (colour >> 16) & 0xFF, g = (colour >> 8) & 0xFF, b = colour & 0xFF;
        if (r == g && g == b) return a | ((r >= 0xC0 ? LIGHT_TEXT : LIGHT_DIM) & 0xFFFFFF); // a grey: text or grey text
        for (int step = 19; step >= 0; step--) {
            double f = step / 20.0;
            int c = a | (int) (r * f) << 16 | (int) (g * f) << 8 | (int) (b * f);
            if (contrast(c, LIGHT_BG) >= MIN_CONTRAST) return c;
        }
        return a;
    }

    /** WCAG contrast ratio of two colours (alpha ignored), 1 to 21. */
    public static double contrast(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int c) {
        return 0.2126 * channel(c >> 16) + 0.7152 * channel(c >> 8) + 0.0722 * channel(c);
    }

    private static double channel(int v) {
        double s = (v & 0xFF) / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
