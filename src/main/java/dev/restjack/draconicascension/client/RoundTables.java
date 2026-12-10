package dev.restjack.draconicascension.client;

/**
 * #261: sin / cos tables for the round shapes the block renderers draw every frame (the gadget bands and orbs, the
 * Pedestal floor ring, the Rift portal starfield). Each table is filled once with the very maths the old per-frame code
 * used (the same doubles, cast to float the same way), so the shapes come out with the same floats. Plain maths (no
 * Minecraft), unit-tested against the old code ({@code RoundTablesTest}).
 */
public final class RoundTables {
    private RoundTables() {}

    /** Floats per segment in {@link #stepped} and {@link #indexed}: cos a0, sin a0, cos a1, sin a1, cos mid, sin mid. */
    public static final int STRIDE = 6;

    /** Segment i of {@code seg} from a0 = i * 2pi / seg to a1 = a0 + 2pi / seg. */
    public static float[] stepped(int seg) {
        float[] t = new float[seg * STRIDE];
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            put(t, i, a0, a1);
        }
        return t;
    }

    /** Segment i of {@code seg} from a0 = i * 2pi / seg to a1 = (i + 1) * 2pi / seg. */
    public static float[] indexed(int seg) {
        float[] t = new float[seg * STRIDE];
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            put(t, i, a0, a1);
        }
        return t;
    }

    private static void put(float[] t, int i, double a0, double a1) {
        int o = i * STRIDE;
        t[o] = (float) Math.cos(a0);
        t[o + 1] = (float) Math.sin(a0);
        t[o + 2] = (float) Math.cos(a1);
        t[o + 3] = (float) Math.sin(a1);
        t[o + 4] = (float) Math.cos((a0 + a1) / 2);
        t[o + 5] = (float) Math.sin((a0 + a1) / 2);
    }

    /**
     * A unit lat-long sphere, {@code lat} bands of {@code lon} quads, bottom to top: per quad its 4 corners (x, y, z), in
     * the order (lat0, lon0), (lat1, lon0), (lat1, lon1), (lat0, lon1).
     */
    public static float[] sphere(int lat, int lon) {
        float[] t = new float[lat * lon * 12];
        int o = 0;
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat - Math.PI / 2, t1 = Math.PI * (i + 1) / lat - Math.PI / 2;
            for (int j = 0; j < lon; j++) {
                double a0 = Math.PI * 2 * j / lon, a1 = Math.PI * 2 * (j + 1) / lon;
                o = point(t, o, t0, a0);
                o = point(t, o, t1, a0);
                o = point(t, o, t1, a1);
                o = point(t, o, t0, a1);
            }
        }
        return t;
    }

    private static int point(float[] t, int o, double lat, double lon) {
        t[o] = (float) (Math.cos(lat) * Math.cos(lon));
        t[o + 1] = (float) Math.sin(lat);
        t[o + 2] = (float) (Math.cos(lat) * Math.sin(lon));
        return o + 3;
    }
}
