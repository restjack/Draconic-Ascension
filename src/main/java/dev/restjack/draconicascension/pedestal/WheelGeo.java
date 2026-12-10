package dev.restjack.draconicascension.pedestal;

/**
 * The radial wheel's geometry (job 06, reused by job 07's tablet wheel). Angles are degrees, clockwise from straight up
 * (screen y grows downwards). Segment 0 is centred at the top, the rest follow clockwise, like the spots around the
 * pedestal. Between segments there is a {@link #GAP} degree gap; a single segment is a full ring with no gap.
 * <p>
 * Rings (GUI pixels from the centre): centre disc below {@link #HUB}; inner ring {@link #HUB} to {@link #INNER};
 * outer ring {@link #INNER} to {@link #OUTER}.
 */
public final class WheelGeo {
    private WheelGeo() {}

    public static final double OUTER = 100, INNER = 44, HUB = 26, GAP = 2;
    /** Most segments either ring draws (the pedestal's 20 spots). */
    public static final int MAX_OUTER = 20, MAX_INNER = 4;

    public static final int NONE = 0, OUTER_RING = 1, INNER_RING = 2, CENTRE = 3;

    /** What the mouse is on: a ring and, for the two rings, the segment index (-1 otherwise). */
    public record Hit(int ring, int index) {
        public static final Hit MISS = new Hit(NONE, -1);
        public static final Hit MIDDLE = new Hit(CENTRE, -1);
    }

    /** Angle, clockwise from up, of the point (dx, dy) from the centre: 0 up, 90 right, 180 down, 270 left. */
    public static double angle(double dx, double dy) {
        double a = Math.toDegrees(Math.atan2(dx, -dy));
        return a < 0 ? a + 360 : a;
    }

    public static double mid(int i, int n) {
        return n <= 0 ? 0 : i * 360.0 / n;
    }

    /** {@link #mid(int, int)} turned clockwise by {@code rotation} degrees (job 07: the tablet's inner ring, 270 = Back on the left). */
    public static double mid(int i, int n, double rotation) {
        return mid(i, n) + rotation;
    }

    public static double start(int i, int n, double rotation) {
        return start(i, n) + rotation;
    }

    public static double end(int i, int n, double rotation) {
        return end(i, n) + rotation;
    }

    /** Start angle of segment i of n (may be negative for segment 0). */
    public static double start(int i, int n) {
        if (n <= 1) return 0;
        return mid(i, n) - 180.0 / n + GAP / 2;
    }

    /** End angle of segment i of n. */
    public static double end(int i, int n) {
        if (n <= 1) return 360;
        return mid(i, n) + 180.0 / n - GAP / 2;
    }

    /** Which of n segments the angle falls in, or -1 in a gap. */
    public static int segment(double angle, int n) {
        if (n <= 0) return -1;
        if (n == 1) return 0;
        double step = 360.0 / n;
        double a = angle + step / 2; // shift so segment 0 starts at 0
        a = ((a % 360) + 360) % 360;
        int i = (int) Math.floor(a / step);
        if (i >= n) i = n - 1;
        double into = a - i * step;
        if (into < GAP / 2 || into > step - GAP / 2) return -1;
        return i;
    }

    /**
     * What (dx, dy) from the centre is on, with {@code outer} and {@code inner} segments. {@code beyond}: the outer
     * ring reaches out forever (the tablet's hold-and-release wheel, so a flick past the edge still picks).
     */
    public static Hit hit(double dx, double dy, int outer, int inner, boolean beyond) {
        return hit(dx, dy, outer, inner, beyond, 0);
    }

    /** As above, with the inner ring turned clockwise by {@code innerRotation} degrees (0 = segment 0 at the top). */
    public static Hit hit(double dx, double dy, int outer, int inner, boolean beyond, double innerRotation) {
        double r = Math.hypot(dx, dy);
        if (r < HUB) return Hit.MIDDLE;
        double a = angle(dx, dy);
        if (r < INNER) {
            int s = segment(a - innerRotation, inner);
            return s < 0 ? Hit.MISS : new Hit(INNER_RING, s);
        }
        if (r > OUTER && !beyond) return Hit.MISS;
        int s = segment(a, outer);
        return s < 0 ? Hit.MISS : new Hit(OUTER_RING, s);
    }

    /** x offset of a point at {@code radius} and {@code angle} (degrees, clockwise from up). */
    public static double x(double angle, double radius) {
        return Math.sin(Math.toRadians(angle)) * radius;
    }

    /** y offset (screen, down is positive) of a point at {@code radius} and {@code angle}. */
    public static double y(double angle, double radius) {
        return -Math.cos(Math.toRadians(angle)) * radius;
    }

    /** #247: the most a spot's number turns away from its segment's middle, in degrees (was 0.32 of a segment: 115 for one spot). */
    public static final double NUMBER_MAX_TURN = 40;

    /**
     * #247: how far (degrees, clockwise) a spot's number turns from its segment's middle {@code mid}, toward the
     * trailing edge, so it clears the label. The number is {@code numW} px wide, centred on radius {@code nr}; the label
     * is the box ({@code lx0}, {@code ly0}) to ({@code lx1}, {@code ly1}) in px from the wheel's centre (its icon and
     * text). The least turn, in 1 degree steps, whose number box misses the label box by a pixel; never more than
     * {@link #NUMBER_MAX_TURN} nor past the segment's end (less half the number's width). If nothing clears, that most
     * turn. All in screen px, after the wheel's scale.
     */
    public static double numberTurn(double mid, int n, double nr, double numW, double lx0, double ly0, double lx1, double ly1) {
        double half = n <= 1 ? 180 : 180.0 / n - GAP / 2;
        double room = half - Math.toDegrees((numW / 2 + 1) / Math.max(1, nr));
        double max = Math.max(0, Math.min(NUMBER_MAX_TURN, room));
        for (int t = 0; t <= max; t++) if (numberClear(mid + t, nr, numW, lx0, ly0, lx1, ly1)) return t;
        return max;
    }

    /** #247: whether a number {@code numW} px wide (drawn 4 px above to 5 px below its centre) at angle {@code a}, radius {@code nr}, misses the box by 1 px. */
    public static boolean numberClear(double a, double nr, double numW, double lx0, double ly0, double lx1, double ly1) {
        double x = x(a, nr), y = y(a, nr);
        double nx0 = x - numW / 2 - 1, nx1 = x + numW / 2 + 1, ny0 = y - 4 - 1, ny1 = y + 5 + 1;
        return nx1 <= lx0 || nx0 >= lx1 || ny1 <= ly0 || ny0 >= ly1;
    }

    /** How a segment's label reads with n outer segments: 2 = full name, 1 = first 6 letters, 0 = icon only. */
    public static int labelMode(int n) {
        if (n <= 4) return 2;
        if (n <= 10) return 1;
        return 0;
    }
}
