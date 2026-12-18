package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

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
 * <p>
 * 3D view (#182): a block that gives its position ({@link #at}) gets {@link SidesScene} instead of the flat drawing when
 * the player's {@code sides3d} setting is on and the square is big enough: the real block and its neighbours, turned
 * with the mouse, faces coloured by state, beams for the flow and a warning ("!") on a side that moves something into
 * a block that takes no part. The flat drawing stays for small squares, remote screens and the setting off.
 */
public final class SidesPicker {
    private static final String P = "ui.draconicascension.sides.";
    /** List row step and height (full layout). */
    public static final int ROW = SidesLayout.ROW, ROW_H = 12;
    /** Narrowest list beside the drawing (full layout). */
    public static final int LIST_MIN = SidesLayout.LIST_MIN;
    /** The legend line's height. */
    public static final int LEGEND_H = SidesLayout.LEGEND_H;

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

        /** A state's word in the list and legend ("Out"); a picker with its own meaning names it here (a Weave card's face: "Used"). */
        default MutableComponent word(SideControl.Mode mode) {
            return SidesPicker.word(mode);
        }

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

        /**
         * #187: the 3D view paints a side's face in channel colours instead of its state's colour: {@code {in, out}}
         * as RGB, -1 for a direction that is off (both -1: the side is Off). Null keeps the state's colour. A side
         * with both is split corner to corner. The arrows still show In and Out.
         */
        default int @Nullable [] paint(int side) {
            return null;
        }
    }

    /** Paints the box under the arrows: the drawing's origin, its geometry and the box's half width. */
    public interface BoxPainter {
        void paint(GuiRender r, double ox, double oy, SidesIso iso, double hw);
    }

    /**
     * Colours and the box. {@link #theme} follows Brandon's Core's light / dark theme. {@code frame} (#564): the block's
     * theme colour, the thin edge round the view's square; the only part of the view that changes per block.
     */
    public record Look(IntSupplier text, IntSupplier dim, IntSupplier row, IntSupplier rowAlt, IntSupplier hover, IntSupplier accent, BoxPainter box,
                       IntSupplier frame) {
        /** A look whose frame is its accent. */
        public Look(IntSupplier text, IntSupplier dim, IntSupplier row, IntSupplier rowAlt, IntSupplier hover, IntSupplier accent, BoxPainter box) {
            this(text, dim, row, rowAlt, hover, accent, box, accent);
        }

        /** Theme colours and a shaded box in {@code colour} (the block's main colour), framed in it. */
        public static Look theme(int colour) {
            return new Look(Palette.BG::text, () -> 0xFF8A8A8A, Palette.SubItem::fill, Palette.SubItem::accentLight,
                    () -> Palette.Ctrl.fill(true), () -> 0xFFC48CFF, shaded(colour), () -> colour);
        }

        public Look withBox(BoxPainter box) {
            return new Look(text, dim, row, rowAlt, hover, accent, box, frame);
        }
    }

    private final SideControl control;
    private final Host host;
    private final boolean relativeSides;
    private IntSupplier facing = () -> SideFrame.SOUTH;
    private SidesIso iso = SidesIso.VAULT;
    /** #208: each relative side's name width on the last flat drawing (the arrows and clicks follow it). */
    private final double[] nameW = {SidesIso.LETTER_W, SidesIso.LETTER_W, SidesIso.LETTER_W, SidesIso.LETTER_W, SidesIso.LETTER_W, SidesIso.LETTER_W};
    private DoubleSupplier halfWidth = () -> SidesIso.SINGLE;
    private Look look = Look.theme(DEFAULT_THEME);
    /** #564: the theme colour of a block that gives none. */
    public static final int DEFAULT_THEME = 0xFF7A7A8A;

    // where the last draw put things (for tooltips and clicks): the layout, and the flat drawing inside its square
    private double ox, oy, ow, dx, dy;
    private Layout drawn = Layout.DRAWING;
    /** The 3D view (#182), when the block gave its position; {@link #sceneOn}: the last draw used it. */
    private @Nullable SidesScene scene;
    private boolean sceneOn;
    /** The last click only pressed on the 3D view (no change yet: no click sound). */
    private boolean pressedScene;
    /** The drawing's square: the flat drawing's size, or bigger for the 3D view ({@link #sceneSize}). */
    private int square = -1;
    /** Select mode (#185, {@link SideSelect}): the picked saved side (or -1) and what a pick does; null = next / back. */
    private @Nullable IntSupplier picked;
    private IntConsumer onPick = s -> {};
    /** #187: draw the legend; a list of the screen's own that points at sides. */
    private boolean legend = true;
    private @Nullable IntSupplier pointed;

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

    /**
     * The block's position and what it moves (#182): turns on the 3D view (when the player's setting allows) and the
     * "!" warnings on sides that move something into a block that takes no part.
     */
    public SidesPicker at(Supplier<BlockPos> pos, SidesNet.Flow flow) {
        return at(pos, () -> flow);
    }

    /** As {@link #at(Supplier, SidesNet.Flow)}, for a picker whose block changes (a Weave card's target, #69). */
    public SidesPicker at(Supplier<BlockPos> pos, Supplier<SidesNet.Flow> flow) {
        this.scene = new SidesScene(this, pos, flow);
        return this;
    }

    /** #187: no legend under the drawing (a screen whose faces show channel colours, not state colours). */
    public SidesPicker noLegend() {
        this.legend = false;
        return this;
    }

    /** #187: a list of the screen's own points at a saved side (or -1): the 3D view lights that face (and turns to it with "follow" on). */
    public SidesPicker pointedBy(IntSupplier side) {
        this.pointed = side;
        return this;
    }

    /** The side's name for world side {@code world} ("East", or "Front" on a block that saves sides from its front). */
    MutableComponent nameOfWorld(int world) {
        return name(savedOfWorld(world));
    }

    /** The host's extra line for world side {@code world} (the block there), or null. */
    @Nullable Component detailOfWorld(int world) {
        return host.detail(savedOfWorld(world));
    }

    /** The host's channel paint for world side {@code world} (see {@link Host#paint}), or null. */
    int @Nullable [] paintOfWorld(int world) {
        return host.paint(savedOfWorld(world));
    }

    /**
     * The square for the 3D view (the flat drawing sits in its middle): {@link SidesLayout#INLINE} unless set; the Sides
     * window sets {@link SidesLayout#WINDOW}. Set before building.
     */
    public SidesPicker sceneSize(int size) {
        this.square = size;
        return this;
    }

    /** The drawing's square (#564: {@link SidesLayout}): the 3D view's when there is one, never smaller than the flat drawing. */
    public int square() {
        return scene == null ? iso.size : Math.max(square > 0 ? square : SidesLayout.INLINE, iso.size);
    }

    /** #564: the block's theme colour (the view's edge). */
    int frameColour() {
        return look.frame().getAsInt();
    }

    public boolean hasScene() {
        return scene != null;
    }

    /**
     * Select mode (#185): a click on a face or a row picks that side ({@code pick} gets the saved side) instead of
     * stepping its state, and the picked side ({@code picked}, -1 for none) is marked on the face and in the list. The
     * screen shows the side's settings itself (the Weave I/O and Weave Tap).
     */
    public SidesPicker select(IntSupplier picked, IntConsumer pick) {
        this.picked = picked;
        this.onPick = pick;
        return this;
    }

    public boolean selecting() {
        return picked != null;
    }

    /** The picked side's world side in select mode, else -1. */
    int pickedWorld() {
        int s = picked == null ? -1 : picked.getAsInt();
        return s < 0 || s > 5 ? -1 : worldOf(s);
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
        return layout == Layout.FULL ? SidesLayout.fullWidth(square()) : square();
    }

    public int height(Layout layout) {
        return layout == Layout.FULL ? SidesLayout.fullHeight(square()) : SidesLayout.drawingHeight(square(), legend);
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

    /** The saved side of world side {@code world}. */
    int savedOfWorld(int world) {
        return relativeSides ? SideFrame.relative(world, facing.getAsInt()) : world;
    }

    /** The world side of saved side {@code side}. */
    int worldOf(int side) {
        return relativeSides ? SideFrame.world(side, facing.getAsInt()) : side;
    }

    /** The state of world side {@code world}. */
    SideControl.Mode modeOfWorld(int world) {
        return mode(savedOfWorld(world));
    }

    void say(Component message) {
        host.say(message);
    }

    /** A saved side's warning (#182): it moves something, the block there takes no part. */
    private boolean warns(int side) {
        return scene != null && scene.warns(worldOf(side));
    }

    // ------------------------------------------------------------------ drawing

    /** Draws at (x, y); {@code w} is the full layout's width (at least {@link #width}). Mouse at (mx, my) for row hover. */
    public void draw(GuiRender r, double x, double y, double w, double mx, double my, Layout layout) {
        ox = x;
        oy = y;
        ow = Math.max(w, width(layout));
        drawn = layout;
        int sq = square();
        dx = x + (sq - iso.size) / 2.0;
        dy = y + (sq - iso.size) / 2.0;
        sceneOn = scene != null && scene.usable(sq);
        if (scene != null) scene.markWorld();
        int hoverRow = -1;
        if (sceneOn) {
            if (layout == Layout.FULL) {
                double lx = x + sq + 4;
                int k = (int) Math.floor((my - y - 4) / ROW);
                if (mx >= lx && mx < x + ow && k >= 0 && k < 6 && (my - y - 4) - k * ROW < ROW_H) hoverRow = order()[k];
            } else if (pointed != null) {
                int p = pointed.getAsInt();
                hoverRow = p >= 0 && p < 6 ? p : -1;
            }
            scene.pointAt(hoverRow < 0 ? -1 : worldOf(hoverRow));
            scene.draw(r, x, y, sq, mx, my);
        } else {
            double hw = halfWidth.getAsDouble();
            // #564: the flat fallback sits in the same framed square as the 3D view
            SidesStage.backdrop(r, x, y, sq, com.brandon3055.brandonscore.BCConfig.darkMode);
            // #208: each name's width first: the arrows end short of the names
            for (int rel = 0; rel < SideFrame.COUNT; rel++) nameW[rel] = r.font().width(labelText(rel));
            look.box().paint(r, dx, dy, iso, hw);
            for (int pass = 0; pass < 2; pass++)
                for (int rel = 0; rel < SideFrame.COUNT; rel++)
                    if (SideFrame.hidden(rel) == (pass == 0)) arrow(r, rel, mode(sideAt(rel)), hw);
            // #208 (#211): the names last, so no arrow line strikes through them
            for (int rel = 0; rel < SideFrame.COUNT; rel++) label(r, rel, hw);
            SidesStage.edge(r, x, y, sq, frameColour());
        }
        double gx, gy;
        if (layout == Layout.FULL) {
            double lx = x + sq + 4, lw = ow - sq - 4;
            int[] order = order();
            // #288: one set of columns for every row (widest name, widest word, a "!" column when a row warns), so a long
            // detail is cut alike on each row and the "!" keeps a gap to it
            int widestName = 0, widestWord = 0;
            boolean anyWarn = false;
            for (int side : order) {
                widestName = Math.max(widestName, r.font().width(name(side).getString()));
                anyWarn |= warns(side);
            }
            for (SideControl.Mode m : control.modes()) widestWord = Math.max(widestWord, r.font().width(host.word(m).getString()));
            int warnW = r.font().width("!");
            SideRowFit.Columns cols = SideRowFit.of((int) lw, 10, widestName, widestWord, warnW, anyWarn);
            for (int k = 0; k < order.length; k++) {
                int side = order[k];
                SideControl.Mode m = mode(side);
                double ry = y + 4 + k * ROW;
                boolean hv = mx >= lx && mx < lx + lw && my >= ry && my < ry + ROW_H;
                boolean pk = picked != null && picked.getAsInt() == side;
                r.rect(lx, ry, lw, ROW_H, hv || pk ? look.hover().getAsInt() : k % 2 == 0 ? look.row().getAsInt() : look.rowAlt().getAsInt());
                if (pk) r.rect(lx, ry, 2, ROW_H, 0xFF46B35A); // #185: the picked side, marked by more than its fill
                else if (hv) r.rect(lx, ry, 1, ROW_H, look.accent().getAsInt());
                r.rect(lx + 3, ry + 4, 4, 4, m.colour);
                String word = host.word(m).getString();
                int wordW = r.font().width(word);
                String nm = name(side).getString();
                r.drawString(nm, lx + 10, ry + 2, look.text().getAsInt(), false);
                String extra = compass(side);
                if (extra == null) {
                    Component d = host.detail(side);
                    extra = d == null ? null : d.getString();
                }
                if (extra != null && cols.detailW() > 8)
                    r.drawString(Texts.trim(r.font(), extra, cols.detailW()), lx + cols.detailX(), ry + 2, look.dim().getAsInt(), false);
                r.drawString(word, lx + lw - SideRowFit.GAP - wordW, ry + 2, m.colour, false);
                if (warns(side)) r.drawString("!", lx + cols.warnX(), ry + 2, 0xFFE65A4A, false);
            }
            gx = lx;
            gy = y + 4 + 6 * ROW + 2;
        } else {
            gx = x;
            gy = y + sq + 1;
            if (!legend) return;
        }
        SidesStage.legend(r, gx, gy, control.modes(), m -> host.word(m).getString(), look.dim().getAsInt()); // #564: one legend
    }

    /** One side's arrow: In points into the block, Out away, Both both ways, Off a cross. Hidden sides are dashed. */
    private void arrow(GuiRender r, int rel, SideControl.Mode mode, double hw) {
        double[] a = iso.arrow(rel, hw, nameW[rel]), n = SidesIso.normal(rel);
        int col = mode.colour;
        boolean dashed = SideFrame.hidden(rel);
        if (mode == SideControl.Mode.OFF) {
            FlatButton.cross(r, dx + a[2] - 3.5, dy + a[3] - 3.5, 7, col); // #569: the HD cross, no shadow (was a small "✕")
        } else {
            line(r, dx + a[0], dy + a[1], dx + a[2], dy + a[3], col, dashed);
            if (mode.in()) head(r, dx + a[0], dy + a[1], -n[0], -n[1], col);
            if (mode.out()) head(r, dx + a[2], dy + a[3], n[0], n[1], col);
        }
    }

    /** One side's name at its arrow's end, on a small backing in the list colour so a crossing line stays under it. */
    private void label(GuiRender r, int rel, double hw) {
        String name = labelText(rel);
        double[] l = iso.label(rel, hw, nameW[rel]);
        double w = nameW[rel], lx = dx + l[0] - w / 2.0, ly = dy + l[1] - 4;
        r.rect(lx - 1, ly - 1, w + 2, 10, (look.row().getAsInt() & 0x00FFFFFF) | 0xC0000000);
        r.drawString(name, lx, ly, look.text().getAsInt(), false);
    }

    /** The name shown at a relative side's arrow: the word, or its letter on a small drawing. */
    private String labelText(int rel) {
        int side = sideAt(rel);
        return iso.shortNames() ? letter(side) : name(side).getString();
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
        int sq = square();
        if (sceneOn && x >= 0 && x < sq && y >= 0 && y < sq) {
            int w = scene.sideUnder(mx, my);
            return w < 0 ? -1 : savedOfWorld(w);
        }
        double fx = mx - dx, fy = my - dy;
        if (!sceneOn && fx >= 0 && fx < iso.size && fy >= 0 && fy < iso.size) {
            int rel = iso.pick(fx, fy, halfWidth.getAsDouble(), nameW);
            return rel < 0 ? -1 : sideAt(rel);
        }
        if (drawn == Layout.FULL) {
            double lx = sq + 4;
            int k = (int) Math.floor((y - 4) / ROW);
            if (x >= lx && x < ow && k >= 0 && k < 6 && (y - 4) - k * ROW < ROW_H) return order()[k];
        }
        return -1;
    }

    private boolean onDrawing(double mx, double my) {
        double x = mx - ox, y = my - oy;
        int sq = square();
        return x >= 0 && x < sq && y >= 0 && y < sq;
    }

    private boolean onLegend(double mx, double my) {
        if (!legend && drawn != Layout.FULL) return false;
        double y = my - oy;
        int sq = square();
        if (drawn == Layout.FULL) return mx - ox >= sq + 4 && mx - ox < ow && y >= 4 + 6 * ROW && y < 4 + 6 * ROW + 2 + LEGEND_H;
        return mx - ox >= 0 && mx - ox < sq && y >= sq && y < sq + 1 + LEGEND_H;
    }

    /** The tooltip at (mx, my), or null away from the picker. */
    public @Nullable List<Component> tooltip(double mx, double my) {
        if (sceneOn) {
            List<Component> b = scene.buttonTip(mx, my);
            if (b != null) return b;
        }
        int side = sideUnder(mx, my);
        if (side >= 0) {
            SideControl.Mode m = mode(side);
            List<Component> t = new ArrayList<>();
            t.add(fullName(side));
            t.add(host.word(m).append(": ").append(host.info(m)).withStyle(ChatFormatting.GOLD));
            Component d = host.detail(side);
            if (d != null) t.add(d.copy().withStyle(ChatFormatting.GRAY));
            if (warns(side)) t.add(Component.literal("! ").append(scene.warning(worldOf(side))).withStyle(ChatFormatting.RED));
            for (Component c : host.notes()) t.add(c.copy().withStyle(ChatFormatting.GRAY));
            t.addAll(ScreenKit.hints(selecting() ? KeyHints.of().click(P + "hint.pick") : KeyHints.cycle()));
            return t;
        }
        if (onDrawing(mx, my) && sceneOn) {
            List<Component> t = new ArrayList<>(List.of(tr("drawing"), tr("scene.info").withStyle(ChatFormatting.GRAY)));
            for (Component c : host.notes()) t.add(c.copy().withStyle(ChatFormatting.GRAY));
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
        if (sceneOn && onDrawing(mx, my)) {
            // the 3D view: right-click changes now; left starts a drag or a click, decided on release
            if (button == 1) {
                int side = sideUnder(mx, my);
                if (side >= 0) cycle(side, true);
                return true;
            }
            pressedScene = button == 0 && scene.press(mx, my, button);
            return pressedScene;
        }
        pressedScene = false;
        int side = sideUnder(mx, my);
        if (side >= 0) {
            cycle(side, button == 1);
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

    private void cycle(int side, boolean back) {
        if (SideSelect.action(selecting(), back ? 1 : 0) == SideSelect.Action.PICK) {
            onPick.accept(side);
            host.say(tr("picked", name(side)));
            return;
        }
        int to = control.next(host.code(side), back);
        if (host.change(side, to, back)) host.say(changed(name(side), control.mode(to)));
    }

    /** The mouse moved (the 3D view turns while dragged). */
    public void mouseMoved(double mx, double my) {
        if (scene != null) scene.moved(mx, my);
    }

    /** A mouse button was let go: a click on a face of the 3D view (no drag) changes that side. True when it did. */
    public boolean release(double mx, double my, int button) {
        if (scene == null || button != 0) return false;
        int w = scene.release(mx, my);
        if (w < 0) return false;
        cycle(savedOfWorld(w), false);
        return true;
    }

    /** The mouse wheel over the 3D view zooms it. */
    public boolean scroll(double mx, double my, double amount) {
        return sceneOn && scene.scroll(mx, my, amount);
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
                if (!picker.pressedScene) UiSounds.Client.click();
                return true;
            }
            return false;
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            picker.mouseMoved(mouseX, mouseY);
            super.mouseMoved(mouseX, mouseY);
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button, boolean consumed) {
            // always, so a drag that ends outside still stops
            if (picker.release(mouseX, mouseY, button)) UiSounds.Client.click();
            return super.mouseReleased(mouseX, mouseY, button, consumed);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            return isMouseOver() && picker.scroll(mouseX, mouseY, scrollY);
        }
    }
}
