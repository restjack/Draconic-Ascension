package dev.restjack.draconicascension.quarry;

/**
 * #523: the line layout of the Crystal Quarry's area preview ({@code quarry.client.QuarryPreview}), with no Minecraft
 * classes so it is unit tested. The area runs from block {@code b[0..2]} to block {@code b[3..5]} (inclusive, as
 * {@link QuarryMath.Plan#bounds}); its box runs from {@code min - pad} to {@code max + 1 + pad} on each axis.
 * <p>
 * Outer edge: the box's eight level edges, four at the top and four at the bottom ({@value #OUTER} lines; the four
 * corner edges are drawn as posts by the renderer, #536). Inner: each chunk border strictly inside the area
 * ({@link QuarryMath#chunkBorders}) gets a line across the top and the bottom and one up each of the two walls it
 * meets ({@value #PER_BORDER} lines a border). Nothing is drawn outside the box.
 * <p>
 * {@link #emit} makes no arrays or objects: the renderer passes one reused {@link Sink}, so the preview allocates
 * nothing per frame for its lines.
 */
public final class PreviewLines {
    private PreviewLines() {}

    public static final int OUTER = 8, PER_BORDER = 4;

    /** Takes one line in world coordinates; {@code inner} is true for a chunk border inside the area. */
    public interface Sink {
        void line(double x0, double y0, double z0, double x1, double y1, double z1, boolean inner);
    }

    /** The chunk borders strictly inside {@code min..max} (inclusive blocks) along one axis. */
    public static int borders(int min, int max) {
        return Math.max(0, Math.floorDiv(max, 16) - Math.floorDiv(min, 16));
    }

    /** All the preview's lines for area {@code b}: {@value #OUTER} outer and {@value #PER_BORDER} a chunk border inside. */
    public static int count(int[] b) {
        return OUTER + PER_BORDER * (borders(b[0], b[3]) + borders(b[2], b[5]));
    }

    /** Sends every line of the preview for area {@code b} to {@code s}: the outer edge first, then the inner borders. */
    public static void emit(int[] b, double pad, Sink s) {
        double x0 = b[0] - pad, y0 = b[1] - pad, z0 = b[2] - pad, x1 = b[3] + 1 + pad, y1 = b[4] + 1 + pad, z1 = b[5] + 1 + pad;
        for (int i = 0; i < 2; i++) {
            double y = i == 0 ? y0 : y1;
            s.line(x0, y, z0, x1, y, z0, false);
            s.line(x0, y, z1, x1, y, z1, false);
            s.line(x0, y, z0, x0, y, z1, false);
            s.line(x1, y, z0, x1, y, z1, false);
        }
        int nx = borders(b[0], b[3]), nz = borders(b[2], b[5]);
        int fx = Math.floorDiv(b[0], 16) * 16 + 16, fz = Math.floorDiv(b[2], 16) * 16 + 16;
        for (int k = 0; k < nx; k++) {
            double x = fx + 16 * k;
            s.line(x, y0, z0, x, y0, z1, true);
            s.line(x, y1, z0, x, y1, z1, true);
            s.line(x, y0, z0, x, y1, z0, true);
            s.line(x, y0, z1, x, y1, z1, true);
        }
        for (int k = 0; k < nz; k++) {
            double z = fz + 16 * k;
            s.line(x0, y0, z, x1, y0, z, true);
            s.line(x0, y1, z, x1, y1, z, true);
            s.line(x0, y0, z, x0, y1, z, true);
            s.line(x1, y0, z, x1, y1, z, true);
        }
    }
}
