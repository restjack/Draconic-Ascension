package dev.restjack.draconicascension.ui;

/**
 * Sides picker (#87): the isometric block drawing, pure so it can be tested: where the box's corners are, where each
 * side's arrow and name go, and which side a click picks. Moved here from the Rift Vault's settings page ({@code VaultIso},
 * run 2f); the Vault's drawing is {@link #VAULT}.
 * <p>
 * The box is seen from the front-right and above: Front faces down-left, Right down-right, Top up; Back, Left and
 * Bottom are hidden (dashed arrows). Coordinates are GUI pixels inside the drawing's own square of {@link #size}, with
 * the box's centre in the middle. Sides are {@link SideFrame} relative sides. A wide box (a double vault) passes its
 * half width {@code hw} (Left to Right) as {@link #DOUBLE}.
 * <p>
 * #208: a side's name sits clear of its arrow. The name's place depends on its width ({@link #label(int, double, double)}):
 * it starts {@link #TIP} + {@link #NAME_GAP} past the arrow's outer end, kept inside the drawing; if that pushes it back
 * toward the box, the arrow ends short of the name ({@link #arrow(int, double, double)}). {@code SidesIsoTest} checks the gap.
 * <p>
 * Plain Java (no Minecraft classes).
 */
public final class SidesIso {
    /** The Rift Vault's drawing (and the default): scale 22, a 112 px square. */
    public static final SidesIso VAULT = new SidesIso(22);
    /** A smaller drawing for a tight screen: scale 18, a 92 px square; full side names still fit. */
    public static final SidesIso MEDIUM = new SidesIso(18);
    /** The smallest drawing: scale 13, a 66 px square. Names are too long here: use the short letters. */
    public static final SidesIso SMALL = new SidesIso(13);

    /** Half the box's width along its Left-Right axis: a single block, and a double (run 2g: one long box). */
    public static final double SINGLE = 0.5, DOUBLE = 1.0;
    /** Arrow from {@link #ARROW_FROM} to {@link #ARROW_TO} block lengths out of the face; the name past it (#208). */
    public static final double ARROW_FROM = 0.45, ARROW_TO = 0.95;
    /**
     * #208: half the size (pixels) of what sits at an arrow's outer end (an Off side's cross, an Out head's tip), and the
     * gap (pixels) kept between that and a name's backing.
     */
    public static final double TIP = 4, NAME_GAP = 1;
    /** #208: the text width the overloads without one use (a short letter). */
    public static final double LETTER_W = 6;
    private static final double EX_X = 0.866, EX_Y = 0.5, EZ_X = -0.866, EZ_Y = 0.5;

    /** Pixels per block length. */
    public final double scale;
    /** The drawing's square. */
    public final int size;
    /** The box's centre in the drawing. */
    public final double cx, cy;

    public SidesIso(double scale) {
        this.scale = scale;
        this.size = (int) Math.round(scale * 112 / 22);
        this.cx = size / 2.0;
        this.cy = size / 2.0;
    }

    /** Names on this drawing are short letters (it is too small for words). */
    public boolean shortNames() {
        return scale < 18;
    }

    /** Length of an arrow head, in pixels (6 on the Vault's drawing). */
    public double head() {
        return scale * 6 / 22;
    }

    /** How close (pixels) a click must be to an arrow or a name to pick it. */
    public double pickRange() {
        return Math.max(5, scale * 7 / 22);
    }

    /** A point of the box (block coordinates centred on the block: x to the right side, y up, z to the front). */
    public double[] point(double x, double y, double z) {
        return new double[]{cx + (x * EX_X + z * EZ_X) * scale, cy + (x * EX_Y + z * EZ_Y - y) * scale};
    }

    /** The outward direction of a side on screen (a unit vector). */
    public static double[] normal(int rel) {
        return switch (rel) {
            case SideFrame.TOP -> new double[]{0, -1};
            case SideFrame.BOTTOM -> new double[]{0, 1};
            case SideFrame.FRONT -> new double[]{EZ_X, EZ_Y};
            case SideFrame.BACK -> new double[]{-EZ_X, -EZ_Y};
            case SideFrame.RIGHT -> new double[]{EX_X, EX_Y};
            default -> new double[]{-EX_X, -EX_Y};
        };
    }

    public double[] centre(int rel) {
        return centre(rel, SINGLE);
    }

    /** The centre of a side's face of a box {@code hw} half-wide (Left to Right). */
    public double[] centre(int rel, double hw) {
        return switch (rel) {
            case SideFrame.TOP -> point(0, .5, 0);
            case SideFrame.BOTTOM -> point(0, -.5, 0);
            case SideFrame.FRONT -> point(0, 0, .5);
            case SideFrame.BACK -> point(0, 0, -.5);
            case SideFrame.RIGHT -> point(hw, 0, 0);
            default -> point(-hw, 0, 0);
        };
    }

    public double[] arrow(int rel) {
        return arrow(rel, SINGLE);
    }

    public double[] arrow(int rel, double hw) {
        return arrow(rel, hw, LETTER_W);
    }

