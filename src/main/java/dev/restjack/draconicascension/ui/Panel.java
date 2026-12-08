package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Window panel (#144): the themed window behind a plain vanilla screen, in Brandon's Core colours ({@code Palette.BG}),
 * so light and dark theme both work. Brandon's Core screens ({@code ModularGui}) keep their own background. Also holds
 * the size rule every DA screen fits (STYLE-CHECK). Client only.
 */
public final class Panel {
    private Panel() {}

    /** Largest window: GUI scale 3 on 1080p. */
    public static final int MAX_WIDTH = 320, MAX_HEIGHT = 240;
    /** Gap between the window edge and any content. */
    public static final int MARGIN = 4;

    /** The window: themed fill with a light top-left and dark bottom-right edge, like Brandon's shaded boxes. */
    public static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        box(g, x, y, w, h, Palette.BG.border(), Palette.BG.accentLight(), Palette.BG.accentDark(), Palette.BG.fill());
    }

    /** An inner box (lists, status box) in the {@code Palette.SubItem} colours. */
    public static void subBox(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        box(g, x, y, w, h, Palette.SubItem.accentDark(), Palette.SubItem.accentDark(), Palette.SubItem.accentLight(), Palette.SubItem.fill());
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int border, int light, int dark, int fill) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, dark);
        g.fill(x + 1, y + 1, x + w - 2, y + h - 2, light);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
    }
}
