package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A row of joined buttons where one is picked (Off / In / Out / Both; Allow / Deny / Off; Nearest / Take
 * turns) (#187). Each part is as wide as its word plus a margin; the picked one is purple, as a pressed button. Client
 * only, Brandon's Core.
 * <p>
 * #189: {@link #usable} greys out parts that can't be picked (a Weave Thread's redstone Out); their tooltip says why.
 * <p>
 * #240: the unpicked parts follow the theme: fill, hover, edge, dividers and text come from {@link FlatButton}'s theme
 * colours, so the pill is no light island in a dark window. The picked part stays blue (or its channel colour).
 */
public final class SegmentStrip extends GuiElement<SegmentStrip> implements BackgroundRender {
    /** The space on each side of a word. */
    public static final int PAD = 3;
    /** The picked part: filled in a calm blue with white text (a flat button's "on" colours). */
    private static final int ON = FlatButton.ON, ON_EDGE = FlatButton.ON_EDGE;

    private final List<Supplier<Component>> words;
    private final IntSupplier picked;
    private final IntConsumer pick;
    private java.util.function.IntPredicate usable = k -> true;
    /** The picked part's fill as RGB (a channel's colour), or -1 for the usual blue; null: always blue. */
    private @org.jetbrains.annotations.Nullable IntSupplier colour;
    private double mx = -1, my = -1;

    /** {@code words}: each part's word; {@code picked}: the picked part's index; {@code pick}: a click on a part; {@code tip}: a part's tooltip. */
    public SegmentStrip(@NotNull GuiParent<?> parent, List<Supplier<Component>> words, IntSupplier picked, IntConsumer pick,
                        IntFunction<List<Component>> tip) {
        super(parent);
        this.words = words;
        this.picked = picked;
        this.pick = pick;
        setTooltip(() -> {
            int k = at(mx);
            return k < 0 || !isMouseOver() ? List.of() : tip.apply(k);
        });
    }

    /** #189: which parts may be picked; the others are greyed and do nothing on a click. */
    public SegmentStrip usable(java.util.function.IntPredicate usable) {
        this.usable = usable;
        return this;
    }

    /** The picked part is filled in this colour (RGB; -1: the usual blue), with a darker edge and black or white text. */
    public SegmentStrip colour(IntSupplier rgb) {
        this.colour = rgb;
        return this;
    }

    /** The strip's width for these words. */
    public static int width(Font font, List<Supplier<Component>> words) {
        int w = 0;
        for (Supplier<Component> s : words) w += font.width(s.get()) + 2 * PAD;
        return w;
    }

    private int at(double x) {
        Font f = UiFont.current();
        double px = xMin();
        double total = width(f, words), scale = total > 0 ? xSize() / total : 1;
        for (int k = 0; k < words.size(); k++) {
            double w = (f.width(words.get(k).get()) + 2 * PAD) * scale;
            if (x >= px && x < px + w) return k;
            px += w;
        }
        return -1;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        Font f = UiFont.current(); // the same font at() measures with
        List<Component> shown = new java.util.ArrayList<>(words.size());
        for (Supplier<Component> w : words) shown.add(w.get());
        draw(r, f, xMin(), yMin(), xSize(), ySize(), shown, picked.getAsInt(), isMouseOver() ? at(mouseX) : -1, usable,
                colour == null ? -1 : colour.getAsInt());
    }

    /** #196: the strip's width for these words (hand-drawn screens). */
    public static int widthOf(Font font, List<Component> words) {
        int w = 0;
        for (Component c : words) w += font.width(c) + 2 * PAD;
        return w;
    }

    /** #196: the part of a strip drawn at {@code x0}, {@code w0} wide, under {@code x}; -1 for none. */
    public static int partAt(Font f, double x0, double w0, List<Component> words, double x) {
        double total = widthOf(f, words), scale = total > 0 ? w0 / total : 1, px = x0;
        for (int k = 0; k < words.size(); k++) {
            double w = (f.width(words.get(k)) + 2 * PAD) * scale;
            if (x >= px && x < px + w) return k;
            px += w;
        }
        return -1;
    }

    /**
     * #196: draws a strip by hand (screens that lay out their controls while they draw, the Rift Vault): the pill at
     * ({@code x0}, {@code y0}), {@code w0} x {@code h0}; {@code sel} the picked part, {@code hover} the part under the
     * mouse (-1: none), {@code rgb} the picked fill (-1: the usual blue).
     */
    public static void draw(GuiRender r, Font f, double x0, double y0, double w0, double h0, List<Component> words, int sel, int hover,
                            java.util.function.IntPredicate usable, int rgb) {
        double total = widthOf(f, words), scale = total > 0 ? w0 / total : 1;
        int onFill = rgb < 0 ? ON : 0xFF000000 | rgb, onEdge = rgb < 0 ? ON_EDGE : darker(onFill), onText = rgb < 0 ? 0xFFFFFFFF : SidesScene.ink(rgb);
        // #240: the theme's colours (light or dark), read each frame so a theme switch shows at once
        int edge = FlatButton.edge(), fill = FlatButton.fill(false, false), hoverFill = FlatButton.fill(true, false),
                divide = FlatButton.divider(), text = FlatButton.text(true), textOff = FlatButton.text(false);
        double x = x0;
        // the pill: an edge with its corners cut, a button fill inside
        r.rect(x0 + 1, y0, w0 - 2, 1, edge);
        r.rect(x0 + 1, y0 + h0 - 1, w0 - 2, 1, edge);
        r.rect(x0, y0 + 1, 1, h0 - 2, edge);
        r.rect(x0 + w0 - 1, y0 + 1, 1, h0 - 2, edge);
        r.rect(x0 + 1, y0 + 1, w0 - 2, h0 - 2, fill);
        for (int k = 0; k < words.size(); k++) {
            Component word = words.get(k);
            double w = (f.width(word) + 2 * PAD) * scale;
            boolean on = k == sel, ok = usable.test(k), first = k == 0, last = k == words.size() - 1;
            double sx = x + (first ? 1 : 0), sw = w - (first ? 1 : 0) - (last ? 1 : 0);
            if (on) {
                r.rect(sx, y0 + 1, sw, h0 - 2, onEdge); // a darker edge, so a light colour (white, yellow) still reads
                r.rect(sx + 1, y0 + 2, sw - 2, h0 - 4, onFill);
            } else if (k == hover && ok) r.rect(sx, y0 + 1, sw, h0 - 2, hoverFill);
            if (!last && k != sel && k + 1 != sel) r.rect(x + w - 0.5, y0 + 3, 1, h0 - 6, divide);
            int col = on ? onText : ok ? text : textOff;
            r.drawString(word.getString(), x + (w - f.width(word)) / 2.0, y0 + (h0 - 8) / 2.0, col, false); // no shadow: smooth text stays crisp
            x += w;
        }
    }

    private static int darker(int argb) {
        int r = (argb >> 16 & 255) * 6 / 10, g = (argb >> 8 & 255) * 6 / 10, b = (argb & 255) * 6 / 10;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver() || button != 0) return false;
        int k = at(mouseX);
        if (k < 0) return false;
        if (!usable.test(k)) return true;
        pick.accept(k);
        UiSounds.Client.click();
        return true;
    }
}
