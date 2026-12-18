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
 * #564: the backdrop, the edge in the block's theme colour, the floor, the bar and the tag are {@link SidesStage}'s,
 * shared with the Quarry's multiblock view ({@link MultiblockSides}) and the flat drawing, so every sides view looks alike.
 * <p>
 * Used when the player's {@code sides3d} setting is on, the block is loaded and near, and the square is big enough
 * ({@link #MIN_SIZE}); otherwise the picker draws its flat drawing. Client only.
 */
public final class SidesScene {
    private static final String P = "ui.draconicascension.sides.scene.";
    /** Smaller squares get the flat drawing (every square of {@link SidesLayout} is bigger). */
    static final int MIN_SIZE = 88;
    /** The see-through neighbours' alpha (the renderer also dims them a little). */
    private static final float GHOST = 0.42F;
    private static final int B_FIT = SidesStage.B_FIT, B_NEIGHBOURS = SidesStage.B_NEIGHBOURS, B_BEAMS = SidesStage.B_BEAMS,
            B_FOLLOW = SidesStage.B_FOLLOW;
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
    /** #564: the shared corner bar. */
    private final SidesStage.Bar bar = new SidesStage.Bar(this::on, b -> true);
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
        BITS.put(key(a.pos(), a.flow()), new Bits(a.bits(), ScreenClock.millis()));
    }

    private static long key(BlockPos p, int flow) {
        return p.asLong() * 8 + flow;
    }

    /** The neighbour storage bits, or -1 while not known; asks the server about once a second. */
    private int bits(BlockPos p) {
        long k = key(p, flowOf.get().ordinal()), now = ScreenClock.millis();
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
        long now = ScreenClock.millis();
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

        bar.place(x, y, s);
        r.pushScissorRect(x, y, s, s);
        try {
            SidesStage.backdrop(r, x, y, s, dark); // #564: the one backdrop (and the edge, last)
            hoverSide = inside(mx, my) && !onBar(mx, my) && !dragged ? view.pick(mx - cx, my - cy, s) : -1;
            floor(r, dark);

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
            bar.draw(r, mx, my);
            SidesStage.edge(r, x, y, s, picker.frameColour());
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

    /** The floor at the block's foot (#564: {@link SidesStage#floor}); compass letters past a neighbour, not on it (#194). */
    private void floor(GuiRender r, boolean dark) {
        int there = present();
        double[] out = new double[6];
        for (int w = 0; w < 6; w++) out[w] = (there & 1 << w) != 0 ? 2.9 : 2.25;
        // #187: "You" read as a label of the block there; the select views leave it out
        SidesStage.floor(r, view, ox, oy, size, dark, -0.52, neighbours ? 1.9 : 0.95, 2, out, picker.selecting() ? -1 : view.front());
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

    /** The pointed face's name and block ("East · Chest") on a small dark tag at the top left. */
    private void tag(GuiRender r, double x, double y, int w) {
        Component d = picker.detailOfWorld(w);
        SidesStage.tag(r, x, y, size, picker.nameOfWorld(w).getString() + (d == null || d.getString().isEmpty() ? "" : " · " + d.getString()));
    }

    /** #187: "Drag to turn" over "Click a face" at the foot of a select view; it fades out after the first drag or click. */
    private void hint(GuiRender r, double x, double y, double s, long now) {
        int a = hintGoneAt < 0 ? 255 : (int) (255 * (1 - (now - hintGoneAt) / (double) HINT_FADE_MS));
        if (a < 8) return;
        String t1 = Texts.trim(r.font(), Component.translatable(P + "hint").getString(), (int) s - 8);
        String t2 = Texts.trim(r.font(), Component.translatable(P + "hint2").getString(), (int) s - 8);
        double tw = Math.max(r.font().width(t1), r.font().width(t2));
        SidesStage.pill(r, x + (s - tw) / 2 - 4, y + s - 24, tw + 8, 22, (a * 0xB0 / 255) << 24 | 0x101014);
        r.drawString(t1, x + (s - r.font().width(t1)) / 2.0, y + s - 22, a << 24 | 0xFFD27A, false);
        r.drawString(t2, x + (s - r.font().width(t2)) / 2.0, y + s - 12, a << 24 | 0xFFD27A, false);
    }

    private static void markLearnt() {
        if (hintGoneAt < 0) hintGoneAt = ScreenClock.millis();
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

    // ------------------------------------------------------------------ corner bar (#564: SidesStage.Bar)

    private boolean onBar(double mx, double my) {
        return bar.over(mx, my);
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
        if (w >= 0 && ScreenConfig.sidesFollow() && !view.faces(w)) view.lookAt(w, ScreenClock.millis());
    }

    /** A tooltip for the corner buttons, else null. */
    @Nullable List<Component> buttonTip(double mx, double my) {
        return bar.tip(mx, my);
    }

    /** A press: a corner button acts now; on the scene it starts a drag (a click is decided on release). */
    boolean press(double mx, double my, int button) {
        if (!inside(mx, my)) return false;
        if (onBar(mx, my)) {
            int b = bar.pressed(mx, my);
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
        if (dragged) view.drag(mx - lastX, my - lastY, ScreenClock.millis());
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
            view.letGo(ScreenClock.millis());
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

    // ------------------------------------------------------------------ flat helpers (#564: SidesStage)

    private static void quad(GuiRender r, double cx, double cy, double[][] q, int argb) {
        SidesStage.quad(r, cx, cy, q, argb);
    }

    static void line(GuiRender r, double x0, double y0, double x1, double y1, int col, double w, boolean dashed) {
        SidesStage.line(r, x0, y0, x1, y1, col, w, dashed);
    }

    private void seg(GuiRender r, double cx, double cy, double[] a, double[] b, int col, double w) {
        double[] p = view.project(a[0], a[1], a[2], size), q = view.project(b[0], b[1], b[2], size);
        line(r, cx + p[0], cy + p[1], cx + q[0], cy + q[1], col, w, false);
    }
}
