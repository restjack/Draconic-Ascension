package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import org.jetbrains.annotations.NotNull;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

/**
 * A thin progress bar in the flat look (#213, style guide 1b): the sunken {@link FlatButton#track} with a rounded fill in
 * {@code colour} for {@code fraction} (0 to 1; below 0: hidden). The Fusion Conductor's craft progress under its status
 * box. Place it (3 to 5 px high). Client only.
 */
public final class FlatBar extends GuiElement<FlatBar> implements BackgroundRender {
    private final DoubleSupplier fraction;
    private final IntSupplier colour;

    private FlatBar(@NotNull GuiParent<?> parent, DoubleSupplier fraction, IntSupplier colour) {
        super(parent);
        this.fraction = fraction;
        this.colour = colour;
    }

    /** A bar showing {@code fraction} (0 to 1, below 0: nothing drawn) in {@code colour} (ARGB). */
    public static FlatBar create(GuiElement<?> parent, DoubleSupplier fraction, IntSupplier colour) {
        return new FlatBar(parent, fraction, colour);
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        double f = fraction.getAsDouble();
        if (f < 0) return;
        double x = xMin(), y = yMin(), w = xSize(), h = ySize();
        FlatButton.track(r, x, y, w, h);
        double fw = Math.round((w - 2) * Math.min(1, f));
        if (fw >= 1) r.rect(x + 1, y + 1, fw, h - 2, colour.getAsInt());
    }
}
