package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.ui.LiveItemIcon;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.WheelLabels;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.pedestal.WheelGeo;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A radial wheel (job 06; job 07's tablet wheel reuses it): an outer ring of up to 20 segments, an inner ring of up to
 * 4, and a centre disc, drawn as coloured quads (one per 4 degrees). Each segment has an icon, a label and a tooltip;
 * what they are comes from a {@link Model}. Geometry and hit test: {@link WheelGeo}, scaled by {@code scale} (1 = the
 * full 100 px wheel; the pedestal's Portals page draws a small one).
 * <p>
 * Two modes: click (the pedestal: a click picks, right-click is the model's second action) and hold-then-release (the
 * tablet: the caller calls {@link #release()} when its key comes up, which picks the hovered segment; a flick past the
 * edge still counts). Pages (the tablet's 8 favourites a page) are the model's business: it says how many segments
 * there are now and what each shows.
 */
public class RadialWheel extends GuiElement<RadialWheel> implements BackgroundRender {
    /** What the wheel shows and what a click does. Ring is {@link WheelGeo#OUTER_RING}, {@link WheelGeo#INNER_RING} or {@link WheelGeo#CENTRE}. */
    public interface Model {
        int outer();

        int inner();

        /** Item icon of a segment, or null. */
        @Nullable ItemStack icon(int ring, int i);

        /** A 16 px GUI sprite instead of an item icon (the inner ring's actions), or null. */
        @Nullable
        default Material sprite(int ring, int i) {
            return null;
        }

        /** The segment's name (shortened by the wheel to fit; the tooltip has it in full). */
        String label(int ring, int i);

        /**
         * #398: an outer segment's label as a name line and a value line (each its texts longest first), laid out by
         * {@link WheelLabels} with the icon above when every segment has room. Null (the default): the plain
         * {@link #label}, as the pedestal and the tablet draw it.
         */
        @Nullable
        default WheelLabels.Text labelText(int i) {
            return null;
        }

        /** #214: the label's colour (an empty spot's "(empty)" in grey). */
        default int labelColour(int ring, int i) {
            return 0xFFFFFFFF;
        }

        /** Small number drawn near the rim (spot number), or "" for none. */
        default String number(int ring, int i) {
            return "";
        }

        /** Something is on this segment (a point, an action that can run now): drawn brighter. */
        boolean filled(int ring, int i);

        /** An open portal: drawn glowing. */
        default boolean glow(int ring, int i) {
            return false;
        }

        /** Segment colour (RGB) when filled. */
        default int colour(int ring, int i) {
            return 0x8040E0;
        }

        List<Component> tooltip(int ring, int i);

        /** A click: button 0 left, 1 right. Ring CENTRE (index -1) for the centre disc. */
        void click(int ring, int i, int button);

        /** A click on the wheel's square but on no segment (a gap, a corner): say so. */
        default void miss(int button) {}

        /** Draws the centre disc's content (icon, cost, "ready in"); {@code hover} is what the mouse is on. */
        default void centre(GuiRender r, double cx, double cy, double radius, WheelGeo.Hit hover) {}

        /** The mouse wheel turned over the wheel: 1 = next page, -1 = previous (job 07's tablet wheel). */
        default void scroll(int dir) {}

        /** How many pages there are (page dots are drawn under the wheel when more than 1). */
        default int pages() {
            return 1;
        }

        /** The page shown now (0-based). */
        default int page() {
            return 0;
        }
    }

    private final Model model;
    private double scale = 1;
    private boolean hold, numbersOnly;
    /** The inner ring turned clockwise, degrees (the tablet: 270, Back on the left and Home on the right). */
    private double innerRotation;
    /** Page dots: radius of their centre line below the wheel's centre (GUI px at scale 1). */
    private double dotRadius = 106;
    /** Set by the caller while something is dragged over the wheel: segments light up as drop targets. */
    private boolean dropTarget;

    public RadialWheel(GuiParent<?> parent, Model model) {
        super(parent);
        this.model = model;
        setTooltip(() -> {
            WheelGeo.Hit h = hover();
            if (h.ring() == WheelGeo.NONE) return List.of();
            return model.tooltip(h.ring(), h.index());
        });
        setTooltipDelay(5);
    }

    /** 1 = full size (radius 100 px). */
    public RadialWheel setScale(double scale) {
        this.scale = scale;
        return this;
    }

    /** The tablet's hold-then-release mode: clicks are ignored, {@link #release()} picks. */
    public RadialWheel setHoldMode(boolean hold) {
        this.hold = hold;
        return this;
    }

    public RadialWheel setInnerRotation(double degrees) {
        this.innerRotation = degrees;
        return this;
    }

    public RadialWheel setPageDotRadius(double radius) {
        this.dotRadius = radius;
        return this;
    }

    /** Small wheels: spot numbers only, no icons or names. */
    public RadialWheel setNumbersOnly(boolean numbersOnly) {
        this.numbersOnly = numbersOnly;
        return this;
    }

    public RadialWheel setDropTarget(boolean on) {
        this.dropTarget = on;
        return this;
    }

    public double centreX() {
        return xMin() + xSize() / 2;
    }

    public double centreY() {
        return yMin() + ySize() / 2;
    }

    /** What the mouse is on right now. */
    public WheelGeo.Hit hover() {
        return hitAt(getModularGui().computeMouseX(), getModularGui().computeMouseY());
    }

    /** What the screen point (x, y) is on. */
    public WheelGeo.Hit hitAt(double x, double y) {
        return WheelGeo.hit((x - centreX()) / scale, (y - centreY()) / scale, model.outer(), model.inner(), hold, innerRotation);
    }

    /** Hold mode: the key came up. Picks what the mouse is on; returns true if something was picked. */
    public boolean release() {
        WheelGeo.Hit h = hover();
        if (h.ring() == WheelGeo.NONE) return false;
        model.click(h.ring(), h.index(), 0);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || (!hold && !isMouseOver())) return false;
        model.scroll(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (hold || button > 1) return false;
        WheelGeo.Hit h = hitAt(mouseX, mouseY);
        if (h.ring() == WheelGeo.NONE) {
            if (!isMouseOver()) return false;
            model.miss(button);
            return true;
        }
        UiSounds.Client.click();
        model.click(h.ring(), h.index(), button);
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        double cx = centreX(), cy = centreY();
        WheelGeo.Hit h = hitAt(mouseX, mouseY);
        boolean over = isMouseOver() || hold;
        int outer = model.outer(), inner = model.inner();
        for (int i = 0; i < outer; i++) {
            boolean hov = over && h.ring() == WheelGeo.OUTER_RING && h.index() == i;
            ring(r, cx, cy, WheelGeo.INNER + 1, WheelGeo.OUTER, WheelGeo.start(i, outer), WheelGeo.end(i, outer), fill(WheelGeo.OUTER_RING, i, hov));
        }
        for (int i = 0; i < inner; i++) {
            boolean hov = over && h.ring() == WheelGeo.INNER_RING && h.index() == i;
            ring(r, cx, cy, WheelGeo.HUB + 1, WheelGeo.INNER - 1, WheelGeo.start(i, inner, innerRotation), WheelGeo.end(i, inner, innerRotation),
                    fill(WheelGeo.INNER_RING, i, hov));
        }
        boolean hubHov = over && h.ring() == WheelGeo.CENTRE;
        ring(r, cx, cy, 0, WheelGeo.HUB - 1, 0, 360, hubHov ? 0xE0503070 : 0xD0201828);
        Font font = r.font();
        List<WheelLabels.Label> fitted = fittedLabels(font, outer);
        for (int i = 0; i < outer; i++) {
            if (fitted != null) fittedLabel(r, cx, cy, i, outer, fitted.get(i));
            else label(r, font, cx, cy, WheelGeo.OUTER_RING, i, outer, (WheelGeo.INNER + WheelGeo.OUTER) / 2);
        }
        for (int i = 0; i < inner; i++) label(r, font, cx, cy, WheelGeo.INNER_RING, i, inner, (WheelGeo.HUB + WheelGeo.INNER) / 2);
        model.centre(r, cx, cy, WheelGeo.HUB * scale, over ? h : WheelGeo.Hit.MISS);
        int pages = model.pages();
        if (pages > 1) {
            double y = cy + dotRadius * scale, x0 = cx - (pages - 1) * 8.0;
            for (int p = 0; p < pages; p++) {
                double x = x0 + p * 16;
                r.rect(x - 2.5, y - 2.5, 5, 5, p == model.page() ? 0xFFFFE080 : 0x90FFFFFF);
            }
        }
    }

    private int fill(int ring, int i, boolean hover) {
        int rgb = model.colour(ring, i) & 0xFFFFFF;
        if (model.glow(ring, i)) {
            double pulse = 0.75 + 0.25 * Math.sin(ScreenClock.millis() / 250.0);
            rgb = mix(rgb, 0x60FFE0, 0.45 * pulse);
            return (hover ? 0xF0 : 0xD0) << 24 | rgb;
        }
        if (!model.filled(ring, i)) return hover ? 0xA0505060 : 0x80303038;
        if (dropTarget) rgb = mix(rgb, 0xFFFFFF, 0.2);
        return hover ? 0xF0000000 | mix(rgb, 0xFFFFFF, 0.3) : 0xC0000000 | rgb;
    }

    private static int mix(int a, int b, double t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    /** An annulus piece from angle a0 to a1 (degrees clockwise from up), one quad per 4 degrees. */
    private void ring(GuiRender r, double cx, double cy, double r0, double r1, double a0, double a1, int argb) {
        double in = r0 * scale, out = r1 * scale;
        int steps = Math.max(1, (int) Math.ceil((a1 - a0) / 4));
        double step = (a1 - a0) / steps;
        int[] c = {argb, argb, argb, argb};
        for (int k = 0; k < steps; k++) {
            double s = a0 + k * step, e = s + step;
            // counter-clockwise on screen, like Brandon's Core's own rectangles
            float[] xs = {(float) (cx + WheelGeo.x(s, in)), (float) (cx + WheelGeo.x(e, in)), (float) (cx + WheelGeo.x(e, out)), (float) (cx + WheelGeo.x(s, out))};
            float[] ys = {(float) (cy + WheelGeo.y(s, in)), (float) (cy + WheelGeo.y(e, in)), (float) (cy + WheelGeo.y(e, out)), (float) (cy + WheelGeo.y(s, out))};
            r.colouredQuad(xs, ys, c);
        }
    }

    /** #398: the outer labels laid out by {@link WheelLabels}, or null when the model has none ({@link Model#labelText}). */
    private @Nullable List<WheelLabels.Label> fittedLabels(Font font, int outer) {
        if (outer <= 0 || numbersOnly) return null;
        List<WheelLabels.Text> texts = new ArrayList<>(outer);
        for (int i = 0; i < outer; i++) {
            WheelLabels.Text t = model.labelText(i);
            if (t == null) return null;
            texts.add(t);
        }
        return WheelLabels.layout(font::width, texts);
    }

    /** #398: one outer segment's fitted label: icon (when the wheel has room for icons), name, value. */
    private void fittedLabel(GuiRender r, double cx, double cy, int i, int n, WheelLabels.Label l) {
        double a = WheelGeo.mid(i, n), x = cx + WheelGeo.x(a, l.radius() * scale), y = cy + WheelGeo.y(a, l.radius() * scale);
        double top = Math.round(y - l.height() / 2.0);
        if (l.icon()) {
            Material sprite = model.sprite(WheelGeo.OUTER_RING, i);
            ItemStack icon = model.icon(WheelGeo.OUTER_RING, i);
            if (sprite != null) r.texRect(sprite, x - 8, top, 16, 16);
            else if (icon != null && !icon.isEmpty()) LiveItemIcon.draw(r, icon, x - 8, top); // #382: no live-world items in the export
            top += WheelLabels.ICON + WheelLabels.ICON_GAP;
        }
        int colour = model.labelColour(WheelGeo.OUTER_RING, i);
        r.drawCenteredString(l.name(), x, top, colour, true);
        if (!l.value().isEmpty()) r.drawCenteredString(l.value(), x, top + WheelLabels.LINE, colour, true);
    }

    private void label(GuiRender r, Font font, double cx, double cy, int ring, int i, int n, double radius) {
        double a = ring == WheelGeo.INNER_RING ? WheelGeo.mid(i, n, innerRotation) : WheelGeo.mid(i, n), x = cx + WheelGeo.x(a, radius * scale), y = cy + WheelGeo.y(a, radius * scale);
        String num = model.number(ring, i);
        if (numbersOnly) {
            if (!num.isEmpty()) r.drawCenteredString(num, x, y - 4, 0xFFFFFFFF, true);
            return;
        }
        ItemStack icon = model.icon(ring, i);
        String text = model.label(ring, i);
        int mode = ring == WheelGeo.INNER_RING ? 0 : WheelGeo.labelMode(n);
        // the room a label has: the arc at this radius, less a little
        double room = Math.min(90, 2 * Math.PI * radius * scale / Math.max(1, n) - 6);
        boolean showText = mode > 0 && !text.isEmpty();
        // #214 (#207): a name that does not fit the arc takes a second line ("Main" / "Base") instead of "Main Ba..."
        String[] lines = showText ? Texts.twoLines(font, text, room) : new String[0];
        double iconY = lines.length == 2 ? y - 17 : showText ? y - 13 : y - 8;
        Material sprite = model.sprite(ring, i);
        if (sprite != null) r.texRect(sprite, x - 8, iconY, 16, 16);
        else if (icon != null && !icon.isEmpty()) LiveItemIcon.draw(r, icon, x - 8, iconY);
        for (int k = 0; k < lines.length; k++)
            r.drawCenteredString(lines[k], x, y + (lines.length == 2 ? 0 : 4) + k * 9, model.labelColour(ring, i), true);
        if (!num.isEmpty()) {
            double nr = (ring == WheelGeo.OUTER_RING ? WheelGeo.OUTER - 7 : WheelGeo.INNER - 5) * scale;
            double na = a;
            if (mode > 0 && showText) {
                // #247: toward the segment's trailing edge, only as far as it takes to clear the icon and name (capped,
                // and inside the segment), so it stays next to its label and never runs into it
                int tw = 16;
                for (String line : lines) tw = Math.max(tw, font.width(line));
                double top = iconY - cy, bottom = (lines.length == 2 ? y + 17 : y + 12) - cy;
                na = a + WheelGeo.numberTurn(a, n, nr, font.width(num), x - cx - tw / 2.0, top, x - cx + tw / 2.0, bottom);
            }
            r.drawCenteredString(num, cx + WheelGeo.x(na, nr), cy + WheelGeo.y(na, nr) - 4, 0xFFFFE080, true);
        }
    }
}
