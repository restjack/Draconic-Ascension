package dev.restjack.draconicascension.ui;

/**
 * The size rules of the sides view, the same on every In / Out screen (#564). Plain Java ({@code SidesLayoutTest}).
 * <ul>
 *     <li>On a screen (Solar Crystal, Compact Core, Weave I/O and Tap, the Quarry's Sides tab): a {@link #INLINE} square.</li>
 *     <li>In the Sides window ({@link SidesPopup}: the machines, Rift Crystal, Tank, Magnet): a {@link #WINDOW} square.</li>
 *     <li>A flat drawing bigger than that square (the Rift Vault's own 112 px art) sets the square instead, so the
 *     flat fallback and the 3D view always share one square.</li>
 * </ul>
 * Layouts: the square with the legend under it ({@link #drawingHeight}), or the square with the six-side list beside
 * it and the legend under the list ({@link #fullWidth}, {@link #fullHeight}).
 */
public final class SidesLayout {
    /** The square of a sides view placed on a screen. */
    public static final int INLINE = 104;
    /** The square of a sides view in the Sides window. */
    public static final int WINDOW = 150;
    /** Narrowest list beside the square, and the gap between them. */
    public static final int LIST_MIN = 96, LIST_GAP = 4;
    /** The list's row step, and the legend line's height. */
    public static final int ROW = 13, LEGEND_H = 10;

    private SidesLayout() {}

    /** The square for a view on a screen ({@code window} false) or in the Sides window, holding a flat drawing {@code flat} px wide. */
    public static int square(boolean window, int flat) {
        return Math.max(window ? WINDOW : INLINE, flat);
    }

    /** The square with the list beside it. */
    public static int fullWidth(int square) {
        return square + LIST_GAP + LIST_MIN;
    }

    /** The square with the list beside it: the taller of the square and the six rows with the legend. */
    public static int fullHeight(int square) {
        return Math.max(square, 4 + 6 * ROW + 2 + LEGEND_H);
    }

    /** The square with the legend under it (or the square alone). */
    public static int drawingHeight(int square, boolean legend) {
        return legend ? square + 1 + LEGEND_H : square;
    }
}