    /**
     * {x0, y0, x1, y1}: the arrow's inner end (at the box) and outer end. #208: the outer end stops {@link #TIP} +
     * {@link #NAME_GAP} short of the side's name ({@code textW} wide, placed by {@link #label(int, double, double)}),
     * but the arrow keeps at least its head's length.
     */
    public double[] arrow(int rel, double hw, double textW) {
        double[] c = centre(rel, hw), n = normal(rel), l = label(rel, hw, textW), h = nameHalf(textW);
        double from = scale * ARROW_FROM, to = scale * ARROW_TO;
        while (to - 0.25 >= from + head() && !clears(c[0] + n[0] * to, c[1] + n[1] * to, l, h)) to -= 0.25;
        return new double[]{c[0] + n[0] * from, c[1] + n[1] * from, c[0] + n[0] * to, c[1] + n[1] * to};
    }

    public double[] label(int rel) {
        return label(rel, SINGLE);
    }

    public double[] label(int rel, double hw) {
        return label(rel, hw, LETTER_W);
    }

    /**
     * Where the side's name ({@code textW} pixels wide) goes (its centre). #208: just past the arrow's full outer end, so
     * its backing clears the end by {@link #TIP} + {@link #NAME_GAP}, then kept inside the drawing.
     */
    public double[] label(int rel, double hw, double textW) {
        double[] c = centre(rel, hw), n = normal(rel), h = nameHalf(textW);
        double t = scale * ARROW_TO + clearance(n, h);
        return new double[]{Math.max(h[0], Math.min(size - h[0], c[0] + n[0] * t)), Math.max(h[1], Math.min(size - h[1], c[1] + n[1] * t))};
    }

    /** #208: half the width and height of a name's backing: the text plus 1 px each side, 10 px tall (as SidesPicker draws it). */
    public static double[] nameHalf(double textW) {
        return new double[]{textW / 2 + 1, 5};
    }

    /** #208: does the arrow end at ({@code x}, {@code y}) clear a name centred at {@code l} with half size {@code h}? */
    public static boolean clears(double x, double y, double[] l, double[] h) {
        return Math.abs(x - l[0]) >= h[0] + TIP + NAME_GAP - 1e-9 || Math.abs(y - l[1]) >= h[1] + TIP + NAME_GAP - 1e-9;
    }

    /** How far past a point a name with half size {@code h} must sit along {@code n} to clear it. */
    private static double clearance(double[] n, double[] h) {
        double t = Double.MAX_VALUE;
        if (Math.abs(n[0]) > 1e-9) t = Math.min(t, (h[0] + TIP + NAME_GAP) / Math.abs(n[0]));
        if (Math.abs(n[1]) > 1e-9) t = Math.min(t, (h[1] + TIP + NAME_GAP) / Math.abs(n[1]));
        return t;
    }

    public int pick(double x, double y) {
        return pick(x, y, SINGLE);
    }

    public int pick(double x, double y, double hw) {
        return pick(x, y, hw, null);
    }

    /**
     * The side a click at ({@code x}, {@code y}) picks: the nearest arrow (its line or its name) within
     * {@link #pickRange}, else the visible face under it (Top, Front, Right), else -1. {@code textW}: each side's name
     * width as drawn (by relative side; null: {@link #LETTER_W}).
     */
    public int pick(double x, double y, double hw, double[] textW) {
        int best = -1;
        double bestD = pickRange();
        for (int r = 0; r < SideFrame.COUNT; r++) {
            double tw = textW == null ? LETTER_W : textW[r];
            double[] a = arrow(r, hw, tw), l = label(r, hw, tw);
            double d = Math.min(segment(x, y, a[0], a[1], a[2], a[3]), Math.hypot(x - l[0], y - l[1]));
            if (d < bestD) {
                bestD = d;
                best = r;
            }
        }
        if (best >= 0) return best;
        if (inFace(x, y, SideFrame.TOP, hw)) return SideFrame.TOP;
        if (inFace(x, y, SideFrame.FRONT, hw)) return SideFrame.FRONT;
        if (inFace(x, y, SideFrame.RIGHT, hw)) return SideFrame.RIGHT;
        return -1;
    }

    public double[][] face(int rel) {
        return face(rel, SINGLE);
    }

    /** The visible faces (Top, Front, Right) as polygons (four corners); hidden ones have none. */
    public double[][] face(int rel, double w) {
        return switch (rel) {
            case SideFrame.TOP -> new double[][]{point(-w, .5, -.5), point(w, .5, -.5), point(w, .5, .5), point(-w, .5, .5)};
            case SideFrame.FRONT -> new double[][]{point(-w, .5, .5), point(w, .5, .5), point(w, -.5, .5), point(-w, -.5, .5)};
            case SideFrame.RIGHT -> new double[][]{point(w, .5, .5), point(w, .5, -.5), point(w, -.5, -.5), point(w, -.5, .5)};
            default -> new double[0][];
        };
    }

    public boolean inFace(double x, double y, int rel, double hw) {
        double[][] p = face(rel, hw);
        if (p.length == 0) return false;
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++)
            if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
        return in;
    }

    static double segment(double px, double py, double x0, double y0, double x1, double y1) {
        double dx = x1 - x0, dy = y1 - y0, len = dx * dx + dy * dy;
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((px - x0) * dx + (py - y0) * dy) / len));
        return Math.hypot(px - (x0 + t * dx), py - (y0 + t * dy));
    }
}
