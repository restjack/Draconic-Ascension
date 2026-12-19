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

    /** The size a {@link #hd} glyph is drawn at. */
    private static final int GLYPH_SIZE = 8;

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

    /** As {@link #create}, with a small caret after the label: the button opens a list (Speed). */
    public static GuiButton menu(@NotNull GuiElement<?> parent, Supplier<Component> label, @Nullable Glyph glyph) {
        GuiButton b = new GuiButton(parent);
        Face face = new Face(b, label, glyph, null, null);
        face.caret = true;
        Constraints.bind(face, b);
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

    /** The flat edge colour (buttons, frames, fields). */
    public static int edge() {
        return BCConfig.darkMode ? 0xFF5C6072 : 0xFF8E93AE;
    }

    /** A flat button's fill. */
    public static int fill(boolean hover, boolean pressed) {
        if (BCConfig.darkMode) return pressed ? 0xFF2A2C36 : hover ? 0xFF474A5A : 0xFF3A3C4A;
        return pressed ? 0xFFD3D6E4 : hover ? 0xFFFAFBFE : 0xFFEBEDF4;
    }

    /** Text on a flat window or button; {@code usable} false: greyed. */
    public static int text(boolean usable) {
        if (BCConfig.darkMode) return usable ? 0xFFE8E9F0 : 0xFF7C7F8E;
        return usable ? 0xFF2E3142 : 0xFFA4A7B6;
    }

    /** Toggle on (not a tab): the pill's picked colour. */
    public static final int ON = 0xFF5568C8, ON_HOVER = 0xFF6276D6, ON_EDGE = 0xFF3F50A8;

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
        private boolean caret;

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
                Material m = icon.get();
                // #234: a white glyph sprite takes the text colour (white on light buttons was near invisible)
                int tint = m.texture() != null && GlyphSprites.isGlyph(m.texture().getPath()) ? textCol : usable ? 0xFFFFFFFF : 0x80FFFFFF;
                r.texRect(m, x + (w - s) / 2, y + (h - s) / 2, s, s, tint);
                return;
            }
            if (label == null) { // #244: a glyph alone (the Grinder's filter resize arrow), centred
                if (glyph != null) glyph.draw(r, Math.round(x + (w - GLYPH_SIZE) / 2.0), Math.round(y + (h - GLYPH_SIZE) / 2.0), textCol);
                return;
            }
            Font f = UiFont.current();
            Component c = label.get();
            int extra = (glyph != null ? GLYPH_W : 0) + (caret ? GLYPH_W - 1 : 0);
            int room = (int) w - 6 - extra;
            double tw = Math.min(room, f.width(c));
            double total = tw + extra, tx = x + (w - total) / 2.0, ty = y + (h - 8) / 2.0 - (line != null ? 1 : 0);
            if (glyph != null) {
                glyph.draw(r, tx, ty, textCol);
                tx += GLYPH_W;
            }
            if (f.width(c) > room) r.drawString(Texts.trim(f, c.getString(), room), tx, ty, textCol, false);
            else r.drawString(c, tx, ty, textCol, false); // keeps the label's own colours ("1 on" in green)
            if (caret) CARET.draw(r, tx + tw + 1, ty, textCol);
        }
    }

    // ------------------------------------------------------------------ glyphs (#195: HD sprites, tinted to the text colour)

    /** A glyph from {@code textures/gui/ui/hd/<name>.png} (16 px, drawn at 8: sharp at GUI scale 2), tinted. */
    public static Glyph hd(String name) {
        return (r, x, y, c) -> r.texRect(hdSprite(name), x, y, GLYPH_SIZE, GLYPH_SIZE, c);
    }

    /** An HD sprite ({@code tools/make_hd_icons.py}). */
    public static Material hdSprite(String name) {
        return dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient.TEX.get("ui/hd/" + name);
    }

    public static final Glyph FUNNEL = hd("funnel"), GAUGE = hd("gauge"), DOTS = hd("dots"), CARET = hd("caret"),
            ARROW_DOWN = hd("arrow_down"), ARROW_UP = hd("arrow_up");

    /** #569: glyphs for controls that were text characters (page arrows, the search box, rename), from {@code tools/make_hd_sprites.py}. */
    public static final Glyph ARROW_LEFT = hd("arrow_left"), ARROW_RIGHT = hd("arrow_right"), SEARCH = hd("search"),
            PENCIL = hd("pencil");

    /** #569: the Fusion Conductor's input-to-output arrow (32 px, drawn at 16). */
    public static final String FLOW_ARROW = "flow_arrow";

    /**
     * #569: a colour key drawn by hand (a legend's mark, was a "■" character): the {@link #swatch} look, {@code s} px,
     * in {@code rgb} (RGB).
     */
    public static void swatchBox(GuiRender r, double x, double y, double s, int rgb) {
        int c = 0xFF000000 | rgb;
        rounded(r, x, y, s, s, c, darker(c));
        r.rect(x + 2, y + 1, s - 4, 1, 0x40FFFFFF);
    }

    // ------------------------------------------------------------------ more flat parts (#197, #199, #200)

    /** A colour swatch button: a rounded box in {@code rgb} (RGB), a white edge on hover. */
    public static GuiButton swatch(@NotNull GuiElement<?> parent, IntSupplier rgb) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new Swatch(b, rgb), b);
        return b;
    }

    /** #196: the HD close cross drawn by hand ({@code s} px, tinted), for small remove buttons on chips. */
    public static void cross(GuiRender r, double x, double y, double s, int colour) {
        r.texRect(hdSprite(CLOSE), x, y, s, s, colour);
    }

    private static final String CLOSE = "close";

    /** The close X of a flat window: a centred HD cross, a soft red fill on hover. */
    public static GuiButton close(@NotNull GuiElement<?> parent) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new CloseFace(b), b);
        return b;
    }

    /** A flat window: soft rounded panel, 1 px edge, a faint line under the {@code title}-px title band. */
    public static void frame(GuiRender r, double x, double y, double w, double h, int title) {
        boolean dark = BCConfig.darkMode;
        r.rect(x + 1, y + 2, w, h, 0x30000000); // soft shadow
        rounded(r, x, y, w, h, dark ? 0xFF2C2E38 : 0xFFE4E6EE, dark ? 0xFF5C6072 : 0xFF8E93AE);
        r.rect(x + 2, y + 1, w - 4, title - 1, dark ? 0xFF353844 : 0xFFF2F3F8);
        r.rect(x + 1, y + title, w - 2, 1, dark ? 0xFF474A5A : 0xFFC9CCDA);
    }

    /** A flat window with no title band (#196: screens drawn by hand, the Rift Vault): soft shadow, rounded panel, 1 px edge. */
    public static void panel(GuiRender r, double x, double y, double w, double h) {
        r.rect(x + 1, y + 2, w, h, 0x30000000);
        rounded(r, x, y, w, h, panelFill(), edge());
    }

    /** A flat window's fill. */
    public static int panelFill() {
        return BCConfig.darkMode ? 0xFF2C2E38 : 0xFFE4E6EE;
    }

    /** A card or band inside a flat window (the title band's colour): a little lighter than the window. */
    public static int cardFill() {
        return BCConfig.darkMode ? 0xFF353844 : 0xFFF2F3F8;
    }

    /** #212: a card inside a flat window (a group of controls, a stats box): the card fill, rounded, a faint edge. */
    public static void card(GuiRender r, double x, double y, double w, double h) {
        rounded(r, x, y, w, h, cardFill(), divider());
    }

    /**
     * #212: a card with its heading on its top row (the bevelled screens' "fieldset" boxes): the heading 6 px in and 3 px
     * down in the window text colour, trimmed to the card; the content starts 12 px under the card's top.
     */
    public static void card(GuiRender r, double x, double y, double w, double h, String title) {
        card(r, x, y, w, h);
        if (title == null || title.isEmpty()) return;
        Font f = UiFont.current();
        r.drawString(Texts.trim(f, title, (int) w - 12), x + 6, y + 3, text(true), false);
    }

    /**
     * #196: a flat button drawn by hand (screens that lay out their own controls while they draw, the Rift Vault). The same
     * face as {@link #create}: fill, 2 px rounded corners, 1 px edge; {@code on}: the picked blue. Returns the text colour.
     */
    public static int face(GuiRender r, double x, double y, double w, double h, boolean hover, boolean on, boolean usable) {
        if (on) {
            rounded(r, x, y, w, h, hover && usable ? ON_HOVER : ON, ON_EDGE);
            return 0xFFFFFFFF;
        }
        rounded(r, x, y, w, h, fill(hover && usable, false), edge());
        return text(usable);
    }

    /** #196: a flat text field's box drawn by hand (the same look as {@link #field}). */
    public static void fieldBox(GuiRender r, double x, double y, double w, double h, boolean focus, boolean hover) {
        boolean dark = BCConfig.darkMode;
        int edge = focus ? ON : hover ? (dark ? 0xFF7C8096 : 0xFF6E7390) : edge();
        rounded(r, x, y, w, h, dark ? 0xFF22242C : 0xFFFAFBFE, edge);
    }

    /** #196: an item slot, 18 x 18 with its top left at (x, y): a soft sunken square, rounded, no bevel. */
    public static void slot(GuiRender r, double x, double y) {
        boolean dark = BCConfig.darkMode;
        rounded(r, x, y, 18, 18, dark ? 0xFF22242C : 0xFFD3D6E2, dark ? 0xFF484B5A : 0xFFAEB2C6);
    }

    /**
     * #196: an on / off switch, {@link #SWITCH_W} x {@link #SWITCH_H}: on is the picked blue with the knob on the right,
     * off the button fill with the knob on the left. Same in both themes but the off fill.
     */
    public static void switchBox(GuiRender r, double x, double y, boolean on, boolean hover) {
        if (on) rounded(r, x, y, SWITCH_W, SWITCH_H, hover ? ON_HOVER : ON, ON_EDGE);
        else rounded(r, x, y, SWITCH_W, SWITCH_H, fill(hover, false), edge());
        rounded(r, on ? x + SWITCH_W - 9 : x + 2, y + 2, 7, SWITCH_H - 4, on ? 0xFFFFFFFF : BCConfig.darkMode ? 0xFF7C7F8E : 0xFFA4A7B6, 0);
    }

    public static final int SWITCH_W = 20, SWITCH_H = 10;

    /** #196: a level bar's sunken track (fill bars): the list box colours, rounded. */
    public static void track(GuiRender r, double x, double y, double w, double h) {
        rounded(r, x, y, w, h, ListColours.bg(), ListColours.edge());
    }

    /**
     * #196: a flat scroll bar (style guide 1b "Lists"): a 2 px rounded bar in the edge colour, no track; it can be
     * dragged as Brandon's Core's {@code vanillaScrollBar}, which it replaces. Place {@code container}. #253: not drawn
     * while the content fits.
     */
    public static Bar scrollBar(@NotNull GuiElement<?> parent, com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis axis) {
        GuiElement<?> box = new GuiElement<>(parent);
        var slider = new com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider(box, axis);
        Constraints.bind(slider, box);
        slider.installSlider(new BarFace(slider, axis)).bindSliderLength().bindSliderWidth();
        return new Bar(box, slider);
    }

    public record Bar(GuiElement<?> container, com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider slider) {}

    private static final class BarFace extends GuiElement<BarFace> implements BackgroundRender {
        private final com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider track;
        private final boolean tall;

        BarFace(com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider track, com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis axis) {
            super(track);
            this.track = track;
            this.tall = axis == com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis.Y;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            // #253: no bar when the content fits (the slider fills its track); it read as a stray divider
            if (tall ? ScrollMark.fits(ySize(), track.ySize()) : ScrollMark.fits(xSize(), track.xSize())) return;
            boolean over = isMouseOver();
            int c = over ? (BCConfig.darkMode ? 0xFFB8BAC6 : 0xFF4A4E62) : edge();
            double t = over ? 3 : 2;
            if (tall) rounded(r, xMax() - t - 1, yMin(), t, ySize(), c, 0);
            else rounded(r, xMin(), yMax() - t - 1, xSize(), t, c, 0);
        }
    }

    /** #235: a text field's grey hint (placeholder), drawn without a shadow. */
    public static int hint() {
        return BCConfig.darkMode ? 0xFF7C7F8E : 0xFF9A9EB0;
    }

    /** A thin divider line (Settings sections). */
    public static int divider() {
        return BCConfig.darkMode ? 0xFF474A5A : 0xFFC9CCDA;
    }

    /**
     * A light text field (#200): rounded, soft edge, a blue edge while typing, {@code hint} in grey when empty. Same
     * record as Brandon's Core's {@code createTextField}; place its container.
     * <p>
     * #233: built with {@link #flatten}, so the back plate sits inside the container: hiding the container
     * ({@code setEnabled}) hides the plate too. The plate was a sibling in {@code parent} and stayed on screen.
     */
    public static com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField.TextField field(
            com.brandon3055.brandonscore.client.gui.GuiToolkit tk, @NotNull GuiElement<?> parent, @Nullable Supplier<Component> hint) {
        var tf = flatten(tk.createTextField(parent));
        if (hint != null) tf.field().setSuggestion(hint);
        return tf;
    }

    /**
     * #210: gives a text field made elsewhere (a {@link NumberBox}, Brandon's Core's {@code createTextField}) the flat
     * field look of {@link #field}. Returns the same record.
     * <p>
     * #229: the back plate takes the field as its child, so it always draws first (a parent draws before its
     * children). Brandon's Core queues a new child and applies {@code sendChildToBackground} before it adds the queue,
     * so moving a just-made plate to the back did nothing and the plate covered the value.
     * <p>
     * #278: the value is drawn in {@link #text} with no shadow in both themes, like {@code createTextField}'s fields.
     * A field from {@code GuiTextField.create} (the Core Monitor's number boxes) has Brandon's Core's shadow on, and
     * the dark shadow under dark text on the light box made the value look bold and smeared.
     */
    public static com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField.TextField flatten(
            com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField.TextField tf) {
        FieldBack back = new FieldBack(tf.container());
        tf.container().rectangle(() -> 0, () -> 0);
        Constraints.bind(back, tf.container());
        back.adoptChild(tf.field()); // #229: the plate holds the field, so the value draws on top
        back.field = tf.field();
        tf.field().setTextColor(() -> text(true));
        tf.field().setShadow(false); // #278: the value too; GuiTextField.create keeps BC's shadow, which smeared it on the light box
        tf.field().setSuggestionColour(FlatButton::hint).setSuggestionShadow(false); // #235: a soft grey hint, no shadow
        return tf;
    }

    /**
     * #283: a new flat text field on {@code parent}: Brandon's Core's {@code GuiTextField.create}, then {@link #flatten}.
     * flatten sets the plate, the text colour and the shadow, so the colours {@code create} asks for are never seen;
     * they are given here once (the text colour needs its alpha byte) instead of at every call.
     */
    public static com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField.TextField flatField(GuiElement<?> parent) {
        return FlatButton.flatten(com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField.create(parent, 0, 0, 0xFF000000 | text(true)));
    }

    private static final class FieldBack extends GuiElement<FieldBack> implements BackgroundRender {
        com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField field;

        FieldBack(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            fieldBox(r, xMin(), yMin(), xSize(), ySize(), field != null && field.isFocused(), isMouseOver());
        }
    }

    private static final class Swatch extends GuiElement<Swatch> implements BackgroundRender {
        private final GuiButton b;
        private final IntSupplier rgb;

        Swatch(@NotNull GuiParent<?> parent, IntSupplier rgb) {
            super(parent);
            this.b = (GuiButton) parent;
            this.rgb = rgb;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            int c = 0xFF000000 | rgb.getAsInt();
            boolean hover = !b.isDisabled() && b.isMouseOver();
            rounded(r, xMin(), yMin(), xSize(), ySize(), c, hover ? (BCConfig.darkMode ? 0xFFFFFFFF : 0xFF2E3142) : darker(c));
            r.rect(xMin() + 2, yMin() + 1, xSize() - 4, 1, 0x40FFFFFF);
        }
    }

    /** {@code argb} at 60 % brightness (a swatch's or a picked segment's edge). */
    public static int darker(int argb) {
        int rr = (int) (((argb >> 16) & 255) * 0.6), g = (int) (((argb >> 8) & 255) * 0.6), bb = (int) ((argb & 255) * 0.6);
        return 0xFF000000 | rr << 16 | g << 8 | bb;
    }

    private static final class CloseFace extends GuiElement<CloseFace> implements BackgroundRender {
        private final GuiButton b;

        CloseFace(@NotNull GuiParent<?> parent) {
            super(parent);
            this.b = (GuiButton) parent;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            boolean hover = b.isMouseOver();
            if (hover) rounded(r, xMin(), yMin(), xSize(), ySize(), 0xFFD8403A, 0);
            double s = 7;
            int col = hover ? 0xFFFFFFFF : text(true);
            r.texRect(hdSprite("close"), Math.round(xMin() + (xSize() - s) / 2.0), Math.round(yMin() + (ySize() - s) / 2.0), s, s, col);
        }
    }

    // ------------------------------------------------------------------ #211: parts for the crystal screens

    /**
     * #211: a flat list or info box (style guide 1b "Lists"): the {@link ListColours} fill and edge, rounded. Place it;
     * put rows or text on top.
     */
    public static GuiElement<?> box(@NotNull GuiElement<?> parent) {
        return new Box(parent);
    }

    /** #211: a flat on / off switch as a button ({@link #switchBox}), on while the button's toggle state is on. */
    public static GuiButton switchButton(@NotNull GuiElement<?> parent) {
        GuiButton b = new GuiButton(parent);
        Constraints.bind(new SwitchFace(b), b);
        return b;
    }

    /**
     * #211: a flat tick box drawn by hand ({@code s} px square): ticked is the picked blue with a white tick, unticked
     * the light field box (dark in dark mode), never a black square. {@code usable} false: drawn faded.
     */
    public static void checkBox(GuiRender r, double x, double y, double s, boolean on, boolean hover, boolean usable) {
        if (on) rounded(r, x, y, s, s, hover && usable ? ON_HOVER : ON, ON_EDGE);
        else fieldBox(r, x, y, s, s, false, hover && usable);
        if (on) {
            // a tick: a short stroke down, a long one up, on a 9-step grid
            double u = s / 9.0;
            int[][] dots = {{2, 4}, {3, 5}, {4, 6}, {5, 5}, {6, 4}, {7, 3}};
            for (int[] d : dots) r.rect(x + d[0] * u, y + d[1] * u, u, u, 0xFFFFFFFF);
        }
        if (!usable) r.rect(x, y, s, s, (panelFill() & 0x00FFFFFF) | 0x90000000);
    }

    private static final class Box extends GuiElement<Box> implements BackgroundRender {
        Box(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            rounded(r, xMin(), yMin(), xSize(), ySize(), ListColours.bg(), ListColours.edge());
        }
    }

    private static final class SwitchFace extends GuiElement<SwitchFace> implements BackgroundRender {
        private final GuiButton b;

        SwitchFace(@NotNull GuiParent<?> parent) {
            super(parent);
            this.b = (GuiButton) parent;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin() + Math.round((xSize() - SWITCH_W) / 2.0), y = yMin() + Math.round((ySize() - SWITCH_H) / 2.0);
            switchBox(r, x, y, b.toggleState(), !b.isDisabled() && b.isMouseOver());
            // #602: a disabled switch (e.g. Reflect on a tier that can't) is drawn faded, like a disabled tick box
            if (b.isDisabled()) rounded(r, x, y, SWITCH_W, SWITCH_H, (panelFill() & 0x00FFFFFF) | 0x90000000, 0);
        }
    }
}
