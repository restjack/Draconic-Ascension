package dev.restjack.draconicascension.quarry;

/**
 * #556: the running frame round the piece being mined, the plain maths (no game classes, so it is unit tested). The
 * client draws it ({@code quarry.client.QuarryFrameFx}) in place of the four corner brackets #521 left: a flat outline
 * along all four edges at one height (the highest ground at the corners, so it stays level on uneven ground), and a
 * beam down each corner to the layer being mined now, so the frame reads as one box round the whole pit. The depth
 * comes from the heads' blocks the client already gets (#526); no new sync.
 */
public final class QuarryBorder {
    private QuarryBorder() {}

    /** No head seen yet on this piece: no depth, no corner beams. */
    public static final int NO_DEPTH = Integer.MAX_VALUE;
    /** The outline sits this far over the highest corner ground. */
    public static final double LIFT = 0.1;

    /** The outline's height: over the highest of the corners' ground ({@code cornerY}), the same for all four edges. */
    public static double topY(int[] cornerY) {
        int top = Integer.MIN_VALUE;
        for (int y : cornerY) top = Math.max(top, y);
        return top + LIFT;
    }

    /** The deepest layer a head has mined on this piece: {@code depth} so far, and a head now at layer {@code y}. */
    public static int deeper(int depth, int y) {
        return Math.min(depth, y);
    }

    /**
     * The frame's 8 beams for piece {@code p} ({x0, z0, x1, z1, top, bottom}, blocks inclusive), each {x0, y0, z0, x1,
     * y1, z1}: the four edges at {@code top} (north, east, south, west), then the four corner beams from {@code top} down
     * to {@code depth} (the bottom of the layer being mined, never below the piece's bottom). Without a depth, or with
     * the dig not yet under the outline, the corner beams are null.
     */
    public static double[][] beams(int[] p, double top, int depth) {
        double x0 = p[0], z0 = p[1], x1 = p[2] + 1, z1 = p[3] + 1;
        double[][] out = new double[8][];
        out[0] = new double[]{x0, top, z0, x1, top, z0};
        out[1] = new double[]{x1, top, z0, x1, top, z1};
        out[2] = new double[]{x1, top, z1, x0, top, z1};
        out[3] = new double[]{x0, top, z1, x0, top, z0};
        if (depth == NO_DEPTH) return out;
        double foot = Math.max(p.length > 5 ? p[5] : depth, depth);
        if (foot > top - 0.5) return out;
        double[][] corner = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
        for (int i = 0; i < 4; i++) out[4 + i] = new double[]{corner[i][0], top, corner[i][1], corner[i][0], foot, corner[i][1]};
        return out;
    }
}
