package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Sides picker (#87): what each side of a block does, on a drawing of the block like the Rift Vault's sides page. The
 * same on every block with side settings: an isometric box with one arrow per side (In points into the block, Out away
 * from it, Both both ways, a cross for Off; hidden sides dashed), the side's name beside it, and the same words and
 * colours ({@link SideControl}). Click an arrow, a name or a face: next state; right-click: back. The full layout adds a
 * list of the six sides (click a row the same way) and a legend.
 * <p>
 * How to add it to a block (see the Compact Core, the simplest user):
 * <ol>
 *     <li>Pick the block's {@link SideControl} table (or make one: which state each saved int means).</li>
 *     <li>Give a {@link Host}: read a side's saved int, send a change, show a message. The picker says
 *     "North: Out" itself after a change the host sent.</li>
 *     <li>{@link #world} for blocks that save sides by world side (most), {@link #fromFront} for blocks that save them
 *     from their front (the Vault). Then {@link #element} on a Brandon's Core screen, or {@link SidesPopup} behind a
 *     "Sides" button when the screen has no room. A plain panel (the Vault's) calls {@link #draw}, {@link #tooltip} and
 *     {@link #click} itself.</li>
 * </ol>
 * Geometry: {@link SidesIso}; side names and the world / relative mapping: {@link SideFrame}. Client only.
 */
public final class SidesPicker {
    private static final String P = "ui.draconicascension.sides.";
    /** List row step and height (full layout). */
    public static final int ROW = 13, ROW_H = 12;
    /** Narrowest list beside the drawing (full layout). */
    public static final int LIST_MIN = 96;
    /** The legend line's height. */
    public static final int LEGEND_H = 10;

    /** Drawing only (legend under it), or the drawing with the side list beside it (legend under the list). */
    public enum Layout { DRAWING, FULL }

    /** What a screen gives the picker. Sides are the block's own saved order (world sides, or relative for the Vault). */
    public interface Host {
        /** The saved int of a side (the last the screen got from the server). */
        int code(int side);

        /**
         * Sends a change of {@code side} to {@code code} ({@code back}: it came from a right-click), and updates the
         * screen's own copy. Returns false when it was not sent (not loaded, not allowed): then the host has said why.
         */
        boolean change(int side, int code, boolean back);

        void say(Component message);

        /** What a state means on this block, after its word ("Takes power from the block there"). */
        default Component info(SideControl.Mode mode) {
            return Component.translatable(mode.infoKey());
        }

        /** An extra line for one side ("Next to: Furnace"), or null. */
        default @Nullable Component detail(int side) {
            return null;
        }

        /** Grey lines added to every side's tooltip (the block's own note), may be empty. */
        default List<Component> notes() {
            return List.of();
        }
    }

    /** Paints the box under the arrows: the drawing's origin, its geometry and the box's half width. */
    public interface BoxPainter {
        void paint(GuiRender r, double ox, double oy, SidesIso iso, double hw);
    }

    /** Colours and the box. {@link #theme} follows Brandon's Core's light / dark theme. */
    public record Look(IntSupplier text, IntSupplier dim, IntSupplier row, IntSupplier rowAlt, IntSupplier hover, IntSupplier accent, BoxPainter box) {
        /** Theme colours and a shaded box in {@code colour} (the block's main colour). */
        public static Look theme(int colour) {
            return new Look(Palette.BG::text, () -> 0xFF8A8A8A, Palette.SubItem::fill, Palette.SubItem::accentLight,
                    () -> Palette.Ctrl.fill(true), () -> 0xFFC48CFF, shaded(colour));
        }

        public Look withBox(BoxPainter box) {
            return new Look(text, dim, row, rowAlt, hover, accent, box);
        }
    }

    private final SideControl control;
    private final Host host;
    private final boolean relativeSides;
    private IntSupplier facing = () -> SideFrame.SOUTH;
    private SidesIso iso = SidesIso.VAULT;
    private DoubleSupplier halfWidth = () -> SidesIso.SINGLE;
    private Look look = Look.theme(0xFF7A7A8A);

    // where the last draw put things (for tooltips and clicks)
    private double ox, oy, ow;
    private Layout drawn = Layout.DRAWING;

    private SidesPicker(SideControl control, Host host, boolean relativeSides) {
        this.control = control;
        this.host = host;
        this.relativeSides = relativeSides;
    }

    /** A block that saves its sides by world side (0 down ... 5 east). The drawing turns to face the player. */
    public static SidesPicker world(SideControl control, Host host) {
        SidesPicker p = new SidesPicker(control, host, false);
        p.facing = SidesPicker::towardViewer;
        return p;
    }

    /** A block that saves its sides from its front (Front, Back, Left, Right, Top, Bottom); {@code facing}: its front's world side. */
    public static SidesPicker fromFront(SideControl control, Host host, IntSupplier facing) {
        SidesPicker p = new SidesPicker(control, host, true);
        p.facing = facing;
        return p;
    }

    /** The drawing's size ({@link SidesIso#VAULT} by default; {@link SidesIso#MEDIUM} or {@link SidesIso#SMALL} for tight screens). */
    public SidesPicker iso(SidesIso iso) {
        this.iso = iso;
        return this;
    }

    public SidesPicker look(Look look) {
        this.look = look;
        return this;
    }

    /** A wide box (a double vault: {@link SidesIso#DOUBLE}); one setting covers both halves. */
    public SidesPicker halfWidth(DoubleSupplier hw) {
        this.halfWidth = hw;
        return this;
    }

    public SidesIso iso() {
        return iso;
    }

    public SideControl control() {
        return control;
    }

    /** The Front for a block with no front: the side facing the player. */
    public static int towardViewer() {
        var p = Minecraft.getInstance().player;
        return SideFrame.towardViewer(p == null ? -1 : p.getDirection().get3DDataValue());
    }

    // ------------------------------------------------------------------ sizes

    public int width(Layout layout) {
        return layout == Layout.FULL ? iso.size + 4 + LIST_MIN : iso.size;
    }

    public int height(Layout layout) {
        return layout == Layout.FULL ? Math.max(iso.size, 4 + 6 * ROW + 2 + LEGEND_H) : iso.size + 1 + LEGEND_H;
    }

    // ------------------------------------------------------------------ words

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    /** "Off", "In", "Out", "Both". */
    public static MutableComponent word(SideControl.Mode mode) {
        return Component.translatable(mode.key());
    }

    /** "North", "Up", ... for a world side. */
    public static MutableComponent worldName(int world) {
        return tr("face." + SideFrame.WORLD_NAMES[world]);
    }

    /** "N", "U", ... for a world side. */
    public static String worldLetter(int world) {
        return tr("face." + SideFrame.WORLD_NAMES[world] + ".short").getString();
    }

    /** The status line after a change: "North: Out". */
    public static Component changed(Component side, SideControl.Mode mode) {
        return tr("set", side, word(mode));
    }

    /** The saved side drawn at relative position {@code rel}. */
    private int sideAt(int rel) {
        return relativeSides ? rel : SideFrame.world(rel, facing.getAsInt());
    }

    private int relOf(int side) {
        return relativeSides ? side : SideFrame.relative(side, facing.getAsInt());
    }

    /** The list's order: Front ... Bottom, or Up, Down, North, South, West, East. */
    private int[] order() {
        return relativeSides ? new int[]{0, 1, 2, 3, 4, 5} : SideFrame.WORLD_LIST;
    }

    private MutableComponent name(int side) {
        return relativeSides ? tr("face." + SideFrame.NAMES[side]) : worldName(side);
    }

    private String letter(int side) {
        return relativeSides ? tr("face." + SideFrame.NAMES[side] + ".short").getString() : worldLetter(side);
    }

    /** The relative side's compass letter (relative blocks only), else null. */
    private @Nullable String compass(int side) {
        return relativeSides ? worldLetter(SideFrame.world(side, facing.getAsInt())) : null;
    }

    /** "Front (N)" or "North". */
    private Component fullName(int side) {
        String c = compass(side);
        return c == null ? name(side) : tr("name", name(side), c);
    }

    private SideControl.Mode mode(int side) {
        return control.mode(host.code(side));
    }

    // ------------------------------------------------------------------ drawing

    /** Draws at (x, y); {@code w} is the full layout's width (at least {@link #width}). Mouse at (mx, my) for row hover. */
    public void draw(GuiRender r, double x, double y, double w, double mx, double my, Layout layout) {
        ox = x;
        oy = y;
        ow = Math.max(w, width(layout));
        drawn = layout;
        double hw = halfWidth.getAsDouble();
        look.box().paint(r, x, y, iso, hw);
        for (int pass = 0; pass < 2; pass++)
            for (int rel = 0; rel < SideFrame.COUNT; rel++)
                if (SideFrame.hidden(rel) == (pass == 0)) arrow(r, rel, mode(sideAt(rel)), hw);
        double gx, gy;
        if (layout == Layout.FULL) {
            double lx = x + iso.size + 4, lw = ow - iso.size - 4;
            int[] order = order();
            for (int k = 0; k < order.length; k++) {
                int side = order[k];
                SideControl.Mode m = mode(side);
                double ry = y + 4 + k * ROW;
                boolean hv = mx >= lx && mx < lx + lw && my >= ry && my < ry + ROW_H;
                r.rect(lx, ry, lw, ROW_H, hv ? look.hover().getAsInt() : k % 2 == 0 ? look.row().getAsInt() : look.rowAlt().getAsInt());
                if (hv) r.rect(lx, ry, 1, ROW_H, look.accent().getAsInt());
                r.rect(lx + 3, ry + 4, 4, 4, m.colour);
                String word = word(m).getString();
                int wordW = r.font().width(word);
                String nm = name(side).getString();
                r.drawString(nm, lx + 10, ry + 2, look.text().getAsInt(), false);
                double after = lx + 12 + r.font().width(nm);
                String extra = compass(side);
                if (extra == null) {
                    Component d = host.detail(side);
                    extra = d == null ? null : d.getString();
                }
                int room = (int) (lx + lw - 6 - wordW - after);
                if (extra != null && room > 8) r.drawString(Texts.trim(r.font(), extra, room), after, ry + 2, look.dim().getAsInt(), false);
                r.drawString(word, lx + lw - 3 - wordW, ry + 2, m.colour, false);
            }
            gx = lx;
            gy = y + 4 + 6 * ROW + 2;
        } else {
            gx = x;
            gy = y + iso.size + 1;
        }
        for (SideControl.Mode m : control.modes()) {
            String word = word(m).getString();
            r.rect(gx, gy + 3, 4, 4, m.colour);
            r.drawString(word, gx + 6, gy + 1, look.dim().getAsInt(), false);
            gx += 10 + r.font().width(word);
        }
    }

    /** One side's arrow: In points into the block, Out away, Both both ways, Off a cross. Hidden sides are dashed. */
    private void arrow(GuiRender r, int rel, SideControl.Mode mode, double hw) {
        double[] a = iso.arrow(rel, hw), n = SidesIso.normal(rel), l = iso.label(rel, hw);
        int col = mode.colour;
        boolean dashed = SideFrame.hidden(rel);
        if (mode == SideControl.Mode.OFF) {
            r.drawString("✕", ox + a[2] - 3, oy + a[3] - 4, col, true);
        } else {
            line(r, ox + a[0], oy + a[1], ox + a[2], oy + a[3], col, dashed);
            if (mode.in()) head(r, ox + a[0], oy + a[1], -n[0], -n[1], col);
            if (mode.out()) head(r, ox + a[2], oy + a[3], n[0], n[1], col);
        }
        int side = sideAt(rel);
        String name = iso.shortNames() ? letter(side) : name(side).getString();
        r.drawString(name, ox + l[0] - r.font().width(name) / 2.0, oy + l[1] - 4, look.text().getAsInt(), false);
    }

    /** A 2 px line made of small squares (Brandon's renderer has no lines); dashed: 3 on, 2 off. */
    private static void line(GuiRender r, double x0, double y0, double x1, double y1, int col, boolean dashed) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        for (double t = 0; t <= len; t += 1) {
            if (dashed && (int) t % 5 >= 3) continue;
            double f = len == 0 ? 0 : t / len;
            r.rect(x0 + (x1 - x0) * f - 1, y0 + (y1 - y0) * f - 1, 2, 2, col);
        }
    }

    /** A filled arrow head with its tip at (x, y) pointing along (dx, dy). */
    private void head(GuiRender r, double x, double y, double dx, double dy, int col) {
        double px = -dy, py = dx, len = iso.head();
        for (double t = 0; t <= len; t += 0.5) {
            double half = t * 0.7;
            double cx = x - dx * t, cy = y - dy * t;
            for (double s = -half; s <= half; s += 0.75) r.rect(cx + px * s - 0.5, cy + py * s - 0.5, 1.2, 1.2, col);
        }
    }

    /** The default box: the three faces in view, shaded from {@code colour} (top lightest), with darker edges. */
    public static BoxPainter shaded(int colour) {
        return (r, ox, oy, iso, hw) -> {
            int[] rels = {SideFrame.TOP, SideFrame.FRONT, SideFrame.RIGHT};
            float[] shade = {1.15F, 0.9F, 0.7F};
            for (int i = 0; i < 3; i++) quad(r, ox, oy, iso.face(rels[i], hw), shadeOf(colour, shade[i]));
            int edge = shadeOf(colour, 0.45F);
            for (int rel : rels) {
                double[][] f = iso.face(rel, hw);
                for (int k = 0; k < 4; k++) {
                    double[] p0 = f[k], p1 = f[(k + 1) % 4];
                    thin(r, ox + p0[0], oy + p0[1], ox + p1[0], oy + p1[1], edge);
                }
            }
        };
    }

    private static void quad(GuiRender r, double ox, double oy, double[][] c, int argb) {
        float[] xs = new float[4], ys = new float[4];
        // the same turning as Brandon's Core's own quads (negative area on screen); flip if not
        double area = 0;
        for (int k = 0; k < 4; k++) area += c[k][0] * c[(k + 1) % 4][1] - c[(k + 1) % 4][0] * c[k][1];
        for (int k = 0; k < 4; k++) {
            int j = area > 0 ? 3 - k : k;
            xs[k] = (float) (ox + c[j][0]);
            ys[k] = (float) (oy + c[j][1]);
        }
        r.colouredQuad(xs, ys, new int[]{argb, argb, argb, argb});
    }

    private static void thin(GuiRender r, double x0, double y0, double x1, double y1, int col) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        for (double t = 0; t <= len; t += 1) {
            double f = len == 0 ? 0 : t / len;
            r.rect(x0 + (x1 - x0) * f - 0.5, y0 + (y1 - y0) * f - 0.5, 1, 1, col);
        }
    }

    private static int shadeOf(int argb, float f) {
        int rr = Math.min(255, (int) (((argb >> 16) & 255) * f));
        int g = Math.min(255, (int) (((argb >> 8) & 255) * f));
        int b = Math.min(255, (int) ((argb & 255) * f));
        return (argb & 0xFF000000) | rr << 16 | g << 8 | b;
    }

    // ------------------------------------------------------------------ hits

    /** The saved side under (mx, my) on the last drawing or list, or -1. */
    private int sideUnder(double mx, double my) {
        double x = mx - ox, y = my - oy;
        if (x >= 0 && x < iso.size && y >= 0 && y < iso.size) {
            int rel = iso.pick(x, y, halfWidth.getAsDouble());
            return rel < 0 ? -1 : sideAt(rel);
        }
        if (drawn == Layout.FULL) {
            double lx = iso.size + 4;
            int k = (int) Math.floor((y - 4) / ROW);
            if (x >= lx && x < ow && k >= 0 && k < 6 && (y - 4) - k * ROW < ROW_H) return order()[k];
        }
        return -1;
    }

    private boolean onDrawing(double mx, double my) {
        double x = mx - ox, y = my - oy;
        return x >= 0 && x < iso.size && y >= 0 && y < iso.size;
    }

    private boolean onLegend(double mx, double my) {
        double y = my - oy;
        if (drawn == Layout.FULL) return mx - ox >= iso.size + 4 && mx - ox < ow && y >= 4 + 6 * ROW && y < 4 + 6 * ROW + 2 + LEGEND_H;
        return mx - ox >= 0 && mx - ox < iso.size && y >= iso.size && y < iso.size + 1 + LEGEND_H;
    }

    /** The tooltip at (mx, my), or null away from the picker. */
    public @Nullable List<Component> tooltip(double mx, double my) {
        int side = sideUnder(mx, my);
        if (side >= 0) {
            SideControl.Mode m = mode(side);
            List<Component> t = new ArrayList<>();
            t.add(fullName(side));
            t.add(word(m).append(": ").append(host.info(m)).withStyle(ChatFormatting.GOLD));
            Component d = host.detail(side);
            if (d != null) t.add(d.copy().withStyle(ChatFormatting.GRAY));
            for (Component c : host.notes()) t.add(c.copy().withStyle(ChatFormatting.GRAY));
            t.addAll(ScreenKit.hints(KeyHints.cycle()));
            return t;
        }
        if (onDrawing(mx, my)) {
            List<Component> t = new ArrayList<>(List.of(tr("drawing"), tr("drawing.info").withStyle(ChatFormatting.GRAY)));
            if (!relativeSides) t.add(tr("drawing.front", worldName(facing.getAsInt())).withStyle(ChatFormatting.GRAY));
            for (Component c : host.notes()) t.add(c.copy().withStyle(ChatFormatting.GRAY));
            return t;
        }
        if (onLegend(mx, my)) return List.of(tr("legend"), tr("legend.info").withStyle(ChatFormatting.GRAY));
        return null;
    }

    /** A click at (mx, my): true when it was on the picker (every such click gets a message). */
    public boolean click(double mx, double my, int button) {
        int side = sideUnder(mx, my);
        if (side >= 0) {
            boolean back = button == 1;
            int to = control.next(host.code(side), back);
            if (host.change(side, to, back)) host.say(changed(name(side), control.mode(to)));
            return true;
        }
        if (onDrawing(mx, my)) {
            host.say(tr("pick"));
            return true;
        }
        if (onLegend(mx, my)) {
            host.say(tr("legend.info"));
            return true;
        }
        return false;
    }

    /** Which drawing position a saved side is at now (tests and screens that mark a side). */
    public int positionOf(int side) {
        return relOf(side);
    }

    // ------------------------------------------------------------------ Brandon's Core element

    /** The picker as a Brandon's Core element at (x, y) in {@code parent}; full layout {@code w} wide. */
    public GuiElement<?> element(GuiElement<?> parent, double x, double y, double w, Layout layout) {
        Element e = new Element(parent, this, layout);
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(Math.max(w, width(layout)))).constrain(HEIGHT, literal(height(layout)));
        return e;
    }

    static final class Element extends GuiElement<Element> implements BackgroundRender {
        private final SidesPicker picker;
        private final Layout layout;
        private double mx, my;

        Element(@NotNull GuiParent<?> parent, SidesPicker picker, Layout layout) {
            super(parent);
            this.picker = picker;
            this.layout = layout;
            setTooltip(() -> {
                List<Component> t = isMouseOver() ? picker.tooltip(mx, my) : null;
                return t == null ? List.of() : t;
            });
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            picker.draw(r, xMin(), yMin(), xSize(), isMouseOver() ? mouseX : -1, isMouseOver() ? mouseY : -1, layout);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            if (picker.click(mouseX, mouseY, button)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
                return true;
            }
            return false;
        }
    }
}
