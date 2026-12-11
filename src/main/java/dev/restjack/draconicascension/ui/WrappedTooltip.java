package dev.restjack.draconicascension.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * A screen tooltip whose long lines wrap (#370): each line is split at {@link TooltipWidth#of} for this mouse
 * position, then the vanilla positioner places it (flipped left at the right edge), so no line runs off the screen. Use
 * in place of {@code setComponentTooltipForNextFrame} for tooltips with a sentence in them.
 */
public final class WrappedTooltip {
    private WrappedTooltip() {}

    /** Sets {@code lines} as next frame's tooltip, wrapped to fit a screen {@code screenWidth} wide. */
    public static void set(GuiGraphicsExtractor g, Font font, List<Component> lines, int screenWidth, int mouseX, int mouseY) {
        int width = TooltipWidth.of(screenWidth, mouseX);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component line : lines) out.addAll(font.split(line, width));
        g.setTooltipForNextFrame(font, out, mouseX, mouseY);
    }
}
