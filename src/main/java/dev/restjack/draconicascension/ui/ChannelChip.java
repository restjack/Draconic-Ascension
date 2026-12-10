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
 * Out (out of it) (#187). The arrow is black on a light colour and white on a dark one. Hover: a white edge (#202). A click runs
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
        // #202: a rounded swatch with a darker edge (white under the mouse) and a sharp HD arrow
        FlatButton.rounded(r, xMin(), yMin(), xSize(), ySize(), 0xFF000000 | c, isMouseOver() ? 0xFFFFFFFF : FlatButton.darker(0xFF000000 | c));
        r.rect(xMin() + 2, yMin() + 1, xSize() - 4, 1, 0x40FFFFFF);
        (in.getAsBoolean() ? FlatButton.ARROW_DOWN : FlatButton.ARROW_UP)
                .draw(r, Math.round(xMin() + (xSize() - 8) / 2.0), Math.round(yMin() + (ySize() - 8) / 2.0), SidesScene.ink(c));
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
