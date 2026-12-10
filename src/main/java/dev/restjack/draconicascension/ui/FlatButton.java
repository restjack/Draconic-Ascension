package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.gui.Font;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Flat buttons (Weave screens) (#187): a soft fill, 2 px rounded corners and a 1 px edge instead of Brandon's Core's raised
 * bevel; a bit lighter on hover, a bit darker while pressed. The label is drawn at full size in the screen's font
 * ({@link UiFont#current()}), centred, with an optional small {@link Glyph} in front ("Filter off" with a funnel).
 * {@link #tab} is a flat tab: only the open one gets a fill, and a coloured line under it. Client only.
 */
public final class FlatButton {
    private FlatButton() {}

    /** A small drawn icon in front of a label, about 7 x 7 px with its top left at (x, y). */
    public interface Glyph {
        void draw(GuiRender r, double x, double y, int colour);
    }

    /** The Glyph's width plus its gap to the text. */
    private static final int GLYPH_W = 10;

    public static GuiButton create(@NotNull GuiElement<?> parent, @Nullable Supplier<Component> label) {
        return create(parent, label, null);
    }

    public static GuiButton create(@NotNull GuiElement<?> parent, @Nullable Supplier<Component> label, @Nullable Glyph glyph) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new Face(b, label, glyph, null, null), b);
        return b;
    }

    /** An icon button (a 16 px sprite drawn at {@code iconSize}). */
    public static GuiButton icon(@NotNull GuiElement<?> parent, Supplier<Material> icon) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new Face(b, null, null, icon, null), b);
        return b;
    }

    /** A tab: open when the button's toggle state is on; {@code line} is the colour under the open tab. */
    public static GuiButton tab(@NotNull GuiElement<?> parent, Supplier<Component> label, IntSupplier line) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new Face(b, label, null, null, line), b);
        return b;
    }

    // ------------------------------------------------------------------ colours

    private static int edge() {
        return BCConfig.darkMode ? 0xFF5C6072 : 0xFF8E93AE;
    }

    private static int fill(boolean hover, boolean pressed) {
        if (BCConfig.darkMode) return pressed ? 0xFF2A2C36 : hover ? 0xFF474A5A : 0xFF3A3C4A;
        return pressed ? 0xFFD3D6E4 : hover ? 0xFFFAFBFE : 0xFFEBEDF4;
    }

    private static int text(boolean usable) {
        if (BCConfig.darkMode) return usable ? 0xFFE8E9F0 : 0xFF7C7F8E;
        return usable ? 0xFF2E3142 : 0xFFA4A7B6;
    }

    /** Toggle on (not a tab): the pill's picked colour. */
    private static final int ON = 0xFF5568C8, ON_HOVER = 0xFF6276D6;

    /** A rounded rect: 2 px corners (one cut pixel and a step), {@code edge} 1 px round a {@code fill}. */
    public static void rounded(GuiRender r, double x, double y, double w, double h, int fill, int edge) {
        r.rect(x + 2, y + 1, w - 4, h - 2, fill);
        r.rect(x + 1, y + 2, 1, h - 4, fill);
        r.rect(x + w - 2, y + 2, 1, h - 4, fill);
        if (edge == 0) return;
        r.rect(x + 2, y, w - 4, 1, edge);
        r.rect(x + 2, y + h - 1, w - 4, 1, edge);
        r.rect(x, y + 2, 1, h - 4, edge);
        r.rect(x + w - 1, y + 2, 1, h - 4, edge);
        r.rect(x + 1, y + 1, 1, 1, edge);
        r.rect(x + w - 2, y + 1, 1, 1, edge);
        r.rect(x + 1, y + h - 2, 1, 1, edge);
        r.rect(x + w - 2, y + h - 2, 1, 1, edge);
    }

    private static final class Face extends GuiElement<Face> implements BackgroundRender {
        private final GuiButton b;
        private final @Nullable Supplier<Component> label;
        private final @Nullable Glyph glyph;
        private final @Nullable Supplier<Material> icon;
        private final @Nullable IntSupplier line;

        Face(@NotNull GuiParent<?> parent, @Nullable Supplier<Component> label, @Nullable Glyph glyph, @Nullable Supplier<Material> icon,
             @Nullable IntSupplier line) {
            super(parent);
            this.b = (GuiButton) parent;
            this.label = label;
            this.glyph = glyph;
            this.icon = icon;
            this.line = line;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            boolean usable = !b.isDisabled(), hover = usable && b.isMouseOver(), pressed = usable && b.isPressed(), on = b.toggleState();
            int textCol = text(usable);
            if (line != null) { // a tab: a fill only when open or pointed at, a coloured line under the open one
                if (on) {
                    rounded(r, x, y, w, h, fill(false, false), edge());
                    r.rect(x + 2, y + h - 3, w - 4, 2, line.getAsInt());
                } else if (hover) rounded(r, x, y, w, h, BCConfig.darkMode ? 0x40FFFFFF : 0x50FFFFFF, 0);
                if (!on && usable) textCol = BCConfig.darkMode ? 0xFFB8BAC6 : 0xFF4A4E62;
            } else if (on) {
                rounded(r, x, y, w, h, hover ? ON_HOVER : ON, 0xFF3F50A8);
                textCol = 0xFFFFFFFF;
            } else rounded(r, x, y, w, h, fill(hover, pressed), edge());

            if (icon != null) {
                double s = Math.min(w, h) - 4;
                r.texRect(icon.get(), x + (w - s) / 2, y + (h - s) / 2, s, s, usable ? 0xFFFFFFFF : 0x80FFFFFF);
                return;
            }
            if (label == null) return;
            Font f = UiFont.current();
            Component c = label.get();
            int room = (int) w - 6 - (glyph != null ? GLYPH_W : 0);
            double tw = Math.min(room, f.width(c));
            double total = tw + (glyph != null ? GLYPH_W : 0), tx = x + (w - total) / 2.0, ty = y + (h - 8) / 2.0 - (line != null ? 1 : 0);
            if (glyph != null) {
                glyph.draw(r, tx, ty, textCol);
                tx += GLYPH_W;
            }
            if (f.width(c) > room) r.drawString(Texts.trim(f, c.getString(), room), tx, ty, textCol, false);
            else r.drawString(c, tx, ty, textCol, false); // keeps the label's own colours ("1 on" in green)
        }
    }

    // ------------------------------------------------------------------ glyphs (own pixel art, drawn with rects)

    /** A funnel (Filter). */
    public static final Glyph FUNNEL = (r, x, y, c) -> {
        r.rect(x, y + 1, 7, 1, c);
        r.rect(x + 1, y + 2, 5, 1, c);
        r.rect(x + 2, y + 3, 3, 1, c);
        r.rect(x + 3, y + 4, 1, 3, c);
    };

    /** A gauge: an arc and a needle (Speed). */
    public static final Glyph GAUGE = (r, x, y, c) -> {
        r.rect(x + 2, y + 1, 3, 1, c);
        r.rect(x + 1, y + 2, 1, 1, c);
        r.rect(x + 5, y + 2, 1, 1, c);
        r.rect(x, y + 3, 1, 3, c);
        r.rect(x + 6, y + 3, 1, 3, c);
        r.rect(x + 3, y + 4, 1, 2, c);
        r.rect(x + 4, y + 3, 1, 1, c);
    };

    /** Three dots (More). */
    public static final Glyph DOTS = (r, x, y, c) -> {
        r.rect(x, y + 4, 1.5, 1.5, c);
        r.rect(x + 2.75, y + 4, 1.5, 1.5, c);
        r.rect(x + 5.5, y + 4, 1.5, 1.5, c);
    };
}
