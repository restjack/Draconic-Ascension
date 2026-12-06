package dev.restjack.draconicascension.vault;

/**
 * The settings page's isometric vault drawing (run 2f), pure so it can be tested: where the box's corners are, where
 * each side's arrow goes, and which side a click picks. The box is seen from the front-right and above: Front faces
 * down-left, Right down-right, Top up; Back, Left and Bottom are hidden (dashed arrows). Coordinates are GUI pixels
 * inside the drawing's own square of {@link #SIZE}; the texture {@code iso_single.png} (64x64) is drawn at
 * {@link #BOX_X}, {@link #BOX_Y} with the same scale and centre as {@link #point}.
 */
public final class VaultIso {
    private VaultIso() {}

    /** The drawing's square, the box's scale (one block) and the box texture's place in it. */
    public static final int SIZE = 112, BOX = 64, BOX_X = (SIZE - BOX) / 2, BOX_Y = (SIZE - BOX) / 2 - 2;
    public static final double SCALE = 22, CX = BOX_X + 32, CY = BOX_Y + 34;
    private static final double EX_X = 0.866, EX_Y = 0.5, EZ_X = -0.866, EZ_Y = 0.5;

    /** A point of the box (block coordinates centred on the vault: x to the right side, y up, z to the front). */
    public static double[] point(double x, double y, double z) {
        return new double[]{CX + (x * EX_X + z * EZ_X) * SCALE, CY + (x * EX_Y + z * EZ_Y - y) * SCALE};
    }

    /** Half the box's width along its Left-Right axis: a single vault, and a double (run 2g: one long box). */
    public static final double SINGLE = 0.5, DOUBLE = 1.0;
    /** The double's texture {@code iso_double.png} (112x72) and where it goes so its centre is the drawing's. */
    public static final int DOUBLE_W = 112, DOUBLE_H = 72, DOUBLE_X = (int) CX - 56, DOUBLE_Y = (int) CY - 40;

    /** The outward direction of a side on screen (a unit vector). */
    public static double[] normal(int rel) {
        return switch (rel) {
            case VaultSides.TOP -> new double[]{0, -1};
            case VaultSides.BOTTOM -> new double[]{0, 1};
            case VaultSides.FRONT -> new double[]{EZ_X, EZ_Y};
            case VaultSides.BACK -> new double[]{-EZ_X, -EZ_Y};
            case VaultSides.RIGHT -> new double[]{EX_X, EX_Y};
            default -> new double[]{-EX_X, -EX_Y};
        };
    }

    /** The centre of a side's face. */
    public static double[] centre(int rel) {
        return centre(rel, SINGLE);
    }

    /** The centre of a side's face of a box {@code hw} half-wide (Left to Right). */
    public static double[] centre(int rel, double hw) {
        return switch (rel) {
            case VaultSides.TOP -> point(0, .5, 0);
            case VaultSides.BOTTOM -> point(0, -.5, 0);
            case VaultSides.FRONT -> point(0, 0, .5);
            case VaultSides.BACK -> point(0, 0, -.5);
            case VaultSides.RIGHT -> point(hw, 0, 0);
            default -> point(-hw, 0, 0);
        };
    }

    /** Arrow from {@link #ARROW_FROM} to {@link #ARROW_TO} block lengths out of the face; the label a bit further. */
    public static final double ARROW_FROM = 0.45, ARROW_TO = 0.95, LABEL_AT = 1.2;

    /** {x0, y0, x1, y1}: the arrow's inner end (at the box) and outer end. */
    public static double[] arrow(int rel) {
        return arrow(rel, SINGLE);
    }

    public static double[] arrow(int rel, double hw) {
        double[] c = centre(rel, hw), n = normal(rel);
        return new double[]{c[0] + n[0] * SCALE * ARROW_FROM, c[1] + n[1] * SCALE * ARROW_FROM,
                c[0] + n[0] * SCALE * ARROW_TO, c[1] + n[1] * SCALE * ARROW_TO};
    }

    /** Where the side's name goes. */
    public static double[] label(int rel) {
        return label(rel, SINGLE);
    }

    public static double[] label(int rel, double hw) {
        double[] c = centre(rel, hw), n = normal(rel);
        return new double[]{c[0] + n[0] * SCALE * LABEL_AT, c[1] + n[1] * SCALE * LABEL_AT};
    }

    /** How close (pixels) a click must be to an arrow to pick it. */
    public static final double PICK = 7;

    /**
     * The side a click at ({@code x}, {@code y}) picks: the nearest arrow (its segment or its label) within
     * {@link #PICK} pixels, else the visible face under it (Front, Right, Top), else -1.
     */
    public static int pick(double x, double y) {
        return pick(x, y, SINGLE);
    }

    public static int pick(double x, double y, double hw) {
        int best = -1;
        double bestD = PICK;
        for (int r = 0; r < VaultSides.COUNT; r++) {
            double[] a = arrow(r, hw), l = label(r, hw);
            double d = Math.min(segment(x, y, a[0], a[1], a[2], a[3]), Math.hypot(x - l[0], y - l[1]));
            if (d < bestD) {
                bestD = d;
                best = r;
            }
        }
        if (best >= 0) return best;
        if (inFace(x, y, VaultSides.TOP, hw)) return VaultSides.TOP;
        if (inFace(x, y, VaultSides.FRONT, hw)) return VaultSides.FRONT;
        if (inFace(x, y, VaultSides.RIGHT, hw)) return VaultSides.RIGHT;
        return -1;
    }

    /** The visible faces as polygons (four corners). */
    public static double[][] face(int rel) {
        return face(rel, SINGLE);
    }

    public static double[][] face(int rel, double w) {
        return switch (rel) {
            case VaultSides.TOP -> new double[][]{point(-w, .5, -.5), point(w, .5, -.5), point(w, .5, .5), point(-w, .5, .5)};
            case VaultSides.FRONT -> new double[][]{point(-w, .5, .5), point(w, .5, .5), point(w, -.5, .5), point(-w, -.5, .5)};
            case VaultSides.RIGHT -> new double[][]{point(w, .5, .5), point(w, .5, -.5), point(w, -.5, -.5), point(w, -.5, .5)};
            default -> new double[0][];
        };
    }

    static boolean inFace(double x, double y, int rel) {
        return inFace(x, y, rel, SINGLE);
    }

    static boolean inFace(double x, double y, int rel, double hw) {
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
