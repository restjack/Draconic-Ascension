package dev.restjack.draconicascension.client;

/**
 * #468: winding and face normal maths for the OBJ meshes the renderers draw (plain doubles, so it is unit tested).
 * <p>
 * A face is front facing when its corners run counter-clockwise as seen by the camera. A render type that culls back
 * faces (Minecraft's {@code entitySolid}, and the GPU steel draw, which keeps that state) then draws only the outside of
 * a closed mesh wound counter-clockwise from outside. A pose scaled by a negative number mirrors the mesh and turns that
 * order round, so the near half is culled and the inside of the far half shows instead (the Compact Core's inner sphere
 * before #468). {@link #throughCentre} gives the same places and texture as that pose, but keeps the outside wound the
 * right way, so the pose can scale by a positive number.
 */
public final class MeshWinding {
    private MeshWinding() {}

    /**
     * The unit face normal of a polygon (corners as x, y, z), by Newell's method: it sums over every edge, so a polygon
     * with a repeated corner (the pole quads of a sphere, whose first edge has no length) still gets its normal. It points
     * to the side the corners run counter-clockwise from. A polygon with no area gives (0, 0, 0).
     */
    public static double[] faceNormal(double[][] corners) {
        double nx = 0, ny = 0, nz = 0;
        for (int i = 0; i < corners.length; i++) {
            double[] a = corners[i], b = corners[(i + 1) % corners.length];
            nx += (a[1] - b[1]) * (a[2] + b[2]);
            ny += (a[2] - b[2]) * (a[0] + b[0]);
            nz += (a[0] - b[0]) * (a[1] + b[1]);
        }
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        return len < 1e-12 ? new double[]{0, 0, 0} : new double[]{nx / len, ny / len, nz / len};
    }

    /** The normal CCL's {@code CCModel.computeNormals} gives: (corner 1 - corner 0) x (last corner - corner 0), not normalised. */
    public static double[] firstEdgeNormal(double[][] corners) {
        double[] a = corners[0], b = corners[1], d = corners[corners.length - 1];
        return cross(sub(b, a), sub(d, a));
    }

    /**
     * Which old corner goes in each place when a polygon of {@code n} corners is turned round: the first corner stays,
     * the rest run backwards (a, b, c, d becomes a, d, c, b).
     */
    public static int[] reversed(int n) {
        int[] order = new int[n];
        for (int i = 1; i < n; i++) order[i] = n - i;
        return order;
    }

    /**
     * The polygon placed through the centre (every corner p becomes -p) and turned round ({@link #reversed}). Drawn
     * through a pose scaled by +s it lands exactly where the original lands through the same pose scaled by -s, with
     * the same texture on each corner, but still counter-clockwise from outside.
     */
    public static double[][] throughCentre(double[][] corners) {
        int[] order = reversed(corners.length);
        double[][] out = new double[corners.length][];
        for (int i = 0; i < corners.length; i++) {
            double[] c = corners[order[i]];
            out[i] = new double[]{-c[0], -c[1], -c[2]};
        }
        return out;
    }

    /** True when a 3x3 linear part (row major) mirrors space, which turns every face's winding round. */
    public static boolean flipsWinding(double[] m3) {
        double det = m3[0] * (m3[4] * m3[8] - m3[5] * m3[7])
                - m3[1] * (m3[3] * m3[8] - m3[5] * m3[6])
                + m3[2] * (m3[3] * m3[7] - m3[4] * m3[6]);
        return det < 0;
    }

    static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
