package dev.restjack.draconicascension.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Header (#100): the title only, centred at the top of the window. No theme toggle, "i", "?" or numbers here: those
 * go to the side buttons (#86), the status box (#101) or Info. Brandon's Core screens use {@code GuiToolkit.createHeading}
 * the same way. Client only.
 */
public final class Header {
    private Header() {}

    /** Height the header takes, including the gap under it. */
    public static final int HEIGHT = 14;

    /** Draws the title centred in {@code w}, trimmed with "..." if it does not fit, in the window's text colour. */
    public static void draw(GuiGraphicsExtractor g, Font font, Component title, int x, int y, int w) {
        draw(g, font, title, x, y, w, TextInk.window());
    }

    /** As above in {@code colour} (0xAARRGGBB; #231: a flat window takes {@code FlatButton.text(true)}). */
    public static void draw(GuiGraphicsExtractor g, Font font, Component title, int x, int y, int w, int colour) {
        String text = Texts.trim(font, title.getString(), w);
        g.text(font, text, x + (w - font.width(text)) / 2, y + 3, TextInk.opaque(colour), false);
    }
}
