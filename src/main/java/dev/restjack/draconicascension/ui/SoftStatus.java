package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

/**
 * #210 (#196): the soft status box (style guide 1b, {@link StatusBox#soft}) for screens that are not a {@code GadgetView}
 * (Rift Crystal, Rift Charger, charging page, Rift Tank). Line 1 is the state (its colour tints the box), line 2 the
 * counts; a line 1 too long for one row wraps onto row 2 and line 2 then shows in the tooltip only. Text 6 px in, full
 * size. The caller places it (24 px high for two lines, 14 for one) and sets its tooltip.
 */
public final class SoftStatus extends GuiElement<SoftStatus> implements BackgroundRender {
    private final Supplier<Component> top, second;

    private SoftStatus(@NotNull GuiParent<?> parent, Supplier<Component> top, Supplier<Component> second) {
        super(parent);
        this.top = top;
        this.second = second;
    }

    /** A box whose rows are {@code top} (the state) and {@code second} (null or empty: one row). */
    public static SoftStatus create(GuiElement<?> parent, Supplier<Component> top, Supplier<Component> second) {
        return new SoftStatus(parent, top, second == null ? Component::empty : second);
    }

    /** The tint for a state line: its own colour (0xRRGGBB), -1 for none. */
    public static int tint(Component line) {
        TextColor c = line.getStyle().getColor();
        if (c == null && !line.getSiblings().isEmpty()) c = line.getSiblings().get(0).getStyle().getColor();
        return c == null ? -1 : c.getValue();
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        Component t = top.get();
        StatusBox.soft(r, xMin(), yMin(), xSize(), ySize(), tint(t));
        int colour = Palette.SubItem.text(), w = (int) xSize() - 9;
        double x = xMin() + 6;
        boolean two = ySize() >= StatusBox.TWO_LINES;
        double y = yMin() + (two ? 3 : (ySize() - 8) / 2.0);
        List<FormattedCharSequence> lines = r.font().split(t, w);
        if (lines.isEmpty()) return;
        if (!two || lines.size() == 1) {
            r.drawString(lines.size() == 1 ? lines.get(0) : Texts.trim(r.font(), t, w).getVisualOrderText(), x, y, colour, false);
            if (two) r.drawString(Texts.trim(r.font(), second.get(), w), x, y + 10, colour, false);
            return;
        }
        r.drawString(lines.get(0), x, y, colour, false);
        r.drawString(lines.get(1), x, y + 10, colour, false);
    }
}
