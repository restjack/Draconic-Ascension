package dev.restjack.draconicascension.grinder.client;

/**
 * #261: the Mob Grinder's sword in its own frame, built once. The renderer used to make every face's corner, UV and
 * normal arrays (and a vector per corner) each frame; now it reads these tables and only moves each corner with the
 * sword's placement. Plain maths (no Minecraft), unit-tested against the old per-frame build ({@code SwordMeshTest}).
 * <p>
 * Order: per part, per face, both windings (the front four corners, then the same four the other way round), as the
 * old loop drew them.
 */
final class SwordMesh {
    private SwordMesh() {}

    /**
     * The sword's boxes in its own frame (block units: blade along +y with the tip up, flat across z, the pommel at
     * y -0.51), each {x0, y0, z0, x1, y1, z1, u0, v0, u1, v1}: every side face shows the part's texture region (pixels),
     * its top edge up the sword. Regions are drawn by tools/make_machine_art.py.
     */
    static final double[][] PARTS = {
            {-0.02, -0.51, -0.03, 0.02, -0.46, 0.03, 8, 0, 12, 4},       // pommel
            {-0.015, -0.46, -0.02, 0.015, -0.30, 0.02, 4, 4, 8, 10},     // grip
            {-0.025, -0.30, -0.13, 0.025, -0.24, 0.13, 4, 0, 8, 4},      // guard
            {-0.012, -0.24, -0.045, 0.012, 0.28, 0.045, 0, 2, 4, 12},    // blade
            {-0.008, 0.28, -0.022, 0.008, 0.33, 0.022, 0, 0, 4, 2},      // tip
    };

    /** Faces (6 per part) and corners (8 per face: 4 per winding). */
    static final int FACES = PARTS.length * 6, CORNERS = FACES * 8;
    /** Per corner: x, y, z (sword frame). */
    static final double[] POS = new double[CORNERS * 3];
    /** Per corner: u, v. */
    static final float[] UV = new float[CORNERS * 2];
    /** Per face: its outward normal (sword frame); the second winding uses it negated. */
    static final double[] NORMAL = new double[FACES * 3];

    static {
        int face = 0, corner = 0;
        for (double[] p : PARTS) {
            double x0 = p[0], y0 = p[1], z0 = p[2], x1 = p[3], y1 = p[4], z1 = p[5];
            float u0 = (float) p[6] / 16F, v0 = (float) p[7] / 16F, u1 = (float) p[8] / 16F, v1 = (float) p[9] / 16F;
            // each face: top-left, top-right, bottom-right, bottom-left as seen from outside, then its normal
            double[][][] faces = {
                    {{x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}, {0, 0, -1}},
                    {{x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}, {0, 0, 1}},
                    {{x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}, {-1, 0, 0}},
                    {{x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}, {1, 0, 0}},
                    {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}, {0, 1, 0}},
                    {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {0, -1, 0}},
            };
            float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
            for (double[][] f : faces) {
                System.arraycopy(f[4], 0, NORMAL, face++ * 3, 3);
                for (int side = 0; side < 2; side++)
                    for (int k = 0; k < 4; k++) {
                        int c = side == 0 ? k : 3 - k;
                        System.arraycopy(f[c], 0, POS, corner * 3, 3);
                        UV[corner * 2] = uv[c][0];
                        UV[corner * 2 + 1] = uv[c][1];
                        corner++;
                    }
            }
        }
    }
}
