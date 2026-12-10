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
 * counts; a line 1 too long for one row wraps onto row 2 and line 2 then shows in the tooltip only. Text
 * {@link StatusBox#SOFT_TEXT_X} in, full
 * size. The caller places it (24 px high for two lines, 14 for one) and sets its tooltip.
 * <p>
 * #213: a box taller than two lines (34 px: three, 44: four) lets line 1 wrap onto more rows, with line 2 on the row after
 * it while there is room; a line 1 that still does not fit ends in "..." (the caller's tooltip shows it whole). #207: a
 * line 2 too long for its row wraps onto the rows line 1 left free.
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
        int tint = tint(t);
        StatusBox.soft(r, xMin(), yMin(), xSize(), ySize(), tint);
        t = StatusBox.softText(t, tint); // #283: state colours read on the tinted fill
        int colour = Palette.SubItem.text(), w = StatusBox.softTextW(xSize());
        double x = xMin() + StatusBox.SOFT_TEXT_X;
        int rows = (int) ((ySize() - 4) / 10);
        if (rows > 2) {
            drawRows(r, t, tint, rows, colour, w, x);
            return;
        }
        boolean two = ySize() >= StatusBox.TWO_LINES;
        double y = yMin() + (two ? 3 : (ySize() - 8) / 2.0);
        List<FormattedCharSequence> lines = r.font().split(t, w);
        if (lines.isEmpty()) return;
        if (!two || lines.size() == 1) {
            r.drawString(lines.size() == 1 ? lines.get(0) : Texts.trim(r.font(), t, w).getVisualOrderText(), x, y, colour, false);
            if (two) r.drawString(Texts.trim(r.font(), StatusBox.softText(second.get(), tint), w), x, y + 10, colour, false);
            return;
        }
        r.drawString(lines.get(0), x, y, colour, false);
        r.drawString(lines.get(1), x, y + 10, colour, false);
    }

    /** #213: {@code rows} rows: line 1 wrapped, then line 2 if a row is left; the last row of a longer line 1 trimmed. */
    private void drawRows(GuiRender r, Component t, int tint, int rows, int colour, int w, double x) {
        List<FormattedCharSequence> lines = r.font().split(t, w);
        Component sec = StatusBox.softText(second.get(), tint);
        boolean hasSecond = !sec.getString().isEmpty();
        double y = yMin() + 3;
        if (lines.size() <= rows - (hasSecond ? 1 : 0)) {
            for (FormattedCharSequence l : lines) {
                r.drawString(l, x, y, colour, false);
                y += 10;
            }
            if (!hasSecond) return;
            // #207: line 2 wraps onto the rows line 1 left free ("2 of 4 left · Speed 4x, energy 16x" on the Fusion
            // Conductor); when it needs more rows than are left, it stays one row ending in "..." as before
            List<FormattedCharSequence> more = r.font().split(sec, w);
            int left = rows - lines.size();
            if (more.size() > 1 && more.size() <= left) {
                for (FormattedCharSequence l : more) {
                    r.drawString(l, x, y, colour, false);
                    y += 10;
                }
            } else r.drawString(Texts.trim(r.font(), sec, w), x, y, colour, false);
            return;
        }
        for (int i = 0; i < rows - 1; i++) r.drawString(lines.get(i), x, y + 10 * i, colour, false);
        StringBuilder rest = new StringBuilder();
        for (int i = rows - 1; i < lines.size(); i++) {
            lines.get(i).accept((idx, style, cp) -> {
                rest.appendCodePoint(cp);
                return true;
            });
            rest.append(' ');
        }
        r.drawString(Texts.trim(r.font(), rest.toString().strip(), w), x, y + 10 * (rows - 1), tint < 0 ? colour : StatusBox.softColour(tint, tint), false);
    }
}
