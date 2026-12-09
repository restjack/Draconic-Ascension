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
 * square. The block in the middle is solid; the neighbours are see-through and spread out a little, so a beam between
 * them shows which way things go. Each side of the block in view gets a wash in its state's colour with In / Out arrows;
 * clicking a face changes that side ({@link SidesPicker} does the rest, as for the flat drawing). Drag: turn. Wheel:
 * zoom. Corner buttons: neighbours on / off, beams on / off, reset.
 * <p>
 * Used when the player's {@code sides3d} setting is on, the block is loaded and near, and the square is big enough
 * ({@link #MIN_SIZE}); otherwise the picker draws its flat drawing. Client only.
 */
public final class SidesScene {
    private static final String P = "ui.draconicascension.sides.scene.";
    /** Smaller squares get the flat drawing. */
    static final int MIN_SIZE = 88;
    /** The see-through neighbours' alpha. */
    private static final float GHOST = 0.42F;
    /** Corner buttons. */
    private static final int BTN = 10;
    private static final int B_NEIGHBOURS = 0, B_BEAMS = 1, B_RESET = 2;
    private static final int WARN = 0xFFE65A4A;
    /** The picked side's outline in select mode (#185): the picker's green, as on its list row. */
    private static final int PICKED = 0xFF46B35A;
    /** The view stays this close to the block (a remote screen falls back to the flat drawing). */
    private static final double REACH_SQ = 64 * 64;

    private final SidesPicker picker;
    private final Supplier<BlockPos> pos;
    private final Supplier<SidesNet.Flow> flowOf;
    final SceneView view = new SceneView();
    private boolean neighbours = true, beams = true;
    private boolean started;

    // the last draw (for hits)
    private double ox, oy, size;
    private int hoverSide = -1;
    /** A side the list points at (lights its face, turns the view). */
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

    // ------------------------------------------------------------------ drawing

    /** Draws the scene in the square at (x, y). Mouse at (mx, my) for hover. */
    void draw(GuiRender r, double x, double y, double s, double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        BlockPos p = pos.get();
        if (level == null || p == null) return;
        if (!started) {
            started = true;
            view.front(SidesPicker.towardViewer());
        }
        long now = System.currentTimeMillis();
        view.tick(now);
        ox = x;
        oy = y;
        size = s;
        double cx = x + s / 2, cy = y + s / 2;
        boolean dark = BCConfig.darkMode;

        r.rect(x, y, s, s, dark ? 0xFF1E1E22 : 0xFF8E8E92);
        r.pushScissorRect(x, y, s, s);
        try {
            hoverSide = inside(mx, my) && !onButton(mx, my) && !dragged ? view.pick(mx - cx, my - cy, s) : -1;
            int lit = hoverSide >= 0 ? hoverSide : listSide;
            floor(r, cx, cy, dark);

            // the parts: the block, and its neighbours behind / in front
            List<SidesSceneRender.Part> back = new ArrayList<>(), front = new ArrayList<>();
            if (neighbours) {
                for (int w = 0; w < 6; w++) {
                    if (w == lit) continue; // the side being pointed at: its neighbour steps aside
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
            boolean full = level.getBlockState(p).isCollisionShapeFullBlock(level, p);
            for (int w = 0; w < 6; w++) if (view.faces(w)) face(r, cx, cy, w, w == lit, full);
            if (beams) for (int w = 0; w < 6; w++) if (view.depth(w) > 0) beam(r, cx, cy, w, now);
            picture(r, x, y, s, front, model, GHOST);
            if (picker.selecting()) hint(r, x, y, s, dark);
            buttons(r, x, y, s, mx, my);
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

    /** The floor grid at the block's foot, under everything, with N / E / S / W and "You" on the side facing the player. */
    private void floor(GuiRender r, double cx, double cy, boolean dark) {
        double fy = -0.52;
        int col = dark ? 0x30FFFFFF : 0x38000000;
        for (int k = -2; k <= 2; k++) {
            seg(r, cx, cy, new double[]{k + 0.5, fy, -2.5}, new double[]{k + 0.5, fy, 2.5}, col, 1);
            seg(r, cx, cy, new double[]{-2.5, fy, k + 0.5}, new double[]{2.5, fy, k + 0.5}, col, 1);
        }
        int text = dark ? 0xD0FFFFFF : 0xD0202020;
        for (int w = SideFrame.NORTH; w <= SideFrame.EAST; w++) {
            int[] d = SceneView.dir(w);
            label(r, cx, cy, d[0] * 2.25, fy, d[2] * 2.25, SidesPicker.worldLetter(w), text);
        }
        if (picker.selecting()) return; // #187: "You" read as a label of the block there; the select views leave it out
        int[] f = SceneView.dir(view.front());
        // beside the front's letter, a little toward the player's right
        int[] right = SceneView.dir(SideFrame.world(SideFrame.RIGHT, view.front()));
        label(r, cx, cy, f[0] * 2.25 + right[0] * 0.9, fy, f[2] * 2.25 + right[2] * 0.9,
                Component.translatable(P + "you").getString(), 0xFFFFD27A);
    }

    private void label(GuiRender r, double cx, double cy, double x, double y, double z, String text, int col) {
        double[] q = view.project(x, y, z, size);
        r.drawString(text, cx + q[0] - r.font().width(text) / 2.0, cy + q[1] - 4, col, false);
    }

    /** A side's face: the wash, its arrows, an outline (white when pointed at; dashed for a block smaller than a cube). */
    private void face(GuiRender r, double cx, double cy, int w, boolean lit, boolean full) {
        SideControl.Mode m = picker.modeOfWorld(w);
        double[][] q = view.face(w, 0, size);
        int[] paint = picker.paintOfWorld(w);
        if (paint != null) {
            channelFace(r, cx, cy, w, q, paint, lit, full);
            return;
        }
        int c = m.colour;
        quad(r, cx, cy, q, (m == SideControl.Mode.OFF ? 0x38 : 0x48) << 24 | (c & 0xFFFFFF));
        boolean picked = w == picker.pickedWorld(); // #185: select mode marks the picked side
        int edge = lit ? 0xFFFFFFFF : picked ? PICKED : (warns(w) ? WARN : c);
        for (int k = 0; k < 4; k++) {
            double[] a = q[k], b = q[(k + 1) % 4];
            if (full || lit || picked) line(r, cx + a[0], cy + a[1], cx + b[0], cy + b[1], edge, lit || picked ? 2 : 1, false);
            else line(r, cx + a[0], cy + a[1], cx + b[0], cy + b[1], edge, 1, true);
        }
        int ac = m == SideControl.Mode.OFF ? 0xD0DDDDDD : 0xFF000000 | c;
        if (m == SideControl.Mode.OFF) {
            onFace(r, cx, cy, w, -0.14, -0.14, 0.14, 0.14, ac);
            onFace(r, cx, cy, w, -0.14, 0.14, 0.14, -0.14, ac);
            return;
        }
        // chevrons near each edge: pointing to the middle for In, to the edge for Out
        double[][] spots = {{0, 0.34, 0, 1}, {0, -0.34, 0, -1}, {0.34, 0, 1, 0}, {-0.34, 0, -1, 0}};
        for (double[] sp : spots) {
            if (m.in()) chevron(r, cx, cy, w, sp[0] * 0.8, sp[1] * 0.8, -sp[2], -sp[3], ac);
            if (m.out()) chevron(r, cx, cy, w, sp[0] * 1.12, sp[1] * 1.12, sp[2], sp[3], ac);
        }
    }

    /**
     * #187: a face in channel colours: the In colour, the Out colour, or both split corner to corner; white or black
     * arrows (whichever reads on the colour) point in for In and out for Out. An Off side gets a faint wash and a cross.
     */
    private void channelFace(GuiRender r, double cx, double cy, int w, double[][] q, int[] paint, boolean lit, boolean full) {
        int in = paint[0], out = paint[1];
        boolean picked = w == picker.pickedWorld();
        int edge = lit ? 0xFFFFFFFF : picked ? PICKED : warns(w) ? WARN : 0xFF000000;
        if (in < 0 && out < 0) {
            quad(r, cx, cy, q, 0x30FFFFFF);
            onFace(r, cx, cy, w, -0.14, -0.14, 0.14, 0.14, 0xD0DDDDDD);
            onFace(r, cx, cy, w, -0.14, 0.14, 0.14, -0.14, 0xD0DDDDDD);
        } else if (in >= 0 && out >= 0) {
            tri(r, cx, cy, q[0], q[1], q[2], 0xD0000000 | in);
            tri(r, cx, cy, q[0], q[2], q[3], 0xD0000000 | out);
        } else {
            quad(r, cx, cy, q, 0xD0000000 | (in >= 0 ? in : out));
        }
        for (int k = 0; k < 4; k++) {
            double[] a = q[k], b = q[(k + 1) % 4];
            line(r, cx + a[0], cy + a[1], cx + b[0], cy + b[1], edge, lit || picked ? 2 : 1, !(full || lit || picked));
        }
        double[][] spots = {{0, 0.34, 0, 1}, {0, -0.34, 0, -1}, {0.34, 0, 1, 0}, {-0.34, 0, -1, 0}};
        for (double[] sp : spots) {
            if (in >= 0) chevron(r, cx, cy, w, sp[0] * 0.8, sp[1] * 0.8, -sp[2], -sp[3], ink(in));
            if (out >= 0) chevron(r, cx, cy, w, sp[0] * 1.12, sp[1] * 1.12, sp[2], sp[3], ink(out));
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

    /** #187: what a click and a drag do, at the foot of a select view, on a dark band so it reads on any block. */
    private void hint(GuiRender r, double x, double y, double s, boolean dark) {
        String t = Texts.trim(r.font(), Component.translatable(P + "hint").getString(), (int) s - 4);
        r.rect(x, y + s - 11, s, 11, 0x90000000);
        r.drawString(t, x + 2, y + s - 10, 0xFFFFD27A, false);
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

    // ------------------------------------------------------------------ corner buttons

    /** #187: icons, not letters (N / B / R read as nothing): neighbours, beams, reset. */
    private static final UiIcons[] BTN_ICON = {UiIcons.SIDES, UiIcons.BEAMS, UiIcons.RESET};

    private double[] button(int i) {
        return new double[]{ox + size - BTN - 2, oy + 2 + i * (BTN + 2)};
    }

    private int buttonAt(double mx, double my) {
        for (int i = 0; i < 3; i++) {
            double[] b = button(i);
            if (mx >= b[0] && mx < b[0] + BTN && my >= b[1] && my < b[1] + BTN) return i;
        }
        return -1;
    }

    private boolean onButton(double mx, double my) {
        return buttonAt(mx, my) >= 0;
    }

    private void buttons(GuiRender r, double x, double y, double s, double mx, double my) {
        int hv = buttonAt(mx, my);
        for (int i = 0; i < 3; i++) {
            double[] b = button(i);
            boolean on = i == B_NEIGHBOURS ? neighbours : i != B_BEAMS || beams;
            r.rect(b[0], b[1], BTN, BTN, hv == i ? 0xC0505058 : 0xA0202024);
            int edge = on && i != B_RESET ? 0xFFC48CFF : 0xFF707078;
            r.rect(b[0], b[1], BTN, 1, edge);
            r.rect(b[0], b[1] + BTN - 1, BTN, 1, edge);
            r.rect(b[0], b[1], 1, BTN, edge);
            r.rect(b[0] + BTN - 1, b[1], 1, BTN, edge);
            r.texRect(dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient.TEX.get(BTN_ICON[i].sprite()), b[0] + 1, b[1] + 1, BTN - 2, BTN - 2,
                    on || i == B_RESET ? 0xFFFFFFFF : 0x80FFFFFF);
        }
    }

    // ------------------------------------------------------------------ hits and input

    boolean inside(double mx, double my) {
        return mx >= ox && mx < ox + size && my >= oy && my < oy + size;
    }

    /** The world side under the mouse on the last drawing, or -1. */
    int sideUnder(double mx, double my) {
        if (!inside(mx, my) || onButton(mx, my)) return -1;
        return view.pick(mx - (ox + size / 2), my - (oy + size / 2), size);
    }

    /** The list points at world side {@code w} (or -1): light its face and turn the view to it. */
    void pointAt(int w) {
        if (w == listSide) return;
        listSide = w;
        if (w >= 0 && !view.faces(w)) view.lookAt(w, System.currentTimeMillis());
    }

    /** A tooltip for the corner buttons, else null. */
    @Nullable List<Component> buttonTip(double mx, double my) {
        int b = buttonAt(mx, my);
        if (b < 0) return null;
        String k = switch (b) {
            case B_NEIGHBOURS -> "neighbours";
            case B_BEAMS -> "beams";
            default -> "reset";
        };
        return List.of(Component.translatable(P + k), Component.translatable(P + k + ".info").withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** A press: a corner button acts now; on the scene it starts a drag (a click is decided on release). */
    boolean press(double mx, double my, int button) {
        if (!inside(mx, my)) return false;
        int b = buttonAt(mx, my);
        if (b >= 0) {
            if (b == B_NEIGHBOURS) neighbours = !neighbours;
            else if (b == B_BEAMS) beams = !beams;
            else view.reset();
            picker.say(Component.translatable(P + switch (b) {
                case B_NEIGHBOURS -> neighbours ? "neighbours.on" : "neighbours.off";
                case B_BEAMS -> beams ? "beams.on" : "beams.off";
                default -> "reset.done";
            }));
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
        if (!dragged && Math.hypot(mx - pressX, my - pressY) > 3) dragged = true;
        if (dragged) view.drag(mx - lastX, my - lastY);
        lastX = mx;
        lastY = my;
    }

    /** The release: the world side clicked (no drag), or -1. */
    int release(double mx, double my) {
        if (!pressed) return -1;
        pressed = false;
        boolean wasDrag = dragged;
        dragged = false;
        return wasDrag ? -1 : sideUnder(mx, my);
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
