package dev.restjack.draconicascension.ui;

import net.minecraft.client.gui.Font;

/**
 * Text helpers for drawing parts (#144, cut-off names #103): text that does not fit is trimmed with "...", never
 * scaled down; the caller shows the full text in a tooltip. Client only.
 */
public final class Texts {
    private Texts() {}

    public static final String ELLIPSIS = "...";

    /** The text, or as much as fits in {@code width} pixels followed by "...". */
    public static String trim(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width(ELLIPSIS))) + ELLIPSIS;
    }

    /** True when {@link #trim} would cut the text. */
    public static boolean trimmed(Font font, String text, int width) {
        return font.width(text) > width;
    }
}
