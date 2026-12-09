package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A channel colour chip: a box in the colour with an arrow, pointing down for In (into the network) or up for
 * Out (out of it) (#187). The arrow is black on a light colour and white on a dark one. Hover: a white frame. A click runs
 * the chip's action (a Weave side opens its colour strip). Client only, Brandon's Core.
 */
public final class ChannelChip extends GuiElement<ChannelChip> implements BackgroundRender {
    private final IntSupplier rgb;
    private final BooleanSupplier in;
    private final Runnable click;

    /** {@code rgb}: the colour (RGB); {@code in}: the arrow points down (In) or up (Out). */
    public ChannelChip(@NotNull GuiParent<?> parent, IntSupplier rgb, BooleanSupplier in, Runnable click, Supplier<List<Component>> tip) {
        super(parent);
        this.rgb = rgb;
        this.in = in;
        this.click = click;
        setTooltip(tip);
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        int c = rgb.getAsInt() & 0xFFFFFF;
        r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, 0xFF000000 | c, 0xFF000000);
        r.rect(xMin() + 1, yMin() + 1, xSize() - 2, 1, 0x50FFFFFF);
        arrow(r, xMin() + xSize() / 2.0, yMin() + ySize() / 2.0, in.getAsBoolean(), SidesScene.ink(c));
        if (isMouseOver()) r.borderRect(xMin() - 1, yMin() - 1, xSize() + 2, ySize() + 2, 1, 0, 0xFFFFFFFF);
    }

    /** A 7 px wide arrow centred at (cx, cy): down for In, up for Out. */
    public static void arrow(GuiRender r, double cx, double cy, boolean down, int col) {
        double x = Math.round(cx) - 3.5, y = Math.round(cy) - 3;
        // shaft 1 wide, head a 7-wide triangle
        r.rect(x + 3, down ? y : y + 3, 1, 3, col);
        for (int k = 0; k < 4; k++) {
            double ry = down ? y + 3 + k : y + 3 - k;
            r.rect(x + k, ry, 7 - 2 * k, 1, col);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver() || button != 0) return false;
        click.run();
        UiSounds.Client.click();
        return true;
    }
}
