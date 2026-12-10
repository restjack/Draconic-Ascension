package dev.restjack.draconicascension.ui;

/**
 * The soft status box's colours (#280, from {@link StatusBox#soft}), as plain Java so tests can check them: the box's
 * fill and edge tinted a little toward the state's colour, and which text reads on that fill.
 * <p>
 * #280: plain words after the state on the state line ("· Main Store 3 tanks" on the Rift Tank) are drawn in the box's
 * own text colour ({@code Palette.SubItem.text()}, as line 2), not in a list grey: the list grey ({@link ListColours#dim})
 * is made for the list box and falls to about 1.6:1 on the tinted dark fill. {@code SoftTintTest} checks it.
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

    /** {@code a} moved a fraction {@code f} toward {@code b}, opaque. */
    public static int mix(int a, int b, double f) {
        int r = (int) Math.round((a >> 16 & 255) * (1 - f) + (b >> 16 & 255) * f);
        int g = (int) Math.round((a >> 8 & 255) * (1 - f) + (b >> 8 & 255) * f);
        int bl = (int) Math.round((a & 255) * (1 - f) + (b & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
