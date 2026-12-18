package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Shared bits for DA screens (style rule: a status message on every click). Brandon's Core's theme and info buttons
 * print nothing; these wrap them so each screen's own status line says what happened. Client side only.
 */
public final class ScreenKit {
    private ScreenKit() {}

    /** Key hint lines (#104) for the end of a tooltip: grey, one per line, in the style guide's order. */
    public static List<Component> hints(KeyHints hints) {
        return hints.lines((key, args) -> Component.translatable(key, args).withStyle(ChatFormatting.GRAY));
    }

    /**
     * #242: the same key hint lines for a panel (an Info window) rather than a tooltip: in the panel's grey
     * ({@code ListColours.dim}, as {@code GadgetView.dim}), so they read on the light theme too. {@link #hints} is grey
     * {@code #AAAAAA}, made for the dark tooltip, and its key words keep that grey inside a panel.
     */
    public static List<Component> panelHints(KeyHints hints) {
        int grey = dev.restjack.draconicascension.ui.ListColours.dim() & 0xFFFFFF;
        return hints.lines((key, args) -> Component.translatable(key, args).withColor(grey));
    }

    /** Short message for a click that comes before the screen's first data from the server. */
    public static Component loading() {
        return Component.translatable("screen.draconicascension.loading");
    }
}
