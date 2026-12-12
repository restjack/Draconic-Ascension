package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * A clickable list row in the flat look (#213, style guide 1b "Lists"): the picked row lavender with the green bar on its
 * left, hover a light grey, nothing else. The text is drawn in the row's colour (the list text, the picked text, or the
 * list grey when the row can't be picked), so a locked row still reads on both themes (#209). Rows of a pick list (the
 * Sensor's watches); place it inside a {@link FlatButton#box}. Client only.
 * <p>
 * #433: an optional short note on the right in the list grey (why a row can't be picked, in the drop-down picker
 * {@link DropPicker}); the label is trimmed to leave room for it.
 */
public final class FlatRow {
    private FlatRow() {}

    /** A row reading {@code label}; {@code picked}: the lavender fill; {@code usable} false: grey text (still clickable, to say why). */
    public static GuiButton create(@NotNull GuiElement<?> parent, Supplier<Component> label, Supplier<Boolean> picked, Supplier<Boolean> usable) {
        return create(parent, label, picked, usable, null);
    }

    /** #433: as {@link #create}, with {@code note} (may give null or empty: none) on the right of the row. */
    public static GuiButton create(@NotNull GuiElement<?> parent, Supplier<Component> label, Supplier<Boolean> picked, Supplier<Boolean> usable,
                                   @Nullable Supplier<Component> note) {
        return create(parent, label, picked, usable, note, false);
    }

    /** #465: as {@link #create}; {@code litNote}: a usable row's note in the row's text colour, not grey ({@link ListColours#note}). */
    public static GuiButton create(@NotNull GuiElement<?> parent, Supplier<Component> label, Supplier<Boolean> picked, Supplier<Boolean> usable,
                                   @Nullable Supplier<Component> note, boolean litNote) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new Face(b, label, picked, usable, note, litNote), b);
        return b;
    }

    private static final class Face extends GuiElement<Face> implements BackgroundRender {
        private final GuiButton b;
        private final Supplier<Component> label;
        private final Supplier<Boolean> picked, usable;
        private final @Nullable Supplier<Component> note;
        private final boolean litNote;

        Face(@NotNull GuiParent<?> parent, Supplier<Component> label, Supplier<Boolean> picked, Supplier<Boolean> usable,
             @Nullable Supplier<Component> note, boolean litNote) {
            super(parent);
            this.b = (GuiButton) parent;
            this.label = label;
            this.picked = picked;
            this.usable = usable;
            this.note = note;
            this.litNote = litNote;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            boolean on = picked.get(), can = usable.get();
            int colour;
            if (on) {
                r.rect(x, y, w, h, ListColours.picked());
                r.rect(x, y + 1, 2, h - 2, ListColours.pickedBar());
                colour = ListColours.pickedText();
            } else {
                if (b.isMouseOver()) r.rect(x, y, w, h, ListColours.hover());
                colour = can ? ListColours.text() : ListColours.dim();
            }
            Font f = r.font();
            String text = label.get().getString();
            int room = (int) w - 10;
            Component n = note == null ? null : note.get();
            String ns = n == null ? "" : n.getString();
            if (!ns.isEmpty()) {
                int nw = f.width(ns);
                r.drawString(ns, x + w - 4 - nw, y + (h - 8) / 2.0, on ? colour : ListColours.note(can, litNote), false);
                room -= nw + 6;
            }
            r.drawString(f.width(text) > room ? Texts.trim(f, text, room) : text, x + 6, y + (h - 8) / 2.0, colour, false);
        }
    }
}
