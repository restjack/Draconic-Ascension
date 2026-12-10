package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modulargui.GuiEntityFilter;
import com.brandon3055.brandonscore.lib.entityfilter.FilterType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Brandon's Core's entity filter ({@link GuiEntityFilter}, the Mob Grinder's) in the flat look (#213, style guide 1b;
 * audit findings #208 / #209): rounded node boxes in the list colours of the theme (it stayed dark grey on the light
 * theme), plain text buttons in the window's text colour (no "[ ]" brackets, no underlined "Match All"), the flat scroll
 * bar, flat text fields whose valid / unknown mob ids are green / red made readable on both themes (the lime
 * "minecraft:creeper"), a flat "..." picker button, and the "+" moved clear of the bin. Brandon's Core builds the nodes
 * again on every change, so a hidden helper restyles new parts each tick. Use {@link #skin} on a new filter. Client only.
 */
public final class FlatEntityFilter {
    private FlatEntityFilter() {}

    /** Valid / unknown id colours before {@link ListColours#on}. */
    private static final int GOOD = 0xFF55E055, BAD = 0xFFFF5555;

    /** Gives {@code filter} the flat look and lays it out again; returns it. */
    public static GuiEntityFilter skin(GuiEntityFilter filter) {
        filter.setNodeBgBuilder(node -> new NodeBack(node, node instanceof GuiEntityFilter.GroupNode))
                .setTextBtnBuilder(b -> new PlainText(b).setAlignment(Align.LEFT).setShadow(false)
                        .setTextColour(() -> b.isMouseOver() ? ListColours.on(ListColours.VALUE) : FlatButton.text(true)))
                .setTitleTextColour(() -> FlatButton.text(true))
                .setScrollBarCustomizer(slider -> Constraints.bind(new GuiRectangle(slider).fill(FlatButton::edge), slider.getSlider()))
                .initFilter();
        new Restyler(filter);
        return filter;
    }

    /** A text button's label: the words without brackets or underline, in the colour the builder gives. */
    private static final class PlainText extends GuiText {
        PlainText(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public Component getText() {
            Component c = super.getText();
            return c == null ? null : Component.literal(TextTrim.unbracket(c.getString()));
        }
    }

    /** A node's box: group nodes in the list box colours, filter nodes on the lighter card. */
    private static final class NodeBack extends GuiElement<NodeBack> implements BackgroundRender {
        private final boolean group;

        NodeBack(@NotNull GuiParent<?> parent, boolean group) {
            super(parent);
            this.group = group;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.rounded(r, xMin(), yMin(), xSize(), ySize(), group ? ListColours.bg() : FlatButton.cardFill(), ListColours.edge());
        }
    }

    /** #290: a text field's flat box, drawn before the field it holds (so under the value and the hint). */
    private static final class FieldPlate extends GuiElement<FieldPlate> implements BackgroundRender {
        private final GuiTextField field;

        FieldPlate(@NotNull GuiParent<?> parent, GuiTextField field) {
            super(parent);
            this.field = field;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.fieldBox(r, xMin(), yMin(), xSize(), ySize(), field.isFocused(), isMouseOver()); // the shared flat field box
        }
    }

    /** Restyles the parts Brandon's Core makes with fixed colours, once each, as they appear. */
    private static final class Restyler extends GuiElement<Restyler> {
        private final GuiEntityFilter filter;
        private final Set<GuiElement<?>> done = Collections.newSetFromMap(new IdentityHashMap<>());

        Restyler(GuiEntityFilter filter) {
            super(filter);
            this.filter = filter;
            Constraints.bind(this, filter);
        }

        @Override
        public void tick(double mouseX, double mouseY) {
            super.tick(mouseX, mouseY);
            walk(filter);
        }

        private void walk(GuiElement<?> e) {
            for (GuiElement<?> c : new ArrayList<>(e.getChildren())) {
                if (c == this) continue;
                if (done.add(c)) style(c);
                walk(c);
            }
        }

        private void style(GuiElement<?> c) {
            if (c instanceof GuiTextField f) {
                FilterType type = typeOf(f);
                f.setTextColor(() -> fieldColour(f, type));
                f.setSuggestionColour(ListColours::dim).setSuggestionShadow(false); // #235
                // #290: Brandon's Core's back is the field's child, so it draws after the field: see-through there, but our
                // solid box covered the typed id and the grey hint (only a smooth-font descender showed under it, the
                // "stray dot"). The box is now a plate that holds the field, so it draws first (as FlatButton.flatten, #229).
                for (GuiElement<?> back : f.getChildren())
                    if (back instanceof GuiRectangle rect) rect.fill(() -> 0).border(() -> 0);
                if (f.getParent() instanceof GuiElement<?> holder) {
                    FieldPlate plate = new FieldPlate(holder, f);
                    Constraints.bind(plate, f, 0, -1, 0, 0);
                    plate.adoptChild(f);
                    done.add(plate);
                }
            } else if (c instanceof GuiButton b && b.getLabel() != null && "...".equals(b.getLabel().getText().getString())) {
                for (GuiElement<?> back : b.getChildren())
                    if (back instanceof GuiRectangle rect) rect.fill(() -> FlatButton.fill(b.isMouseOver(), b.isPressed())).border(FlatButton::edge);
                b.getLabel().setTextColour(() -> FlatButton.text(true));
            } else if (c instanceof GuiEntityFilter.GroupNode g) {
                // #208: the "+" sat 1 px from the bin; its "Match All" button sits left of it and moves with it
                List<GuiButton> icons = new ArrayList<>();
                for (GuiElement<?> k : g.getChildren()) if (k instanceof GuiButton b && b.getLabel() == null) icons.add(b);
                if (icons.size() >= 2) Constraints.placeInside(icons.get(1), g, Constraints.LayoutPos.TOP_RIGHT, -15, 1);
            }
        }

        private static FilterType typeOf(GuiElement<?> e) {
            for (Object p = e.getParent(); p instanceof GuiElement<?> pe; p = pe.getParent())
                if (pe instanceof GuiEntityFilter.FilterNode<?> n) return n.getNode().getType();
            return null;
        }

        /** Green for a known mob id, red for an unknown one (the entity type field); else the field's text colour. */
        private static int fieldColour(GuiTextField f, FilterType type) {
            String v = f.getValue();
            if (type != FilterType.ENTITY_TYPE || v == null || v.isEmpty()) return FlatButton.text(true);
            Identifier id = Identifier.tryParse(v);
            return ListColours.on(id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? GOOD : BAD);
        }
    }
}
