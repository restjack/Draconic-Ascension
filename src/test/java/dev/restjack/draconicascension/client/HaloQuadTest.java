package dev.restjack.draconicascension.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * Issue #225: the status glow halo (every crystal and the Portal Pedestal orb) must sit on the crystal's core from every
 * side and for every way the camera turns, and the quad must stay symmetric about that point.
 */
class HaloQuadTest {
    private static final float EPS = 1.0E-4F;
    /** A block somewhere in the world, its crystal core at (0.5, 0.62, 0.5) in block space (the Rift Crystal's). */
    private static final float BX = 120, BY = 64, BZ = -37, CX = 0.5F, CY = 0.62F, CZ = 0.5F;

    /** Eyes all around the block: the four corners (opposite pairs), above, below, close and far. */
    private static final float[][] EYES = {
            {BX + 2.5F, BY + 1.6F, BZ + 2.5F}, {BX - 1.5F, BY + 1.6F, BZ - 1.5F},
            {BX - 1.5F, BY + 1.6F, BZ + 2.5F}, {BX + 2.5F, BY + 1.6F, BZ - 1.5F},
            {BX + 0.5F, BY + 4F, BZ + 0.6F}, {BX + 0.4F, BY - 2F, BZ + 0.5F},
            {BX + 1.2F, BY + 0.7F, BZ + 0.9F}, {BX - 14F, BY + 9F, BZ + 21F}};

    /** Turns away from looking at the core (degrees added to yRot / xRot), out to the edges of the screen and beyond. */
    private static final float[][] TURNS = {{0, 0}, {25, 0}, {-25, 0}, {0, 20}, {0, -20}, {35, 25}, {-35, -25}, {170, 10}};

    /** The camera's rotation (x, y, z, w), made the way Minecraft's Camera makes it: rotationYXZ(pi - yRot, -xRot, 0). */
    private static float[] camera(float yRot, float xRot) {
        double a = (Math.PI - Math.toRadians(yRot)) / 2, b = -Math.toRadians(xRot) / 2;
        float sa = (float) Math.sin(a), ca = (float) Math.cos(a), sb = (float) Math.sin(b), cb = (float) Math.cos(b);
        // qY(a) * qX(b)
        return new float[]{ca * sb, sa * cb, -sa * sb, ca * cb};
    }

    /** yRot / xRot that look along d, as Minecraft defines them. */
    private static float[] look(float[] d) {
        float yRot = (float) Math.toDegrees(Math.atan2(-d[0], d[2]));
        float xRot = (float) Math.toDegrees(-Math.atan2(d[1], Math.sqrt(d[0] * d[0] + d[2] * d[2])));
        return new float[]{yRot, xRot};
    }

    /** The core relative to the eye: what the block renderer's pose gives (the block's offset from the camera). */
    private static float[] coreFrom(float[] eye) {
        return new float[]{BX - eye[0] + CX, BY - eye[1] + CY, BZ - eye[2] + CZ};
    }

    private static float len(float[] v) {
        return (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    /** Sine of the angle between a and b: 0 when they point along the same line. */
    private static float offLine(float[] a, float[] b) {
        float x = a[1] * b[2] - a[2] * b[1], y = a[2] * b[0] - a[0] * b[2], z = a[0] * b[1] - a[1] * b[0];
        return (float) Math.sqrt(x * x + y * y + z * z) / (len(a) * len(b));
    }

    private static float[] sub(float[] a, float[] b) {
        return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    @Test
    void cameraRotationMatchesMinecraft() {
        // facing south (yRot 0) looks along +z; facing west (90) along -x; looking straight down (xRot 90) along -y
        float[] q = camera(0, 0);
        assertArrayEquals(new float[]{0, 0, 1}, HaloQuad.rotate(0, 0, -1, q[0], q[1], q[2], q[3]), EPS);
        q = camera(90, 0);
        assertArrayEquals(new float[]{-1, 0, 0}, HaloQuad.rotate(0, 0, -1, q[0], q[1], q[2], q[3]), EPS);
        q = camera(0, 90);
        assertArrayEquals(new float[]{0, -1, 0}, HaloQuad.rotate(0, 0, -1, q[0], q[1], q[2], q[3]), EPS);
    }

    @Test
    void haloStaysOnTheLineFromTheEyeThroughTheCore() {
        for (float[] eye : EYES) {
            float[] core = coreFrom(eye);
            for (float front : new float[]{0, 0.07F, 0.12F}) {
                float[] c = HaloQuad.centre(core[0], core[1], core[2], front);
                assertEquals(0, offLine(c, core), EPS, "off the line of sight");
                assertEquals(len(core) - front, len(c), EPS);
                assertTrue(dot(c, core) > 0, "on the eye's side of the core, not behind the eye");
            }
        }
    }

    @Test
    void quadIsSymmetricAboutTheCoreForEveryCameraTurn() {
        float r = 0.13F;
        for (float[] eye : EYES) {
            float[] core = coreFrom(eye);
            float[] at = look(core);
            float[] c = HaloQuad.centre(core[0], core[1], core[2], 0.12F);
            for (float[] t : TURNS) {
                float[] q = camera(at[0] + t[0], Math.max(-90, Math.min(90, at[1] + t[1])));
                float[][] v = HaloQuad.corners(c, q[0], q[1], q[2], q[3], r);
                float[] mid = new float[3];
                for (float[] p : v) for (int i = 0; i < 3; i++) mid[i] += p[i] / 4;
                // the quad's centre is on the eye-to-core line, so on screen it sits on the core
                assertEquals(0, len(sub(mid, c)), EPS, "quad not centred");
                assertEquals(0, offLine(mid, core), EPS, "quad centre off the core's line of sight");
                // opposite corners mirror through the centre; every corner the same distance out
                for (int i = 0; i < 2; i++) {
                    float[] m = {(v[i][0] + v[i + 2][0]) / 2, (v[i][1] + v[i + 2][1]) / 2, (v[i][2] + v[i + 2][2]) / 2};
                    assertEquals(0, len(sub(m, c)), EPS);
                }
                for (float[] p : v) assertEquals(r * Math.sqrt(2), len(sub(p, c)), EPS);
                // flat in the camera's view plane (square to its forward axis)
                float[] forward = HaloQuad.rotate(0, 0, -1, q[0], q[1], q[2], q[3]);
                for (float[] p : v) assertEquals(0, dot(sub(p, c), forward), EPS);
            }
        }
    }

    @Test
    void oldPlacementDriftedWhenTheViewTurned() {
        // what #225 saw: pulled along the camera's forward axis after turning, the halo left the core's line of sight
        float[] eye = EYES[1];
        float[] core = coreFrom(eye);
        float[] at = look(core);
        float[] q = camera(at[0] + 35, at[1] + 25);
        float[] back = HaloQuad.rotate(0, 0, 0.12F, q[0], q[1], q[2], q[3]);
        float[] old = {core[0] + back[0], core[1] + back[1], core[2] + back[2]};
        assertTrue(offLine(old, core) > 0.01F, "the old way moves off the core");
        float[] now = HaloQuad.centre(core[0], core[1], core[2], 0.12F);
        assertEquals(0, offLine(now, core), EPS);
    }

    @Test
    void eyeInsideTheCoreLeavesItInPlace() {
        float[] c = HaloQuad.centre(0, 0.02F, 0, 0.12F);
        assertArrayEquals(new float[]{0, 0.02F, 0}, c, EPS);
    }
}
