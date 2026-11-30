package dev.restjack.draconicascension.pedestal;

/**
 * Job 14 ("Riftglass"): one portal's visible pane, shared by the pedestal and the tablet. Pure maths, no Minecraft
 * classes, so the tests can run it.
 * <p>
 * {@code cx}, {@code cz}: the pane's centre in world blocks. {@code yaw}: Minecraft yaw (south 0, west 90, north 180,
 * east 270) of the look from the pedestal (or the tablet's opener) out to the pane, so the pane's front faces back
 * along it. {@code widthPx}: the pane's width in pixels (16 to a block). {@code rows}: its height in blocks.
 * <p>
 * Frame: {@code out} points away from the pedestal, {@code tan} runs to the viewer's right as seen from the pedestal.
 * The renderer turns its pose by {@link #renderTurn(double)} so local +z is the inward normal and local +x is {@code tan}.
 */
public record PortalPane(double cx, double cz, double yaw, int widthPx, int rows) {
    /** Rim depth either side of the pane, for the render box (4 px deep rim, plus a little). */
    public static final double RIM_DEPTH = 3 / 16.0;

    public double halfWidth() {
        return widthPx / 32.0;
    }

    public double outX() {
        return -Math.sin(Math.toRadians(yaw));
    }

    public double outZ() {
        return Math.cos(Math.toRadians(yaw));
    }

    public double tanX() {
        return -outZ();
    }

    public double tanZ() {
        return outX();
    }

    /** Degrees about +Y that turn the renderer's local frame (+z inward, +x to the right) onto this pane. */
    public static float renderTurn(double yaw) {
        return (float) (180 - yaw);
    }

    /** Minecraft yaw of a horizontal step (fx, fz): south 0, west 90, north 180, east 270. */
    public static double yawOf(double fx, double fz) {
        double a = Math.toDegrees(Math.atan2(-fx, fz));
        return a < 0 ? a + 360 : a;
    }

    /**
     * The precise gate: does an entity whose centre went from (ox, oz) to (px, pz) touch the pane? Yes when the centre
     * is within {@code halfDepth} of the pane's plane and within its ends, or when the step from the old to the new
     * position crosses the plane within the ends (fast movers, elytra).
     */
    public boolean gate(double px, double pz, double ox, double oz, double halfDepth) {
        double hw = halfWidth();
        double n1 = (px - cx) * outX() + (pz - cz) * outZ(), t1 = (px - cx) * tanX() + (pz - cz) * tanZ();
        if (Math.abs(n1) <= halfDepth && Math.abs(t1) <= hw) return true;
        double n0 = (ox - cx) * outX() + (oz - cz) * outZ(), t0 = (ox - cx) * tanX() + (oz - cz) * tanZ();
        if (n0 == n1 || n0 * n1 > 0) return false;
        double s = n0 / (n0 - n1), t = t0 + (t1 - t0) * s;
        return Math.abs(t) <= hw;
    }

    /** The 4 bottom corners (x, z pairs) of the pane's footprint with {@code depth} either side. */
    public double[][] corners(double depth) {
        double hw = halfWidth();
        double[][] out = new double[4][];
        int k = 0;
        for (int a = -1; a <= 1; a += 2)
            for (int b = -1; b <= 1; b += 2)
                out[k++] = new double[]{cx + a * hw * tanX() + b * depth * outX(), cz + a * hw * tanZ() + b * depth * outZ()};
        return out;
    }

    /** {minX, minZ, maxX, maxZ} around {@link #corners(double)}. */
    public double[] box(double depth) {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double[] c : corners(depth)) {
            b[0] = Math.min(b[0], c[0]);
            b[1] = Math.min(b[1], c[1]);
            b[2] = Math.max(b[2], c[0]);
            b[3] = Math.max(b[3], c[1]);
        }
        return b;
    }

    /** Which cell of a row of {@code width} draws the pane: the middle one, or index w/2 for even widths. */
    public static int leadIndex(int width) {
        return Math.max(1, width) / 2;
    }

    /**
     * A tablet portal's pane (job 14): axis-aligned, facing the opener who looks along (fx, fz), centred on the
     * placement's bottom row. {@code bottom}: the bottom row's cells as (dx, dz) from the feet block, left to right.
     * Widths 1-3 give 14 / 30 / 46 px. The centre is in blocks from the feet block's corner.
     */
    public static PortalPane tablet(int fx, int fz, int[][] bottom, int rows) {
        double x = 0, z = 0;
        for (int[] c : bottom) {
            x += c[0] + 0.5;
            z += c[1] + 0.5;
        }
        int w = Math.max(1, bottom.length);
        return new PortalPane(x / w, z / w, yawOf(fx, fz), w * 16 - 2, rows);
    }
}
