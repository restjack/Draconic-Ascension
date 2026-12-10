package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import dev.restjack.draconicascension.ScreenConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 3D sides view (#182): the real block and its real neighbours, turned with the mouse, in the sides picker's drawing
 * square. The block in the middle is solid; the neighbours are see-through, a little dimmer and spread out a little, so
 * a beam between them shows which way things go. A side that moves something gets a wash in its colour with In / Out
 * arrows; an Off side shows the block as it is. Clicking a face changes that side ({@link SidesPicker} does the rest, as
 * for the flat drawing). Drag: turn (it eases to a stop). Wheel: zoom.
 * <p>
 * The look: a soft backdrop (lighter in the middle), a faint shadow under the blocks, a 3/4 start view zoomed so the
 * block and its neighbours fit. Pointing at a face lightens it and names it ("East · Chest"); the picked side glows in
 * its colour. Corner bar: reset, fit, neighbours, beams, and "follow" (turn to the row the mouse points at in a list;
 * off by default, saved per player as {@code sidesFollow}). A click on a row still turns to it.
 * <p>
 * Used when the player's {@code sides3d} setting is on, the block is loaded and near, and the square is big enough
 * ({@link #MIN_SIZE}); otherwise the picker draws its flat drawing. Client only.
 */
public final class SidesScene {
    private static final String P = "ui.draconicascension.sides.scene.";
    /** Smaller squares get the flat drawing. */
    static final int MIN_SIZE = 88;
    /** The see-through neighbours' alpha (the renderer also dims them a little). */
    private static final float GHOST = 0.42F;
    /** Corner buttons: size, gap, and the bar's padding. */
    private static final int BTN = 12, GAP = 1, PAD = 2;
    private static final int B_RESET = 0, B_FIT = 1, B_NEIGHBOURS = 2, B_BEAMS = 3, B_FOLLOW = 4, BUTTONS = 5;
    private static final int WARN = 0xFFE65A4A;
    /** The picked side's glow when it has no colour of its own (#185): the picker's green, as on its list row. */
    private static final int PICKED = 0xFF46B35A;
    /** The view stays this close to the block (a remote screen falls back to the flat drawing). */
    private static final double REACH_SQ = 64 * 64;
    /** "Drag to turn · click a face" fades out over this long after the first drag or click. */
    private static final long HINT_FADE_MS = 600;
    /** When the first drag or click was (once a game: the hint is learnt), -1 before. */
    private static long hintGoneAt = -1;

    private final SidesPicker picker;
    private final Supplier<BlockPos> pos;
    private final Supplier<SidesNet.Flow> flowOf;
    final SceneView view = new SceneView();
    private boolean neighbours = true, beams = true;
    private boolean started;
    /** The picked side last frame: a new pick (a click on a list row) turns the view to it. */
    private int lastPicked = -2;

    // the last draw (for hits)
    private double ox, oy, size;
    private int hoverSide = -1;
    /** A side the list points at (lights its face; turns the view only with "follow" on). */
    private int listSide = -1;
    // mouse drag
    private boolean pressed, dragged;
    private double pressX, pressY, lastX, lastY;

    /** #182 step 7: the real block's faces take the sides' colours while this is drawn and 5 s after. */
    void markWorld() {
        BlockPos p = pos.get();
        if (p == null) return;
        int[] argb = new int[6];
        for (int w = 0; w < 6; w++) {
            SideControl.Mode m = picker.modeOfWorld(w);
            int[] paint = picker.paintOfWorld(w);
            if (paint != null) argb[w] = paint[0] >= 0 ? 0xFF000000 | paint[0] : paint[1] >= 0 ? 0xFF000000 | paint[1] : 0;
            else argb[w] = m == SideControl.Mode.OFF ? 0 : m.colour;
        }
        LocateMarks.sides(p, argb);
    }

    SidesScene(SidesPicker picker, Supplier<BlockPos> pos, Supplier<SidesNet.Flow> flow) {
        this.picker = picker;
        this.pos = pos;
        this.flowOf = flow;
    }

    // ------------------------------------------------------------------ when to use it

    /** On for this player ({@code sides3d}), the block loaded and near, and a square big enough. */
    boolean usable(double square) {
        if (square < MIN_SIZE || !ScreenConfig.sides3d()) return false;
        BlockPos p = pos.get();
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (p == null || level == null || mc.player == null || !level.isLoaded(p)) return false;
        if (mc.player.distanceToSqr(p.getCenter()) > REACH_SQ) return false;
        return !level.getBlockState(p).isAir();
    }

    // ------------------------------------------------------------------ neighbour storage bits (SidesNet)

    private record Bits(int bits, long at) {}

    private static final Map<Long, Bits> BITS = new HashMap<>();
    private static final Map<Long, Long> ASKED = new HashMap<>();

    /** SidesNet's answer (client handler). */
    public static void receive(SidesNet.Answer a) {
        BITS.put(key(a.pos(), a.flow()), new Bits(a.bits(), System.currentTimeMillis()));
    }

    private static long key(BlockPos p, int flow) {
        return p.asLong() * 8 + flow;
    }

    /** The neighbour storage bits, or -1 while not known; asks the server about once a second. */
    private int bits(BlockPos p) {
        long k = key(p, flowOf.get().ordinal()), now = System.currentTimeMillis();
        Long asked = ASKED.get(k);
        if (asked == null || now - asked > 1000) {
            ASKED.put(k, now);
            var conn = Minecraft.getInstance().getConnection();
            if (conn != null && conn.hasChannel(SidesNet.Ask.TYPE)) ClientPacketDistributor.sendToServer(new SidesNet.Ask(p, flowOf.get().ordinal()));
        }
        Bits b = BITS.get(k);
        return b == null || now - b.at > 5000 ? -1 : b.bits;
    }

    /** Whether world side {@code w} needs a warning (its state moves something, the block there can't take part). */
    boolean warns(int world) {
        BlockPos p = pos.get();
        if (p == null) return false;
        int bits = bits(p);
        return bits >= 0 && SceneView.warns(picker.modeOfWorld(world), (bits & 1 << world) != 0);
    }

    /** The warning words for world side {@code w}: nothing there, or what is there takes no part. */
    Component warning(int world) {
        BlockPos p = pos.get();
        Level level = Minecraft.getInstance().level;
        BlockState st = p == null || level == null ? null : level.getBlockState(p.relative(Direction.from3DDataValue(world)));
        if (flowOf.get().self()) {
            BlockState self = p == null || level == null ? null : level.getBlockState(p);
            return Component.translatable(P + "warn.face", self == null ? Component.empty() : self.getBlock().getName());
        }
        String what = switch (flowOf.get()) {
            case ENERGY -> "energy";
            case FLUIDS -> "fluids";
            case REDSTONE -> "redstone";
            default -> "items";
        };
        if (st == null || st.isAir()) return Component.translatable(P + "warn.air");
        return Component.translatable(P + "warn." + what, st.getBlock().getName());
    }

    /** The neighbours there are (a bit per world side), for the fit zoom; 0 with neighbours hidden. */
    private int present() {
        Level level = Minecraft.getInstance().level;
        BlockPos p = pos.get();
        if (!neighbours || level == null || p == null) return 0;
        int mask = 0;
        for (int w = 0; w < 6; w++) if (!level.getBlockState(p.relative(Direction.from3DDataValue(w))).isAir()) mask |= 1 << w;
        return mask;
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the scene in the square at (x, y). Mouse at (mx, my) for hover. */
    void draw(GuiRender r, double x, double y, double s, double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        BlockPos p = pos.get();
        if (level == null || p == null) return;
        long now = System.currentTimeMillis();
        if (!started) {
            started = true;
            view.front(SidesPicker.towardViewer());
            view.fit(present());
        }
        int pw = picker.pickedWorld();
        if (pw != lastPicked) { // a pick from the list: turn to it if it is out of sight
            if (lastPicked != -2 && pw >= 0 && !view.faces(pw)) view.lookAt(pw, now);
            lastPicked = pw;
        }
        view.tick(now);
        ox = x;
        oy = y;
        size = s;
        double cx = x + s / 2, cy = y + s / 2;
        boolean dark = BCConfig.darkMode;

        r.pushScissorRect(x, y, s, s);
        try {
            backdrop(r, x, y, s, dark);
            hoverSide = inside(mx, my) && !onBar(mx, my) && !dragged ? view.pick(mx - cx, my - cy, s) : -1;
            floor(r, cx, cy, dark);

            // the parts: the block, and its neighbours behind / in front
            List<SidesSceneRender.Part> back = new ArrayList<>(), front = new ArrayList<>();
            if (neighbours) {
                for (int w = 0; w < 6; w++) {
                    BlockPos at = p.relative(Direction.from3DDataValue(w));
                    BlockState st = level.getBlockState(at);
                    if (st.isAir()) continue;
                    int[] d = SceneView.dir(w);
                    var part = new SidesSceneRender.Part(st, level.getBlockEntity(at), d[0] * SceneView.SPREAD, d[1] * SceneView.SPREAD, d[2] * SceneView.SPREAD);
                    (view.depth(w) > 0 ? front : back).add(part);
                }
            }
            Matrix4f model = new Matrix4f().scale((float) view.scale(s), (float) -view.scale(s), (float) view.scale(s))
                    .rotateX((float) Math.toRadians(view.pitch)).rotateY((float) Math.toRadians(view.yaw));

            picture(r, x, y, s, back, model, GHOST);
            if (beams) for (int w = 0; w < 6; w++) if (view.depth(w) <= 0) beam(r, cx, cy, w, now);
            picture(r, x, y, s, List.of(new SidesSceneRender.Part(level.getBlockState(p), level.getBlockEntity(p), 0, 0, 0)), model, 1);
            for (int w = 0; w < 6; w++) if (view.faces(w)) face(r, cx, cy, w, w == hoverSide, w == listSide);
            if (beams) for (int w = 0; w < 6; w++) if (view.depth(w) > 0) beam(r, cx, cy, w, now);
            picture(r, x, y, s, front, model, GHOST);
            if (hoverSide >= 0) tag(r, x, y, hoverSide);
            if (picker.selecting()) hint(r, x, y, s, now);
            buttons(r, mx, my);
        } finally {
            r.popScissor();
        }
    }

    /** One picture layer, then a new stratum so what follows draws over it. */
    private void picture(GuiRender r, double x, double y, double s, List<SidesSceneRender.Part> parts, Matrix4f model, float alpha) {
        if (parts.isEmpty()) return;
        GuiGraphicsExtractor ext = r.guiGraphicsWrapper();
        r.withExtraction(() -> ext.submitPictureInPictureRenderState(new SidesSceneRender.State((int) x, (int) y,
                (int) Math.ceil(x + s), (int) Math.ceil(y + s), List.copyOf(parts), new Matrix4f(model), alpha,
                new Matrix3x2f(ext.pose()), ext.peekScissorStack())));
        ext.nextStratum();
    }

    /** A soft backdrop: the theme's colour in the middle, fading to darker edges and corners. */
    private static void backdrop(GuiRender r, double x, double y, double s, boolean dark) {
        int mid = dark ? 0xFF383842 : 0xFFC2C4CC, side = dark ? 0xFF22222A : 0xFF9A9CA6, corner = dark ? 0xFF16161B : 0xFF80828C;
        double cx = x + s / 2, cy = y + s / 2;
        double[][] ring = {{x, y}, {cx, y}, {x + s, y}, {x + s, cy}, {x + s, y + s}, {cx, y + s}, {x, y + s}, {x, cy}};
        for (int k = 0; k < 8; k++) {
            double[] a = ring[k], b = ring[(k + 1) % 8];
            tri(r, cx, cy, mid, a[0], a[1], k % 2 == 0 ? corner : side, b[0], b[1], k % 2 == 0 ? side : corner);
        }
    }

    /** The floor at the block's foot: a faint shadow under the blocks, a faint grid, and N / E / S / W (and "You"). */
    private void floor(GuiRender r, double cx, double cy, boolean dark) {
        double fy = -0.52;
        // the shadow: a soft disc, darkest under the block
        double rad = neighbours ? 1.9 : 0.95;
        int core = dark ? 0x70000000 : 0x50000000;
        double[] c = view.project(0, fy, 0, size);
        int n = 24;
        for (int k = 0; k < n; k++) {
            double a0 = k * Math.PI * 2 / n, a1 = (k + 1) * Math.PI * 2 / n;
            double[] p0 = view.project(Math.cos(a0) * rad, fy, Math.sin(a0) * rad, size), p1 = view.project(Math.cos(a1) * rad, fy, Math.sin(a1) * rad, size);
            tri(r, cx + c[0], cy + c[1], core, cx + p0[0], cy + p0[1], 0, cx + p1[0], cy + p1[1], 0);
        }
        int col = dark ? 0x1CFFFFFF : 0x24000000;
        for (int k = -2; k <= 2; k++) {
            seg(r, cx, cy, new double[]{k + 0.5, fy, -2.5}, new double[]{k + 0.5, fy, 2.5}, col, 1);
            seg(r, cx, cy, new double[]{-2.5, fy, k + 0.5}, new double[]{2.5, fy, k + 0.5}, col, 1);
        }
        int text = dark ? 0xB0FFFFFF : 0xC0202020;
        int there = present();
        for (int w = SideFrame.NORTH; w <= SideFrame.EAST; w++) {
            int[] d = SceneView.dir(w);
            double out = (there & 1 << w) != 0 ? 2.9 : 2.25; // #194: past a neighbour, not on it
            label(r, cx, cy, d[0] * out, fy, d[2] * out, SidesPicker.worldLetter(w), text);
        }
        if (picker.selecting()) return; // #187: "You" read as a label of the block there; the select views leave it out
        int[] f = SceneView.dir(view.front());
        // beside the front's letter, a little toward the player's right
        int[] right = SceneView.dir(SideFrame.world(SideFrame.RIGHT, view.front()));
        label(r, cx, cy, f[0] * 2.25 + right[0] * 0.9, fy, f[2] * 2.25 + right[2] * 0.9,
                Component.translatable(P + "you").getString(), 0xFFFFD27A);
    }

    /** A compass letter on the floor, kept inside the view and clear of the corner bar. */
    private void label(GuiRender r, double cx, double cy, double x, double y, double z, String text, int col) {
        double[] q = view.project(x, y, z, size);
        double w = r.font().width(text), lx = cx + q[0] - w / 2.0, ly = cy + q[1] - 4;
        lx = Math.max(ox + 2, Math.min(ox + size - 2 - w, lx));
        ly = Math.max(oy + 2, Math.min(oy + size - 11, ly));
        double[] bar = bar();
        if (lx + w > bar[0] - 1 && ly < bar[1] + bar[3] + 1) lx = bar[0] - 2 - w; // never under the corner bar
        r.drawString(text, lx, ly, col, false);
    }

    /**
     * A side's face. A side that moves something: a wash in its colour (In and Out split corner to corner on Both),
     * arrows in for In and out for Out, a thin edge. An Off side: nothing, so the real block shows. Pointed at: lighter.
     * Picked: a soft glow in its colour. A warning: a red edge.
     */
    private void face(GuiRender r, double cx, double cy, int w, boolean hover, boolean listed) {
        double[][] q = view.face(w, 0, size);
        int[] paint = picker.paintOfWorld(w);
        int in, out;
        if (paint != null) {
            in = paint[0];
            out = paint[1];
        } else {
            SideControl.Mode m = picker.modeOfWorld(w);
            int c = m == SideControl.Mode.OFF ? -1 : m.colour & 0xFFFFFF;
            in = m.in() ? c : -1;
            out = m.out() ? c : -1;
        }
        boolean used = in >= 0 || out >= 0, picked = w == picker.pickedWorld();
        if (in >= 0 && out >= 0 && in != out) {
            tri(r, cx, cy, q[0], q[1], q[2], 0x90000000 | in);
            tri(r, cx, cy, q[0], q[2], q[3], 0x90000000 | out);
        } else if (used) quad(r, cx, cy, q, 0x90000000 | (in >= 0 ? in : out));
        if (hover || listed) quad(r, cx, cy, q, 0x40FFFFFF);
        if (picked) {
            int glow = in >= 0 ? in : out >= 0 ? out : PICKED & 0xFFFFFF;
            outline(r, cx, cy, q, 0x50000000 | glow, 4);
            outline(r, cx, cy, q, 0xFF000000 | glow, 1.5);
        } else if (warns(w)) outline(r, cx, cy, q, WARN, 1.5);
        else if (hover) outline(r, cx, cy, q, 0xC0FFFFFF, 1);
        else if (used) outline(r, cx, cy, q, 0x90000000, 1);
        if (!used) return;
        // chevrons near each edge: pointing to the middle for In, to the edge for Out
        double[][] spots = {{0, 0.34, 0, 1}, {0, -0.34, 0, -1}, {0.34, 0, 1, 0}, {-0.34, 0, -1, 0}};
        for (double[] sp : spots) {
            if (in >= 0) chevron(r, cx, cy, w, sp[0] * 0.8, sp[1] * 0.8, -sp[2], -sp[3], ink(in));
            if (out >= 0) chevron(r, cx, cy, w, sp[0] * 1.12, sp[1] * 1.12, sp[2], sp[3], ink(out));
        }
    }

    private static void outline(GuiRender r, double cx, double cy, double[][] q, int col, double width) {
        for (int k = 0; k < 4; k++) {
            double[] a = q[k], b = q[(k + 1) % 4];
            line(r, cx + a[0], cy + a[1], cx + b[0], cy + b[1], col, width, false);
        }
    }

    /** Black on a light colour, white on a dark one. */
    static int ink(int rgb) {
        int rr = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return 0.299 * rr + 0.587 * g + 0.114 * b > 150 ? 0xFF101010 : 0xFFFFFFFF;
    }

    private static void tri(GuiRender r, double cx, double cy, double[] a, double[] b, double[] c, int argb) {
        quad(r, cx, cy, new double[][]{a, b, c, c}, argb);
    }

    /** A triangle with a colour per corner (the backdrop, the shadow). */
    private static void tri(GuiRender r, double ax, double ay, int ca, double bx, double by, int cb, double qx, double qy, int cc) {
        boolean flip = (bx - ax) * (qy - ay) - (by - ay) * (qx - ax) > 0; // Brandon's Core's quads turn the other way
        float[] xs = flip ? new float[]{(float) ax, (float) qx, (float) qx, (float) bx} : new float[]{(float) ax, (float) bx, (float) qx, (float) qx};
        float[] ys = flip ? new float[]{(float) ay, (float) qy, (float) qy, (float) by} : new float[]{(float) ay, (float) by, (float) qy, (float) qy};
        r.colouredQuad(xs, ys, flip ? new int[]{ca, cc, cc, cb} : new int[]{ca, cb, cc, cc});
    }

    /** The pointed face's name and block ("East · Chest") on a small dark tag at the top left. */
    private void tag(GuiRender r, double x, double y, int w) {
        Component d = picker.detailOfWorld(w);
        String t = picker.nameOfWorld(w).getString() + (d == null || d.getString().isEmpty() ? "" : " · " + d.getString());
        int room = (int) (bar()[0] - x - 8);
        t = Texts.trim(r.font(), t, room);
        double tw = r.font().width(t);
        pill(r, x + 2, y + 2, tw + 6, 12, 0xC0101014);
        r.drawString(t, x + 5, y + 4, 0xFFFFFFFF, false);
    }

    /** #187: "Drag to turn" over "Click a face" at the foot of a select view; it fades out after the first drag or click. */
    private void hint(GuiRender r, double x, double y, double s, long now) {
        int a = hintGoneAt < 0 ? 255 : (int) (255 * (1 - (now - hintGoneAt) / (double) HINT_FADE_MS));
        if (a < 8) return;
        String t1 = Texts.trim(r.font(), Component.translatable(P + "hint").getString(), (int) s - 8);
        String t2 = Texts.trim(r.font(), Component.translatable(P + "hint2").getString(), (int) s - 8);
        double tw = Math.max(r.font().width(t1), r.font().width(t2));
        pill(r, x + (s - tw) / 2 - 4, y + s - 24, tw + 8, 22, (a * 0xB0 / 255) << 24 | 0x101014);
        r.drawString(t1, x + (s - r.font().width(t1)) / 2.0, y + s - 22, a << 24 | 0xFFD27A, false);
        r.drawString(t2, x + (s - r.font().width(t2)) / 2.0, y + s - 12, a << 24 | 0xFFD27A, false);
    }

    private static void markLearnt() {
        if (hintGoneAt < 0) hintGoneAt = System.currentTimeMillis();
    }

    /** A rect with its corners cut by one pixel (reads as rounded at GUI scale). */
    static void pill(GuiRender r, double x, double y, double w, double h, int col) {
        r.rect(x + 1, y, w - 2, h, col);
        r.rect(x, y + 1, 1, h - 2, col);
        r.rect(x + w - 1, y + 1, 1, h - 2, col);
    }

    /** A chevron on a face at (u, v) pointing along (du, dv). */
    private void chevron(GuiRender r, double cx, double cy, int w, double u, double v, double du, double dv, int col) {
        double len = 0.08, wid = 0.1;
        double bu = u - du * len, bv = v - dv * len, pu = -dv, pv = du;
        onFace(r, cx, cy, w, bu + pu * wid, bv + pv * wid, u, v, col);
        onFace(r, cx, cy, w, bu - pu * wid, bv - pv * wid, u, v, col);
    }

    private void onFace(GuiRender r, double cx, double cy, int w, double u0, double v0, double u1, double v1, int col) {
        double[] a = SceneView.onFace(w, u0, v0), b = SceneView.onFace(w, u1, v1);
        seg(r, cx, cy, a, b, col, 1.6);
    }

    /** The beam from a face to its neighbour: moving dashes the way things go; red and still when it warns. */
    private void beam(GuiRender r, double cx, double cy, int w, long now) {
        SideControl.Mode m = picker.modeOfWorld(w);
        BlockPos p = pos.get();
        Level level = Minecraft.getInstance().level;
        if (p == null || level == null || flowOf.get().self()) return; // a card's face pick: nothing goes to the neighbours
        boolean there = !level.getBlockState(p.relative(Direction.from3DDataValue(w))).isAir();
        boolean warn = warns(w);
        if (m == SideControl.Mode.OFF || (!there && !warn)) return;
        int[] d = SceneView.dir(w);
        double[] a = view.project(d[0] * 0.5, d[1] * 0.5, d[2] * 0.5, size);
        double[] b = view.project(d[0] * (SceneView.SPREAD - 0.5), d[1] * (SceneView.SPREAD - 0.5), d[2] * (SceneView.SPREAD - 0.5), size);
        double ax = cx + a[0], ay = cy + a[1], bx = cx + b[0], by = cy + b[1];
        double len = Math.hypot(bx - ax, by - ay);
        if (len < 2) return; // seen end-on
        if (warn) {
            line(r, ax, ay, bx, by, WARN, 2, true);
            return;
        }
        // dashes 4 on / 3 off, sliding out (Out) or in (In); Both: In and Out colours side by side
        double shift = (now % 700) / 700.0 * 7;
        double nx = -(by - ay) / len, ny = (bx - ax) / len;
        int[] paint = picker.paintOfWorld(w);
        if (paint != null) { // #187: the channel colours
            int in = paint[0], out = paint[1];
            if (in >= 0 && out >= 0) {
                dashes(r, ax + nx, ay + ny, bx + nx, by + ny, 0xFF000000 | out, shift);
                dashes(r, bx - nx, by - ny, ax - nx, ay - ny, 0xFF000000 | in, shift);
            } else if (out >= 0) dashes(r, ax, ay, bx, by, 0xFF000000 | out, shift);
            else if (in >= 0) dashes(r, bx, by, ax, ay, 0xFF000000 | in, shift);
            return;
        }
        if (m == SideControl.Mode.BOTH) {
            dashes(r, ax + nx, ay + ny, bx + nx, by + ny, SideControl.Mode.OUT.colour, shift);
            dashes(r, bx - nx, by - ny, ax - nx, ay - ny, SideControl.Mode.IN.colour, shift);
        } else if (m.out()) {
            dashes(r, ax, ay, bx, by, m.colour, shift);
        } else {
            dashes(r, bx, by, ax, ay, m.colour, shift);
        }
    }

    /** Dashes from (x0, y0) to (x1, y1), moving toward the end as {@code shift} grows. */
    private static void dashes(GuiRender r, double x0, double y0, double x1, double y1, int col, double shift) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        for (double t = shift - 7; t < len; t += 7) {
            double a = Math.max(0, t), b = Math.min(len, t + 4);
            if (b <= a) continue;
            line(r, x0 + (x1 - x0) * a / len, y0 + (y1 - y0) * a / len, x0 + (x1 - x0) * b / len, y0 + (y1 - y0) * b / len, col, 2, false);
        }
    }

    // ------------------------------------------------------------------ corner bar

    /** Reset, fit, neighbours, beams, follow. */
    /** #195: HD corner icons (tools/make_hd_icons.py), 20 px drawn at 10. */
    private static final String[] BTN_ICON = {"corner_reset", "corner_fit", "corner_neighbours", "corner_beams", "corner_follow"};
    private static final String[] BTN_KEY = {"reset", "fit", "neighbours", "beams", "follow"};

    /** The bar: x, y, width, height. */
    private double[] bar() {
        double h = PAD * 2 + BUTTONS * BTN + (BUTTONS - 1) * GAP, w = BTN + PAD * 2;
        return new double[]{ox + size - w - 2, oy + 2, w, h};
    }

    private double[] button(int i) {
        double[] b = bar();
        return new double[]{b[0] + PAD, b[1] + PAD + i * (BTN + GAP)};
    }

    private int buttonAt(double mx, double my) {
        for (int i = 0; i < BUTTONS; i++) {
            double[] b = button(i);
            if (mx >= b[0] && mx < b[0] + BTN && my >= b[1] && my < b[1] + BTN) return i;
        }
        return -1;
    }

    private boolean onBar(double mx, double my) {
        double[] b = bar();
        return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
    }

    /** Whether a toggle button is on (reset and fit are actions: never "on"). */
    private boolean on(int i) {
        return switch (i) {
            case B_NEIGHBOURS -> neighbours;
            case B_BEAMS -> beams;
            case B_FOLLOW -> ScreenConfig.sidesFollow();
            default -> false;
        };
    }

    private void buttons(GuiRender r, double mx, double my) {
        double[] bar = bar();
        pill(r, bar[0], bar[1], bar[2], bar[3], 0x90101014);
        int hv = buttonAt(mx, my);
        for (int i = 0; i < BUTTONS; i++) {
            double[] b = button(i);
            boolean toggle = i >= B_NEIGHBOURS, on = on(i);
            if (on) pill(r, b[0], b[1], BTN, BTN, 0xFF5568C8);
            if (hv == i) pill(r, b[0], b[1], BTN, BTN, 0x50FFFFFF);
            r.texRect(FlatButton.hdSprite(BTN_ICON[i]), b[0] + 1, b[1] + 1, BTN - 2, BTN - 2, !toggle || on ? 0xFFFFFFFF : 0xB0FFFFFF);
        }
    }

    // ------------------------------------------------------------------ hits and input

    boolean inside(double mx, double my) {
        return mx >= ox && mx < ox + size && my >= oy && my < oy + size;
    }

    /** The world side under the mouse on the last drawing, or -1. */
    int sideUnder(double mx, double my) {
        if (!inside(mx, my) || onBar(mx, my)) return -1;
        return view.pick(mx - (ox + size / 2), my - (oy + size / 2), size);
    }

    /** The list points at world side {@code w} (or -1): light its face; turn the view to it only with "follow" on. */
    void pointAt(int w) {
        if (w == listSide) return;
        listSide = w;
        if (w >= 0 && ScreenConfig.sidesFollow() && !view.faces(w)) view.lookAt(w, System.currentTimeMillis());
    }

    /** A tooltip for the corner buttons, else null. */
    @Nullable List<Component> buttonTip(double mx, double my) {
        if (!onBar(mx, my)) return null;
        int b = buttonAt(mx, my);
        if (b < 0) return List.of();
        String k = BTN_KEY[b];
        List<Component> t = new ArrayList<>(List.of(Component.translatable(P + k)));
        if (b >= B_NEIGHBOURS) t.add(Component.translatable(P + (on(b) ? "on" : "off")).withStyle(net.minecraft.ChatFormatting.GOLD));
        t.add(Component.translatable(P + k + ".info").withStyle(net.minecraft.ChatFormatting.GRAY));
        return t;
    }

    /** A press: a corner button acts now; on the scene it starts a drag (a click is decided on release). */
    boolean press(double mx, double my, int button) {
        if (!inside(mx, my)) return false;
        if (onBar(mx, my)) {
            int b = buttonAt(mx, my);
            if (b < 0) return true;
            String said = switch (b) {
                case B_NEIGHBOURS -> (neighbours = !neighbours) ? "neighbours.on" : "neighbours.off";
                case B_BEAMS -> (beams = !beams) ? "beams.on" : "beams.off";
                case B_FOLLOW -> {
                    boolean f = !ScreenConfig.sidesFollow();
                    ScreenConfig.setSidesFollow(f);
                    yield f ? "follow.on" : "follow.off";
                }
                case B_FIT -> {
                    view.fit(present());
                    yield "fit.done";
                }
                default -> {
                    view.reset();
                    yield "reset.done";
                }
            };
            picker.say(Component.translatable(P + said));
            UiSounds.Client.click();
            return true;
        }
        pressed = true;
        dragged = false;
        pressX = lastX = mx;
        pressY = lastY = my;
        return true;
    }

    void moved(double mx, double my) {
        if (!pressed) return;
        if (!dragged && Math.hypot(mx - pressX, my - pressY) > 3) {
            dragged = true;
            markLearnt();
        }
        if (dragged) view.drag(mx - lastX, my - lastY, System.currentTimeMillis());
        lastX = mx;
        lastY = my;
    }

    /** The release: the world side clicked (no drag), or -1. A drag lets the view glide to a stop. */
    int release(double mx, double my) {
        if (!pressed) return -1;
        pressed = false;
        boolean wasDrag = dragged;
        dragged = false;
        if (wasDrag) {
            view.letGo(System.currentTimeMillis());
            return -1;
        }
        int w = sideUnder(mx, my);
        if (w >= 0) markLearnt();
        return w;
    }

    boolean scroll(double mx, double my, double amount) {
        if (!inside(mx, my)) return false;
        view.scroll(amount);
        return true;
    }

    void resetView() {
        view.reset();
    }

    // ------------------------------------------------------------------ flat helpers

    private void seg(GuiRender r, double cx, double cy, double[] a, double[] b, int col, double w) {
        double[] p = view.project(a[0], a[1], a[2], size), q = view.project(b[0], b[1], b[2], size);
        line(r, cx + p[0], cy + p[1], cx + q[0], cy + q[1], col, w, false);
    }

    private static void quad(GuiRender r, double cx, double cy, double[][] q, int argb) {
        float[] xs = new float[4], ys = new float[4];
        double area = 0;
        for (int k = 0; k < 4; k++) area += q[k][0] * q[(k + 1) % 4][1] - q[(k + 1) % 4][0] * q[k][1];
        for (int k = 0; k < 4; k++) {
            int j = area > 0 ? 3 - k : k;
            xs[k] = (float) (cx + q[j][0]);
            ys[k] = (float) (cy + q[j][1]);
        }
        r.colouredQuad(xs, ys, new int[]{argb, argb, argb, argb});
    }

    /** A line {@code w} pixels wide, as a thin quad (Brandon's renderer has no lines); dashed: 3 on, 2 off. */
    static void line(GuiRender r, double x0, double y0, double x1, double y1, int col, double w, boolean dashed) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        if (len < 0.01) return;
        if (!dashed) {
            bar(r, x0, y0, x1, y1, len, col, w);
            return;
        }
        for (double t = 0; t < len; t += 5) {
            double e = Math.min(len, t + 3);
            bar(r, x0 + (x1 - x0) * t / len, y0 + (y1 - y0) * t / len, x0 + (x1 - x0) * e / len, y0 + (y1 - y0) * e / len, e - t, col, w);
        }
    }

    private static void bar(GuiRender r, double x0, double y0, double x1, double y1, double len, int col, double w) {
        double nx = -(y1 - y0) / len * w / 2, ny = (x1 - x0) / len * w / 2;
        // the same turning as Brandon's Core's quads (see quad)
        double[][] q = {{x0 + nx, y0 + ny}, {x1 + nx, y1 + ny}, {x1 - nx, y1 - ny}, {x0 - nx, y0 - ny}};
        quad(r, 0, 0, q, col);
    }
}
