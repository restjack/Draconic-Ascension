package dev.restjack.draconicascension.fusion;

import java.util.Random;

/**
 * #294: the Fusion Conductor's beams and lightning arcs, worked out in plain doubles into scratch arrays. They used to
 * make CCL Vector3s for every segment (about twenty for each beam piece, sixteen pieces an arc). The steps are CCL's
 * (Vector3 copy, subtract, normalize, perpendicular, crossProduct, add, multiply) in the same order, so every vertex
 * is the same float as before. GameTest {@code fusion_beam_math_matches_ccl} checks that against CCL itself.
 */
public final class ConductorBeams {
    private ConductorBeams() {}

    /** Vertices of one beam: two crossed quads, both sides drawn. */
    public static final int BEAM_VERTS = 16;
    /** Floats of one beam: x, y, z, u, v per vertex (u already scaled to the texture). */
    public static final int BEAM_FLOATS = BEAM_VERTS * 5;
    /** Segments of one arc. */
    public static final int ARC_SEGS = 8;
    /** Doubles of one arc's points: the start, the bent points, the end; x, y, z each. */
    public static final int ARC_DOUBLES = (ARC_SEGS + 1) * 3;

    /**
     * One beam from {@code f} to {@code t}: two crossed quads with a scrolling texture. Writes {@link #BEAM_FLOATS}
     * floats into {@code out}; false (nothing written) when the two ends are under 0.01 apart.
     */
    public static boolean beam(double fx, double fy, double fz, double tx, double ty, double tz, float width, float time, float[] out) {
        // dir = to.copy().subtract(from)
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.01) return false;
        // dir.normalize()
        double inv = 1 / Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx *= inv;
        dy *= inv;
        dz *= inv;
        // pa = dir.copy().perpendicular().normalize().multiply(width)
        double ax, ay, az;
        if (dz == 0) { // zCrossProduct
            ax = dy;
            ay = -dx;
            az = 0;
        } else {       // xCrossProduct
            ax = 0;
            ay = dz;
            az = -dy;
        }
        double m = Math.sqrt(ax * ax + ay * ay + az * az);
        if (m != 0) {
            double k = 1 / m;
            ax *= k;
            ay *= k;
            az *= k;
        }
        ax *= width;
        ay *= width;
        az *= width;
        // pb = dir.copy().crossProduct(pa).normalize().multiply(width)
        double bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;
        m = Math.sqrt(bx * bx + by * by + bz * bz);
        if (m != 0) {
            double k = 1 / m;
            bx *= k;
            by *= k;
            bz *= k;
        }
        bx *= width;
        by *= width;
        bz *= width;
        float v0 = time / -15F, v1 = v0 + (float) len * 0.2F;
        int i = quads(out, 0, fx, fy, fz, tx, ty, tz, ax, ay, az, v0, v1);
        quads(out, i, fx, fy, fz, tx, ty, tz, bx, by, bz, v0, v1);
        return true;
    }

    /** The two faces of one quad (a1 a2 b2 b1, then back), offset by {@code o}. Returns the next free index. */
    private static int quads(float[] out, int i, double fx, double fy, double fz, double tx, double ty, double tz,
            double ox, double oy, double oz, float v0, float v1) {
        double a1x = fx + ox, a1y = fy + oy, a1z = fz + oz, a2x = fx - ox, a2y = fy - oy, a2z = fz - oz;
        double b1x = tx + ox, b1y = ty + oy, b1z = tz + oz, b2x = tx - ox, b2y = ty - oy, b2z = tz - oz;
        i = v(out, i, a1x, a1y, a1z, 0, v0);
        i = v(out, i, a2x, a2y, a2z, 1, v0);
        i = v(out, i, b2x, b2y, b2z, 1, v1);
        i = v(out, i, b1x, b1y, b1z, 0, v1);
        i = v(out, i, b1x, b1y, b1z, 0, v1);
        i = v(out, i, b2x, b2y, b2z, 1, v1);
        i = v(out, i, a2x, a2y, a2z, 1, v0);
        return v(out, i, a1x, a1y, a1z, 0, v0);
    }

    private static int v(float[] out, int i, double x, double y, double z, float u, float v) {
        out[i] = (float) x;
        out[i + 1] = (float) y;
        out[i + 2] = (float) z;
        out[i + 3] = u * 0.53F;
        out[i + 4] = v;
        return i + 5;
    }

    /**
     * One lightning arc from {@code f} to {@code t}: {@link #ARC_SEGS} segments, the inner points pushed sideways by
     * {@code r} (most in the middle). Writes {@link #ARC_DOUBLES} doubles into {@code out}: point 0 is {@code f}.
     */
    public static void arc(Random r, double fx, double fy, double fz, double tx, double ty, double tz, double[] out) {
        out[0] = fx;
        out[1] = fy;
        out[2] = fz;
        for (int i = 1; i <= ARC_SEGS; i++) {
            double t = i / (double) ARC_SEGS;
            // from.copy().add(to.copy().subtract(from).multiply(t))
            double px = fx + (tx - fx) * t, py = fy + (ty - fy) * t, pz = fz + (tz - fz) * t;
            if (i < ARC_SEGS) {
                double amp = Math.sin(Math.PI * t) * 0.18;
                px += (r.nextDouble() - 0.5) * amp;
                py += (r.nextDouble() - 0.5) * amp * 0.5;
                pz += (r.nextDouble() - 0.5) * amp;
            }
            out[i * 3] = px;
            out[i * 3 + 1] = py;
            out[i * 3 + 2] = pz;
        }
    }
}
