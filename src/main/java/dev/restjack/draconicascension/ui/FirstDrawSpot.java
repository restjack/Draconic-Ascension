package dev.restjack.draconicascension.ui;

/**
 * #408: where a {@link FirstDraw} hook sits. Plain Java ({@code FirstDrawSpotTest}). Brandon's Core skips drawing a
 * child whose box misses the screen (#410), so the hook is {@link #SIZE} x {@link #SIZE} at the window's top left corner,
 * moved onto the screen where that corner is off it (a window bigger than the screen, at a big GUI scale).
 */
public final class FirstDrawSpot {
    private FirstDrawSpot() {}

    /** The hook's width and height: never 0, since a 0 x 0 box always misses the screen. */
    public static final int SIZE = 1;

    /** The hook's left (or top) edge for a window edge at {@code edge} on a screen {@code screen} wide (or high). */
    public static double at(double edge, int screen) {
        return Math.max(0, Math.min(edge, screen - SIZE));
    }
}
