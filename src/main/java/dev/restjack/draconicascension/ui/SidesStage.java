package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * The one look of every sides view (#564), shared by the single-block view ({@link SidesScene}), the multiblock view
 * ({@link MultiblockSides}, the Quarry) and the flat fallback ({@link SidesPicker}): the backdrop, the thin edge in the
 * block's theme colour (the only thing that changes per block), the floor with its shadow, grid and compass letters, the
 * corner bar, the name tag and the legend. Sizes: {@link SidesLayout}. Client only.
 */
public final class SidesStage {
    private static final String P = "ui.draconicascension.sides.scene.";
    /** Corner buttons: size, gap, and the bar's padding. */
    static final int BTN = 12, GAP = 1, PAD = 2;
    /** The corner bar's buttons, top to bottom (the same on every view; one that does nothing on a view is greyed). */
    public static final int B_RESET = 0, B_FIT = 1, B_NEIGHBOURS = 2, B_BEAMS = 3, B_FOLLOW = 4, BUTTONS = 5;
    /** #195: HD corner icons (tools/make_hd_icons.py), 20 px drawn at 10. */
    private static final String[] BTN_ICON = {"corner_reset", "corner_fit", "corner_neighbours", "corner_beams", "corner_follow"};
    static final String[] BTN_KEY = {"reset", "fit", "neighbours", "beams", "follow"};
    /** A toggle that is on. */
    private static final int ON = 0xFF5568C8;

    private SidesStage() {}

    // ------------------------------------------------------------------ the frame

    /** A soft backdrop: the theme's colour in the middle, darker edges and corners. Then the view, then {@link #edge}. */
    public static void backdrop(GuiRender r, double x, double y, double s, boolean dark) {
        int mid = dark ? 0xFF383842 : 0xFFC2C4CC, side = dark ? 0xFF22222A : 0xFF9A9CA6, corner = dark ? 0xFF16161B : 0xFF80828C;
        double cx = x + s / 2, cy = y + s / 2;
        double[][] ring = {{x, y}, {cx, y}, {x + s, y}, {x + s, cy}, {x + s, y + s}, {cx, y + s}, {x, y + s}, {x, cy}};
        for (int k = 0; k < 8; k++) {
            double[] a = ring[k], b = ring[(k + 1) % 8];
            tri(r, cx, cy, mid, a[0], a[1], k % 2 == 0 ? corner : side, b[0], b[1], k % 2 == 0 ? side : corner);
        }
    }

    /** The square's 1 px edge in the block's theme colour, drawn last so nothing covers it. */
    public static void edge(GuiRender r, double x, double y, double s, int theme) {
        int c = 0xC0000000 | theme & 0xFFFFFF;
        r.rect(x, y, s, 1, c);
        r.rect(x, y + s - 1, s, 1, c);
        r.rect(x, y + 1, 1, s - 2, c);
        r.rect(x + s - 1, y + 1, 1, s - 2, c);
    }

    // ------------------------------------------------------------------ the floor

    /**
     * The floor at height {@code fy} (block lengths): a soft shadow {@code shadow} blocks round, a faint grid
     * {@code grid} lines out each way, and N / E / S / W {@code out[w]} blocks out (index: world side). {@code you}: the
     * world side toward the player, for "You" beside its letter, or -1 to leave it out.
     */
    static void floor(GuiRender r, SceneView view, double ox, double oy, double size, boolean dark, double fy, double shadow, int grid,
                      double[] out, int you) {
        floor(r, view, ox, oy, size, dark, fy, shadow, grid, out, you, true);
    }

    /** As above; {@code withLetters} false leaves the letters out, for {@link #letters} after the blocks (#564). */
    static void floor(GuiRender r, SceneView view, double ox, double oy, double size, boolean dark, double fy, double shadow, int grid,
                      double[] out, int you, boolean withLetters) {
        double cx = ox + size / 2, cy = oy + size / 2;
        int core = dark ? 0x70000000 : 0x50000000;
        double[] c = view.project(0, fy, 0, size);
        int n = 24;
        for (int k = 0; k < n; k++) {
            double a0 = k * Math.PI * 2 / n, a1 = (k + 1) * Math.PI * 2 / n;
            double[] p0 = view.project(Math.cos(a0) * shadow, fy, Math.sin(a0) * shadow, size), p1 = view.project(Math.cos(a1) * shadow, fy, Math.sin(a1) * shadow, size);
            tri(r, cx + c[0], cy + c[1], core, cx + p0[0], cy + p0[1], 0, cx + p1[0], cy + p1[1], 0);
        }
        int col = dark ? 0x1CFFFFFF : 0x24000000;
        double e = grid + 0.5;
        for (int k = -grid; k <= grid; k++) {
            seg(r, view, cx, cy, size, new double[]{k + 0.5, fy, -e}, new double[]{k + 0.5, fy, e}, col, 1);
            seg(r, view, cx, cy, size, new double[]{-e, fy, k + 0.5}, new double[]{e, fy, k + 0.5}, col, 1);
        }
        if (withLetters) letters(r, view, ox, oy, size, dark, fy, out, you, false);
    }

    /**
     * The floor's N / E / S / W (and "You") at height {@code fy}, {@code out[w]} blocks out. #564: {@code backed} draws
     * them after the blocks on a small soft pill, so a letter behind a block (a chest beside a quarry) stays readable.
     */
    static void letters(GuiRender r, SceneView view, double ox, double oy, double size, boolean dark, double fy, double[] out, int you, boolean backed) {
        int text = dark ? 0xB0FFFFFF : 0xC0202020;
        int back = backed ? (dark ? 0x90101014 : 0x90F4F4F4) : 0;
        for (int w = SideFrame.NORTH; w <= SideFrame.EAST; w++) {
            int[] d = SceneView.dir(w);
            label(r, view, ox, oy, size, d[0] * out[w], fy, d[2] * out[w], SidesPicker.worldLetter(w), text, back);
        }
        if (you < SideFrame.NORTH || you > SideFrame.EAST) return;
        int[] f = SceneView.dir(you);
        // beside the front's letter, a little toward the player's right
        int[] right = SceneView.dir(SideFrame.world(SideFrame.RIGHT, you));
        double o = out[you];
        label(r, view, ox, oy, size, f[0] * o + right[0] * 0.9, fy, f[2] * o + right[2] * 0.9, Component.translatable(P + "you").getString(), 0xFFFFD27A, back);
    }

    /** A compass letter on the floor, kept inside the view and clear of the corner bar; on a pill of {@code back} (0: none). */
    private static void label(GuiRender r, SceneView view, double ox, double oy, double size, double x, double y, double z, String text, int col, int back) {
        double[] q = view.project(x, y, z, size);
        double w = r.font().width(text), lx = ox + size / 2 + q[0] - w / 2.0, ly = oy + size / 2 + q[1] - 4;
        lx = Math.max(ox + 2, Math.min(ox + size - 2 - w, lx));
        ly = Math.max(oy + 2, Math.min(oy + size - 11, ly));
        double[] bar = barRect(ox, oy, size);
        if (lx + w > bar[0] - 1 && ly < bar[1] + bar[3] + 1) lx = bar[0] - 2 - w; // never under the corner bar
        if (back != 0) pill(r, lx - 2, ly - 2, w + 4, 11, back); // #564
        r.drawString(text, lx, ly, col, false);
    }

    // ------------------------------------------------------------------ tag and legend

    /** The pointed face's or block's name ("East · Chest") on a small dark tag at the top left, clear of the bar. */
    static void tag(GuiRender r, double x, double y, double size, String text) {
        int room = (int) (barRect(x, y, size)[0] - x - 8);
        String t = Texts.trim(r.font(), text, room);
        double tw = r.font().width(t);
        pill(r, x + 2, y + 2, tw + 6, 12, 0xC0101014);
        r.drawString(t, x + 5, y + 4, 0xFFFFFFFF, false);
    }

    /** The legend line at (x, y): a square in each state's colour and its word. */
    public static void legend(GuiRender r, double x, double y, Iterable<SideControl.Mode> modes, Function<SideControl.Mode, String> word, int dim) {
        double gx = x;
        for (SideControl.Mode m : modes) {
            String w = word.apply(m);
            r.rect(gx, y + 3, 4, 4, m.colour);
            r.drawString(w, gx + 6, y + 1, dim, false);
            gx += 10 + r.font().width(w);
        }
    }

    // ------------------------------------------------------------------ corner bar

    /** The bar: x, y, width, height, for a view at (ox, oy), {@code size} square. */
    static double[] barRect(double ox, double oy, double size) {
        double h = PAD * 2 + BUTTONS * BTN + (BUTTONS - 1) * GAP, w = BTN + PAD * 2;
        return new double[]{ox + size - w - 2, oy + 2, w, h};
    }

    /**
     * The corner bar (Reset view, Fit, Show neighbours, Beams, Follow the list), one per view. {@code on}: whether a
     * toggle is on; {@code works}: whether a button does something on this view (one that does not is greyed and says so).
     */
    static final class Bar {
        private final IntPredicate on, works;
        private double ox, oy, size;

        Bar(IntPredicate on, IntPredicate works) {
            this.on = on;
            this.works = works;
        }

        /** Where the view was drawn (call each frame before the bar is drawn or hit). */
        void place(double ox, double oy, double size) {
            this.ox = ox;
            this.oy = oy;
            this.size = size;
        }

        double[] rect() {
            return barRect(ox, oy, size);
        }

        private double[] button(int i) {
            double[] b = rect();
            return new double[]{b[0] + PAD, b[1] + PAD + i * (BTN + GAP)};
        }

        int at(double mx, double my) {
            for (int i = 0; i < BUTTONS; i++) {
                double[] b = button(i);
                if (mx >= b[0] && mx < b[0] + BTN && my >= b[1] && my < b[1] + BTN) return i;
            }
            return -1;
        }

        boolean over(double mx, double my) {
            double[] b = rect();
            return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
        }

        void draw(GuiRender r, double mx, double my) {
            double[] bar = rect();
            pill(r, bar[0], bar[1], bar[2], bar[3], 0x90101014);
            int hv = at(mx, my);
            for (int i = 0; i < BUTTONS; i++) {
                double[] b = button(i);
                boolean works = this.works.test(i), toggle = i >= B_NEIGHBOURS, lit = works && on.test(i);
                if (lit) pill(r, b[0], b[1], BTN, BTN, ON);
                if (works && hv == i) pill(r, b[0], b[1], BTN, BTN, 0x50FFFFFF);
                int tint = !works ? 0x40FFFFFF : !toggle || lit ? 0xFFFFFFFF : 0xB0FFFFFF;
                r.texRect(FlatButton.hdSprite(BTN_ICON[i]), b[0] + 1, b[1] + 1, BTN - 2, BTN - 2, tint);
            }
        }

        /** A button's tooltip, an empty list on the bar between buttons, null off the bar. */
        @Nullable List<Component> tip(double mx, double my) {
            if (!over(mx, my)) return null;
            int b = at(mx, my);
            if (b < 0) return List.of();
            String k = BTN_KEY[b];
            List<Component> t = new ArrayList<>(List.of(Component.translatable(P + k)));
            if (!works.test(b)) {
                t.add(Component.translatable(P + "none").withStyle(ChatFormatting.GRAY));
                return t;
            }
            if (b >= B_NEIGHBOURS) t.add(Component.translatable(P + (on.test(b) ? "on" : "off")).withStyle(ChatFormatting.GOLD));
            t.add(Component.translatable(P + k + ".info").withStyle(ChatFormatting.GRAY));
            return t;
        }

        /** The button under (mx, my) when it does something on this view, else -1. */
        int pressed(double mx, double my) {
            int b = at(mx, my);
            return b >= 0 && works.test(b) ? b : -1;
        }
    }

    /** "Not on this view", for a click on a greyed corner button. */
    static Component none() {
        return Component.translatable(P + "none");
    }

    // ------------------------------------------------------------------ drawing helpers

    /** A rect with its corners cut by one pixel (reads as rounded at GUI scale). */
    static void pill(GuiRender r, double x, double y, double w, double h, int col) {
        r.rect(x + 1, y, w - 2, h, col);
        r.rect(x, y + 1, 1, h - 2, col);
        r.rect(x + w - 1, y + 1, 1, h - 2, col);
    }

    /** A floor line from a to b (block coordinates). */
    private static void seg(GuiRender r, SceneView view, double cx, double cy, double size, double[] a, double[] b, int col, double w) {
        double[] p = view.project(a[0], a[1], a[2], size), q = view.project(b[0], b[1], b[2], size);
        line(r, cx + p[0], cy + p[1], cx + q[0], cy + q[1], col, w, false);
    }

    /** A filled quad (either winding) from (cx, cy). */
    static void quad(GuiRender r, double cx, double cy, double[][] q, int argb) {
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

    /** A triangle with a colour per corner (the backdrop, the shadow). */
    static void tri(GuiRender r, double ax, double ay, int ca, double bx, double by, int cb, double qx, double qy, int cc) {
        boolean flip = (bx - ax) * (qy - ay) - (by - ay) * (qx - ax) > 0; // Brandon's Core's quads turn the other way
        float[] xs = flip ? new float[]{(float) ax, (float) qx, (float) qx, (float) bx} : new float[]{(float) ax, (float) bx, (float) qx, (float) qx};
        float[] ys = flip ? new float[]{(float) ay, (float) qy, (float) qy, (float) by} : new float[]{(float) ay, (float) by, (float) qy, (float) qy};
        r.colouredQuad(xs, ys, flip ? new int[]{ca, cc, cc, cb} : new int[]{ca, cb, cc, cc});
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
