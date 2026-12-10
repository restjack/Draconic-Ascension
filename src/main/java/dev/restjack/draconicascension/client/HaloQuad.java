package dev.restjack.draconicascension.client;

/**
 * Where a camera-facing halo goes (#225): the status glow in every crystal's core ({@link StatusGlowRenderer}) and the
 * halo behind the Portal Pedestal orb. Plain maths on float arrays (no Minecraft or JOML classes), so it is unit tested.
 * <p>
 * Positions are camera-relative: the eye is at the origin, as in the block renderer's pose. The halo's centre is the
 * core pulled {@code front} toward the eye along the line from the core to the eye, so it stays on that line (centred
 * on the core from every side); the quad is then turned to face the camera, symmetric about that centre. It used to be
 * pulled along the camera's own forward axis after turning; that axis only passes through the core when the core is in
 * the middle of the screen, so the halo slid off the crystal as the view turned.
 */
public final class HaloQuad {
    private HaloQuad() {}

    /** The core (camera-relative) moved {@code front} toward the eye; not moved when the eye is that close. */
    public static float[] centre(float x, float y, float z, float front) {
        float dist = (float) Math.sqrt(x * x + y * y + z * z);
        float k = front != 0 && dist > Math.abs(front) + 1.0E-3F ? 1 - front / dist : 1;
        return new float[]{x * k, y * k, z * k};
    }

    /**
     * The quad's four corners (camera-relative), half size {@code r}, turned by the camera's rotation (quaternion
     * qx, qy, qz, qw) about {@code centre}: (-r, -r), (r, -r), (r, r), (-r, r) in the camera's right / up axes.
     */
    public static float[][] corners(float[] centre, float qx, float qy, float qz, float qw, float r) {
        float[][] local = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
        float[][] out = new float[4][];
        for (int i = 0; i < 4; i++) {
            float[] v = rotate(local[i][0], local[i][1], 0, qx, qy, qz, qw);
            out[i] = new float[]{centre[0] + v[0], centre[1] + v[1], centre[2] + v[2]};
        }
        return out;
    }

    /** (x, y, z) turned by the unit quaternion (qx, qy, qz, qw). */
    public static float[] rotate(float x, float y, float z, float qx, float qy, float qz, float qw) {
        // v + 2w (u x v) + 2 u x (u x v), u = (qx, qy, qz)
        float tx = 2 * (qy * z - qz * y), ty = 2 * (qz * x - qx * z), tz = 2 * (qx * y - qy * x);
        return new float[]{x + qw * tx + (qy * tz - qz * ty), y + qw * ty + (qz * tx - qx * tz), z + qw * tz + (qx * ty - qy * tx)};
    }

    /** Floats {@link #quad} writes: the 4 corners (x, y, z each), then the quad's back normal. */
    public static final int QUAD_FLOATS = 15;

    /**
     * #262: {@link #centre}, {@link #corners} and the back normal ({@link #rotate} of (0, 0, 1)) in one go, written into
     * {@code out} ({@value #QUAD_FLOATS} floats) instead of the eight small arrays those make. The same maths, step for
     * step, so the same floats ({@code HaloQuadTest}).
     */
    public static float[] quad(float x, float y, float z, float front, float qx, float qy, float qz, float qw, float r, float[] out) {
        float dist = (float) Math.sqrt(x * x + y * y + z * z);
        float k = front != 0 && dist > Math.abs(front) + 1.0E-3F ? 1 - front / dist : 1;
        float cx = x * k, cy = y * k, cz = z * k;
        rotate(-r, -r, 0, qx, qy, qz, qw, cx, cy, cz, out, 0);
        rotate(r, -r, 0, qx, qy, qz, qw, cx, cy, cz, out, 3);
        rotate(r, r, 0, qx, qy, qz, qw, cx, cy, cz, out, 6);
        rotate(-r, r, 0, qx, qy, qz, qw, cx, cy, cz, out, 9);
        rotateTo(0, 0, 1, qx, qy, qz, qw, out, 12);
        return out;
    }

    /** {@link #rotate} of (x, y, z), plus (ax, ay, az) (added as {@link #corners} adds the centre), into out[at..at+2]. */
    private static void rotate(float x, float y, float z, float qx, float qy, float qz, float qw, float ax, float ay, float az, float[] out, int at) {
        float tx = 2 * (qy * z - qz * y), ty = 2 * (qz * x - qx * z), tz = 2 * (qx * y - qy * x);
        out[at] = ax + (x + qw * tx + (qy * tz - qz * ty));
        out[at + 1] = ay + (y + qw * ty + (qz * tx - qx * tz));
        out[at + 2] = az + (z + qw * tz + (qx * ty - qy * tx));
    }

    /** {@link #rotate} of (x, y, z) into out[at..at+2]. */
    private static void rotateTo(float x, float y, float z, float qx, float qy, float qz, float qw, float[] out, int at) {
        float tx = 2 * (qy * z - qz * y), ty = 2 * (qz * x - qx * z), tz = 2 * (qx * y - qy * x);
        out[at] = x + qw * tx + (qy * tz - qz * ty);
        out[at + 1] = y + qw * ty + (qz * tx - qx * tz);
        out[at + 2] = z + qw * tz + (qx * ty - qy * tx);
    }
}
