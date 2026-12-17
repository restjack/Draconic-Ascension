package dev.restjack.draconicascension.ui;

/**
 * The geometry and colour of a neighbour's wash in the Sides 3D view ({@link MultiblockSides}), drawn in 3D so it no
 * longer flickers (#531). Plain Java, so the tests read it directly.
 */
public final class SidesWash {
    private SidesWash() {}

    /** How far a wash sits outside its block (block lengths), so it never shares a face with the block. */
    public static final double OUT = 0.006;

    /**
     * The quads (x, y, z of four corners each) of the faces of the block at (x, y, z) that {@code toward} marks (by
     * side), each {@link #OUT} outside the block.
     */
    public static float[] quads(double x, double y, double z, boolean[] toward) {
        double[][] uv = {{-0.5, -0.5}, {0.5, -0.5}, {0.5, 0.5}, {-0.5, 0.5}};
        double grow = 1 + 2 * OUT;
        int n = 0;
        for (boolean t : toward) if (t) n++;
        float[] out = new float[n * 12];
        int i = 0;
        for (int side = 0; side < 6; side++) {
            if (!toward[side]) continue;
            for (int k = 0; k < 4; k++) {
                double[] p = SceneView.onFace(side, uv[k][0], uv[k][1]);
                out[i++] = (float) (x + p[0] * grow);
                out[i++] = (float) (y + p[1] * grow);
                out[i++] = (float) (z + p[2] * grow);
            }
        }
        return out;
    }

    /** The wash with the white "pointed at" layer (0x50 white) laid over it, as one colour. */
    public static int litFill(int argb) {
        double a1 = (argb >>> 24) / 255.0, a2 = 0x50 / 255.0, a = a2 + a1 * (1 - a2);
        int out = (int) Math.round(a * 255) << 24;
        for (int sh = 0; sh <= 16; sh += 8) {
            double c1 = argb >> sh & 0xFF, v = (255 * a2 + c1 * a1 * (1 - a2)) / a;
            out |= (int) Math.round(Math.max(0, Math.min(255, v))) << sh;
        }
        return out;
    }
}
