package dev.restjack.draconicascension.weave.client;

/**
 * #261: the Weave gem's red round brilliant (I/O, Relay, and the Tap at half size), built once. The renderer used to work
 * out every corner with sin / cos each frame; now it reads these tables and only the colour (alpha) changes per frame.
 * Plain maths (no Minecraft), unit-tested against the old per-frame build ({@code WeaveGemGeoTest}): the same floats.
 */
final class WeaveGemGeo {
    private WeaveGemGeo() {}

    static final int SEG = 8;
    /** Girdle radius, crown height (to the table) and pavilion depth (to the point), in blocks. */
    static final float R = 4F / 16F, CROWN = 2F / 16F, PAVILION = 4F / 16F;

    /** Per segment, 3 quads (table wedge, crown facet, pavilion facet), 4 corners each: x, y, z. */
    static final float[] QUADS = new float[SEG * 3 * 12];
    /** Per segment, the 3 quads' normals: x, y, z. */
    static final float[] NORMALS = new float[SEG * 3 * 3];
    /** Per segment, the crown and the pavilion facet's shade (1 = the colour, lower toward black). */
    static final float[] CROWN_SHADE = new float[SEG], PAVILION_SHADE = new float[SEG];
    /** Per segment, 4 edge lines (girdle, table, crown, pavilion): x1, y1, z1, x2, y2, z2. */
    static final float[] EDGES = new float[SEG * 4 * 6];

    static {
        float table = R * 0.55F;
        for (int i = 0; i < SEG; i++) {
            double a0 = Math.PI * 2 * i / SEG, a1 = Math.PI * 2 * (i + 1) / SEG;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            float facing = 0.5F + 0.5F * (float) Math.cos((a0 + a1) / 2 - 0.8), alt = (i & 1) == 0 ? 0.08F : -0.08F;
            CROWN_SHADE[i] = 0.55F + 0.45F * facing + alt;
            PAVILION_SHADE[i] = 0.3F + 0.4F * facing - alt;
            int q = i * 36, n = i * 9;
            // table (a fan of thin quads to the centre)
            put(QUADS, q, 0, CROWN, 0, 0, CROWN, 0, c1 * table, CROWN, s1 * table, c0 * table, CROWN, s0 * table);
            put(NORMALS, n, 0, 1, 0);
            // crown facet
            put(QUADS, q + 12, c0 * table, CROWN, s0 * table, c1 * table, CROWN, s1 * table, c1 * R, 0, s1 * R, c0 * R, 0, s0 * R);
            put(NORMALS, n + 3, cm * 0.7F, 0.7F, sm * 0.7F);
            // pavilion facet
            put(QUADS, q + 24, c0 * R, 0, s0 * R, c1 * R, 0, s1 * R, 0, -PAVILION, 0, 0, -PAVILION, 0);
            put(NORMALS, n + 6, cm * 0.6F, -0.8F, sm * 0.6F);

            int e = i * 24;
            put(EDGES, e, c0 * R, 0, s0 * R, c1 * R, 0, s1 * R);                          // girdle
            put(EDGES, e + 6, c0 * table, CROWN, s0 * table, c1 * table, CROWN, s1 * table); // table
            put(EDGES, e + 12, c0 * table, CROWN, s0 * table, c0 * R, 0, s0 * R);           // crown
            put(EDGES, e + 18, c0 * R, 0, s0 * R, 0, -PAVILION, 0);                         // pavilion
        }
    }

    private static void put(float[] to, int at, float... v) {
        System.arraycopy(v, 0, to, at, v.length);
    }
}
