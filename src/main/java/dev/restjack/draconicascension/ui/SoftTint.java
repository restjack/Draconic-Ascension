package dev.restjack.draconicascension.ui;

/**
 * The soft status box's colours (#280, from {@link StatusBox#soft}), as plain Java so tests can check them: the box's
 * fill and edge tinted a little toward the state's colour, and which text reads on that fill.
 * <p>
 * #280: plain words after the state on the state line ("· Main Store 3 tanks" on the Rift Tank) are drawn in the box's
 * own text colour ({@code Palette.SubItem.text()}, as line 2), not in a list grey: the list grey ({@link ListColours#dim})
 * is made for the list box and falls to about 1.6:1 on the tinted dark fill. {@code SoftTintTest} checks it.
 * <p>
 * #283: state colours on the tinted box were low contrast (dark theme: red about 1.9:1, amber 2.8:1, green 3.8:1). Now the
 * dark theme's box is a little darker ({@link #DARK_SHADE}), and text in a state colour that still reads under
 * {@link #MIN_TEXT} on its fill is moved toward white (dark) or black (light) until it does ({@link #text}): same hue,
 * lighter or darker. The state bar keeps the state's own colour.
 */
public final class SoftTint {
    private SoftTint() {}

    /** How far the fill moves toward the state's colour. */
    public static final double FILL = 0.14;
    /** How far the edge moves toward the state's colour. */
    public static final double EDGE = 0.35;

    /** The fill for a box of colour {@code base} (0xRRGGBB or 0xAARRGGBB) with state colour {@code rgb} (-1: no tint), opaque. */
    public static int fill(int base, int rgb) {
        return rgb < 0 ? 0xFF000000 | base : mix(base, rgb, FILL);
    }

    /** The faint edge: a little darker than the box with no tint, else a little more toward the state's colour. */
    public static int edge(int base, int rgb) {
        return rgb < 0 ? mix(base, 0x000000, 0.2) : mix(base, rgb, EDGE);
    }

    /** #283: how far the dark theme's box colour moves toward black under a soft box (0 is the plain box colour). */
    public static final double DARK_SHADE = 0.25;
    /** #283: the least contrast of text on a soft box's fill (WCAG body text). */
    public static final double MIN_TEXT = 4.5;

    /** #283: the soft box's untinted colour for the theme's box colour {@code subItemFill}: a little darker on the dark theme. */
    public static int base(int subItemFill, boolean dark) {
        return dark ? mix(subItemFill, 0x000000, DARK_SHADE) : 0xFF000000 | subItemFill;
    }

    /**
     * #283: text colour {@code colour} (0xRRGGBB or 0xAARRGGBB) made to read on the soft box fill {@code fill}: unchanged
     * when it has {@link #MIN_TEXT} already, else moved toward white (dark theme) or black (light) in small steps until it
     * does, so the hue stays. Alpha is kept (opaque when it had none).
     */
    public static int text(int colour, int fill, boolean dark) {
        int a = (colour >>> 24) == 0 ? 0xFF000000 : colour & 0xFF000000;
        if (ListColours.contrast(colour, fill) >= MIN_TEXT) return a | colour & 0xFFFFFF;
        int to = dark ? 0xFFFFFF : 0x000000;
        for (int step = 1; step <= 50; step++) {
            int c = mix(colour, to, step / 50.0) & 0xFFFFFF;
            if (ListColours.contrast(c, fill) >= MIN_TEXT) return a | c;
        }
        return a | to;
    }

    /** {@code a} moved a fraction {@code f} toward {@code b}, opaque. */
    public static int mix(int a, int b, double f) {
        int r = (int) Math.round((a >> 16 & 255) * (1 - f) + (b >> 16 & 255) * f);
        int g = (int) Math.round((a >> 8 & 255) * (1 - f) + (b >> 8 & 255) * f);
        int bl = (int) Math.round((a & 255) * (1 - f) + (b & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
