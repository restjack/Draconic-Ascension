package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;

/**
 * Text colours for vanilla text drawing (#231). In this Brandon's Core port {@code Palette.BG.text()} and
 * {@code Palette.SubItem.text()} return 0xRRGGBB with no alpha. Brandon's Core's own {@code GuiRender.drawString} makes
 * such a colour opaque, but vanilla {@code GuiGraphicsExtractor.text} skips text with alpha 0, so a screen drawn with
 * vanilla calls showed no text at all. Take the theme text colours from here when drawing with {@code g.text}.
 * {@code TextInkTest} checks the colours and that no {@code g.text} call takes a Palette colour directly.
 */
public final class TextInk {
    private TextInk() {}

    /** The colour made opaque when it has (almost) no alpha, the same rule as Brandon's Core's {@code GuiRender}. */
    public static int opaque(int colour) {
        return (colour & 0xFC000000) == 0 ? colour | 0xFF000000 : colour;
    }

    /** Text on the window ({@code Palette.BG}), 0xAARRGGBB. */
    public static int window() {
        return opaque(Palette.BG.text());
    }

    /** Text on an inner box ({@code Palette.SubItem}), 0xAARRGGBB. */
    public static int box() {
        return opaque(Palette.SubItem.text());
    }
}
