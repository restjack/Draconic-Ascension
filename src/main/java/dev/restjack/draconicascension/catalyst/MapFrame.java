package dev.restjack.draconicascension.catalyst;

/**
 * The Network Map's top-down view maths (#10 slice 3), plain Java so the unit test covers it: which part of the world
 * the map box shows. X runs to the right, Z down (north up, like a map mod). Screen numbers are pixels from the box's
 * top-left corner. Fit shows every point with a margin; the wheel zooms at the mouse (the block under it stays put);
 * dragging pans.
 */
public final class MapFrame {
    /** Pixels per block, smallest and largest. */
    public static final double MIN_SCALE = 1 / 32.0, MAX_SCALE = 8;
    /** Pixels kept free round the points on Fit. */
    public static final double PAD = 10;
    /** Smallest span Fit shows, in blocks (one chunk), so a lone Monitor is not drawn at the largest zoom. */
    public static final int MIN_SPAN = 16;

    private double w = 1, h = 1;
    private double scale = 1, cx, cz;

    /** The box's size in pixels. */
    public MapFrame size(double w, double h) {
        this.w = Math.max(1, w);
        this.h = Math.max(1, h);
        return this;
    }

    public double width() {
        return w;
    }

    public double height() {
        return h;
    }

    public double scale() {
        return scale;
    }

    public double centreX() {
        return cx;
    }

    public double centreZ() {
        return cz;
    }

    /** Shows the blocks from (minX, minZ) to (maxX, maxZ), both included, centred, with {@link #PAD} round them. */
    public MapFrame fit(int minX, int minZ, int maxX, int maxZ) {
        double spanX = Math.max(MIN_SPAN, maxX - minX + 1), spanZ = Math.max(MIN_SPAN, maxZ - minZ + 1);
        scale = clamp(Math.min((w - 2 * PAD) / spanX, (h - 2 * PAD) / spanZ));
        cx = (minX + maxX + 1) / 2.0;
        cz = (minZ + maxZ + 1) / 2.0;
        return this;
    }

    /** Fit to block positions given as [x, z] pairs; none = the block at 0, 0. */
    public MapFrame fit(int[][] points) {
        if (points.length == 0) return fit(0, 0, 0, 0);
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] p : points) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minZ = Math.min(minZ, p[1]);
            maxZ = Math.max(maxZ, p[1]);
        }
        return fit(minX, minZ, maxX, maxZ);
    }

    /** Zooms by {@code factor} keeping the world point under ({@code sx}, {@code sy}) where it is. */
    public MapFrame zoomAt(double sx, double sy, double factor) {
        double wx = worldX(sx), wz = worldZ(sy);
        scale = clamp(scale * factor);
        cx = wx - (sx - w / 2) / scale;
        cz = wz - (sy - h / 2) / scale;
        return this;
    }

    /** Moves the view by a mouse drag of ({@code dx}, {@code dy}) pixels: the map follows the mouse. */
    public MapFrame pan(double dx, double dy) {
        cx -= dx / scale;
        cz -= dy / scale;
        return this;
    }

    /** Screen x of world x (a block's west edge; add 0.5 for its middle). */
    public double screenX(double wx) {
        return w / 2 + (wx - cx) * scale;
    }

    public double screenY(double wz) {
        return h / 2 + (wz - cz) * scale;
    }

    public double worldX(double sx) {
        return cx + (sx - w / 2) / scale;
    }

    public double worldZ(double sy) {
        return cz + (sy - h / 2) / scale;
    }

    /** Chunks in view: {firstX, firstZ, lastX, lastZ}. */
    public int[] chunksInView() {
        return new int[]{Math.floorDiv((int) Math.floor(worldX(0)), 16), Math.floorDiv((int) Math.floor(worldZ(0)), 16),
                Math.floorDiv((int) Math.floor(worldX(w)), 16), Math.floorDiv((int) Math.floor(worldZ(h)), 16)};
    }

    /** Is the chunk grid worth drawing (cells at least 4 px)? */
    public boolean gridShown() {
        return 16 * scale >= 4;
    }

    /** The point (block [x, z] pairs, drawn at the block's middle) nearest to the mouse within {@code radius} px, or -1. */
    public int nearest(int[][] points, double sx, double sy, double radius) {
        int best = -1;
        double bestD = radius * radius;
        for (int i = 0; i < points.length; i++) {
            if (points[i] == null) continue;
            double dx = screenX(points[i][0] + 0.5) - sx, dy = screenY(points[i][1] + 0.5) - sy, d = dx * dx + dy * dy;
            if (d <= bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private static double clamp(double s) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, s));
    }
}
