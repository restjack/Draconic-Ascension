package dev.restjack.draconicascension.client;

import org.joml.Matrix4f;

/**
 * #294: where the Field and Ward crystals put their half crystal (upside down in the socket, turning), worked out
 * straight into the frame's Matrix4f. They used to build a CCL Matrix4 every frame (with a PoseStack and two Vector3s
 * for it) and copy it out. These are CCL's double steps (translate, rotate, scale, rotate, then toMatrix4f) in the same
 * order, so the floats are the same. GameTest {@code socket_crystal_pose_matches_ccl} checks that against CCL itself.
 */
public final class SocketCrystalPose {
    private SocketCrystalPose() {}

    /** CCL's {@code MathHelper.torad}. */
    static final double TORAD = 0.017453292519943;

    /**
     * The pose of a crystal at ({@code x}, {@code y}, {@code z}), turned upside down, scaled by {@code -scale}, then
     * turned {@code spin} radians round its own up axis. {@code m} is a scratch of 16 doubles (CCL's m00 to m33, row by
     * row), overwritten.
     */
    public static Matrix4f pose(double x, double y, double z, double scale, double spin, double[] m) {
        // new Matrix4(new PoseStack()): the identity
        for (int i = 0; i < 16; i++) m[i] = i % 5 == 0 ? 1 : 0;
        translate(m, x, y, z);
        rotate(m, 180 * TORAD, 1, 0, 0);
        double s = -scale;
        scale(m, s, s, s);
        rotate(m, spin, 0, 1, 0);
        // Matrix4.toMatrix4f: the same setters, then transpose
        Matrix4f mat = new Matrix4f();
        mat.m00((float) m[0]);
        mat.m01((float) m[1]);
        mat.m02((float) m[2]);
        mat.m03((float) m[3]);
        mat.m10((float) m[4]);
        mat.m11((float) m[5]);
        mat.m12((float) m[6]);
        mat.m13((float) m[7]);
        mat.m20((float) m[8]);
        mat.m21((float) m[9]);
        mat.m22((float) m[10]);
        mat.m23((float) m[11]);
        mat.m30((float) m[12]);
        mat.m31((float) m[13]);
        mat.m32((float) m[14]);
        mat.m33((float) m[15]);
        mat.transpose();
        return mat;
    }

    /** CCL Matrix4.translate. */
    private static void translate(double[] m, double x, double y, double z) {
        for (int r = 0; r < 4; r++) m[r * 4 + 3] += m[r * 4] * x + m[r * 4 + 1] * y + m[r * 4 + 2] * z;
    }

    /** CCL Matrix4.scale. */
    private static void scale(double[] m, double x, double y, double z) {
        for (int r = 0; r < 4; r++) {
            m[r * 4] *= x;
            m[r * 4 + 1] *= y;
            m[r * 4 + 2] *= z;
        }
    }

    /** CCL Matrix4.rotate(angle, axis). */
    private static void rotate(double[] m, double angle, double ax, double ay, double az) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        double mc = 1.0f - c;
        double xy = ax * ay, yz = ay * az, xz = ax * az;
        double xs = ax * s, ys = ay * s, zs = az * s;
        double f00 = ax * ax * mc + c, f10 = xy * mc + zs, f20 = xz * mc - ys;
        double f01 = xy * mc - zs, f11 = ay * ay * mc + c, f21 = yz * mc + xs;
        double f02 = xz * mc + ys, f12 = yz * mc - xs, f22 = az * az * mc + c;
        for (int r = 0; r < 4; r++) {
            int i = r * 4;
            double r0 = m[i], r1 = m[i + 1], r2 = m[i + 2];
            m[i] = r0 * f00 + r1 * f10 + r2 * f20;
            m[i + 1] = r0 * f01 + r1 * f11 + r2 * f21;
            m[i + 2] = r0 * f02 + r1 * f12 + r2 * f22;
        }
    }
}
