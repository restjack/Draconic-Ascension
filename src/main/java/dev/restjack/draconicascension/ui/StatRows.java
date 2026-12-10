package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

/**
 * #212 (#196): a flat stats card (style guide 1b): one row per number, its name on the left in grey and its value on the
 * right, so the values line up in both fonts (no space-padded "In:  48k"). The value always shows whole; a name too long
 * for what is left trims. A row with no name is one line of text. Rows are 10 px apart, 4 px under the card's top.
 * Client only; place it and give it a tooltip.
 */
public final class StatRows extends GuiElement<StatRows> implements BackgroundRender {
    /** Pixels per row. */
    public static final int ROW = 10;

    /** One row: {@code label} (null or empty: none), {@code value}, its colour ({@code 0}: the window text colour). */
    public record Row(Component label, Component value, int colour) {}

    private final Supplier<List<Row>> rows;

    private StatRows(@NotNull GuiParent<?> parent, Supplier<List<Row>> rows) {
        super(parent);
        this.rows = rows;
    }

    public static StatRows create(GuiElement<?> parent, Supplier<List<Row>> rows) {
        return new StatRows(parent, rows);
    }

    /** A row in the window text colour. */
    public static Row row(Component label, Component value) {
        return new Row(label, value, 0);
    }

    /** A row whose value has its own colour (an accent: pass it through {@link ListColours#on}). */
    public static Row row(Component label, Component value, int colour) {
        return new Row(label, value, colour);
    }

    /** The card's height for {@code n} rows. */
    public static int height(int n) {
        return InfoHeight.stats(n);
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        draw(r, xMin(), yMin(), xSize(), ySize(), rows.get());
    }

    /**
     * Draws a stats card of {@code rows} at ({@code x}, {@code y}), {@code w} x {@code h}; rows past the bottom are left
     * out. #256: the Info window ({@link SidePanel#info}) draws its numbers with this, under its text, inside its scroll.
     */
    public static void draw(GuiRender r, double x, double y, double w, double h, List<Row> rows) {
        FlatButton.card(r, x, y, w, h);
        Font f = UiFont.current();
        int room = (int) w - 10;
        double ry = y + 4, bottom = y + h;
        for (Row row : rows) {
            if (ry + 8 > bottom) return;
            int colour = row.colour() == 0 ? FlatButton.text(true) : row.colour();
            String value = row.value() == null ? "" : row.value().getString();
            int vw = f.width(value);
            boolean named = row.label() != null && !row.label().getString().isEmpty();
            if (!named || vw > room - 14) r.drawString(Texts.trim(f, value, room), x + 5, ry, colour, false); // no room for a name
            else {
                int lr = room - vw - 6;
                if (lr > 8) r.drawString(Texts.trim(f, row.label().getString(), lr), x + 5, ry, ListColours.dim(), false);
                r.drawString(value, x + w - 5 - Math.min(vw, room), ry, colour, false);
            }
            ry += ROW;
        }
    }
}
