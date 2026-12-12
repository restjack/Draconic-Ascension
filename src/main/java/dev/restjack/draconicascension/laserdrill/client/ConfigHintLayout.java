package dev.restjack.draconicascension.laserdrill.client;

/**
 * #395, #408: where {@link DrillConfigHint}'s line goes on Draconic's item config screen (plain C). Plain Java
 * ({@code DrillConfigHintTest}). Draconic's box is {@link #BOX_W} wide and its inventory part {@link #INVENTORY_H} high
 * (ConfigurableItemGui, 26.1 port); the line sits just above the inventory part, so it is inside the box in the simple
 * view and just above it in the advanced or minimised view (where the box is shorter than its inventory part).
 */
public final class ConfigHintLayout {
    private ConfigHintLayout() {}

    /** Draconic's config box width and the height of its inventory part; the line's step and its text height. */
    static final int BOX_W = 218, INVENTORY_H = 97, LINE = 11, TEXT_H = 9;

    /** True for an element {@code width} wide: Draconic's config box (it is found by its width). */
    static boolean isBox(double width) {
        return Math.round(width) == BOX_W;
    }

    /** The line's top for Draconic's box with its bottom at {@code boxBottom}, {@code boxHeight} high. */
    static double top(double boxBottom, double boxHeight) {
        return boxBottom - Math.min(INVENTORY_H, boxHeight) - LINE;
    }
}
