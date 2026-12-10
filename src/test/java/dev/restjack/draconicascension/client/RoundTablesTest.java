package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #261: the round shapes read sin / cos from {@link RoundTables} instead of working them out every frame. Each test
 * builds the vertex list both ways: {@code old*} is a copy of the old per-frame code (LookGeo.band / sphere, the
 * Pedestal floor ring, the Rift starfield fan, as on main before #261), {@code new*} the same quads from the table, and
 * the two lists must hold the very same floats (bit for bit), for several sizes.
 */
class RoundTablesTest {
    /** One vertex as x, y, z, nx, ny, nz (the colour and light are the caller's, unchanged). */
    private static void v(List<float[]> out, float x, float y, float z, float nx, float ny, float nz) {
        out.add(new float[]{x, y, z, nx, ny, nz});
    }

    private static void quad(List<float[]> out, float nx, float ny, float nz, float... q) {
        for (int i = 0; i < 4; i++) v(out, q[i * 3], q[i * 3 + 1], q[i * 3 + 2], nx, ny, nz);
    }

    private static void same(List<float[]> a, List<float[]> b) {
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++)
            for (int k = 0; k < a.get(i).length; k++)
                assertEquals(Float.floatToIntBits(a.get(i)[k]), Float.floatToIntBits(b.get(i)[k]), "vertex " + i + " value " + k);
    }

    // ------------------------------------------------------------------ LookGeo.band (Pedestal gyro rings, gadget looks)

    private static List<float[]> oldBand(float r, float w, float h) {
        List<float[]> out = new ArrayList<>();
        int seg = 32;
        float ri = r - w;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            quad(out, 0, 1, 0, c0 * r, h, s0 * r, c0 * ri, h, s0 * ri, c1 * ri, h, s1 * ri, c1 * r, h, s1 * r);
            quad(out, 0, -1, 0, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri);
            quad(out, cm, 0, sm, c0 * r, -h, s0 * r, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * r, -h, s1 * r);
            quad(out, -cm, 0, -sm, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
        }
        return out;
    }

    private static List<float[]> newBand(float r, float w, float h) {
        List<float[]> out = new ArrayList<>();
        float ri = r - w;
        float[] t = RoundTables.stepped(32);
        for (int o = 0; o < t.length; o += RoundTables.STRIDE) {
            float c0 = t[o], s0 = t[o + 1], c1 = t[o + 2], s1 = t[o + 3], cm = t[o + 4], sm = t[o + 5];
            quad(out, 0, 1, 0, c0 * r, h, s0 * r, c0 * ri, h, s0 * ri, c1 * ri, h, s1 * ri, c1 * r, h, s1 * r);
            quad(out, 0, -1, 0, c0 * r, -h, s0 * r, c1 * r, -h, s1 * r, c1 * ri, -h, s1 * ri, c0 * ri, -h, s0 * ri);
            quad(out, cm, 0, sm, c0 * r, -h, s0 * r, c0 * r, h, s0 * r, c1 * r, h, s1 * r, c1 * r, -h, s1 * r);
            quad(out, -cm, 0, -sm, c0 * ri, -h, s0 * ri, c1 * ri, -h, s1 * ri, c1 * ri, h, s1 * ri, c0 * ri, h, s0 * ri);
        }
        return out;
    }

    @Test
    void bandIsTheSame() {
        // the Pedestal's gyro rings and Rift ring, and a few odd sizes
        float[][] sizes = {{0.135F, 0.012F, 0.003F}, {0.2F, 0.01F, 0.002F}, {0.3F, 0.05F, 0.02F}, {1.7F, 0.33F, 0.11F}};
        for (float[] s : sizes) {
            List<float[]> a = oldBand(s[0], s[1], s[2]);
            assertEquals(32 * 16, a.size());
            same(a, newBand(s[0], s[1], s[2]));
        }
    }

    // ------------------------------------------------------------------ LookGeo.sphere (Pedestal orb core, gadget looks)

    private static float[] pt(double lat, double lon) {
        return new float[]{(float) (Math.cos(lat) * Math.cos(lon)), (float) Math.sin(lat), (float) (Math.cos(lat) * Math.sin(lon))};
    }

    private static List<float[]> oldSphere(float r) {
        List<float[]> out = new ArrayList<>();
        int lat = 8, lon = 12;
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat - Math.PI / 2, t1 = Math.PI * (i + 1) / lat - Math.PI / 2;
            for (int j = 0; j < lon; j++) {
                double a0 = Math.PI * 2 * j / lon, a1 = Math.PI * 2 * (j + 1) / lon;
                float[][] pts = {pt(t0, a0), pt(t1, a0), pt(t1, a1), pt(t0, a1)};
                for (float[] q : pts) v(out, q[0] * r, q[1] * r, q[2] * r, q[0], q[1], q[2]);
            }
        }
        return out;
    }

    private static List<float[]> newSphere(float r) {
        List<float[]> out = new ArrayList<>();
        float[] q = RoundTables.sphere(8, 12);
        for (int k = 0; k < q.length; k += 3) v(out, q[k] * r, q[k + 1] * r, q[k + 2] * r, q[k], q[k + 1], q[k + 2]);
        return out;
    }

    @Test
    void sphereIsTheSame() {
        for (float r : new float[]{0.055F, 0.1F, 0.37F, 1F, 2.5F}) {
            List<float[]> a = oldSphere(r);
            assertEquals(8 * 12 * 4, a.size());
            same(a, newSphere(r));
        }
    }

    // ------------------------------------------------------------------ the Pedestal floor ring (annulus)

    private static List<float[]> oldAnnulus(float r0, float r1) {
        List<float[]> out = new ArrayList<>();
        int seg = 64;
        float y = 0.02F;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            v(out, c0 * r0, y, s0 * r0, 0, 1, 0);
            v(out, c0 * r1, y, s0 * r1, 0, 1, 0);
            v(out, c1 * r1, y, s1 * r1, 0, 1, 0);
            v(out, c1 * r0, y, s1 * r0, 0, 1, 0);
        }
        return out;
    }

    private static List<float[]> newAnnulus(float r0, float r1) {
        List<float[]> out = new ArrayList<>();
        float y = 0.02F;
        float[] t = RoundTables.indexed(64);
        for (int o = 0; o < t.length; o += RoundTables.STRIDE) {
            float c0 = t[o], s0 = t[o + 1], c1 = t[o + 2], s1 = t[o + 3];
            v(out, c0 * r0, y, s0 * r0, 0, 1, 0);
            v(out, c0 * r1, y, s0 * r1, 0, 1, 0);
            v(out, c1 * r1, y, s1 * r1, 0, 1, 0);
            v(out, c1 * r0, y, s1 * r0, 0, 1, 0);
        }
        return out;
    }

    @Test
    void floorRingIsTheSame() {
        float line = 1.2F / 16F;
        for (int radius = 1; radius <= 8; radius++) { // every Pedestal radius, its three rings
            float rad = radius;
            same(oldAnnulus(rad - line, rad + line), newAnnulus(rad - line, rad + line));
            same(oldAnnulus(rad - 0.2F, rad - line), newAnnulus(rad - 0.2F, rad - line));
            same(oldAnnulus(rad + line, rad + 0.2F), newAnnulus(rad + line, rad + 0.2F));
        }
    }

    // ------------------------------------------------------------------ the Rift portal's starfield fan

    private static List<float[]> oldFan(float pr) {
        List<float[]> out = new ArrayList<>();
        int seg = 24;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float x0 = pr * (float) Math.cos(a0), z0 = pr * (float) Math.sin(a0), x1 = pr * (float) Math.cos(a1), z1 = pr * (float) Math.sin(a1);
            fan(out, x0, z0, x1, z1);
        }
        return out;
    }

    private static List<float[]> newFan(float pr) {
        List<float[]> out = new ArrayList<>();
        float[] t = RoundTables.stepped(24);
        for (int o = 0; o < t.length; o += RoundTables.STRIDE) {
            float x0 = pr * t[o], z0 = pr * t[o + 1], x1 = pr * t[o + 2], z1 = pr * t[o + 3];
            fan(out, x0, z0, x1, z1);
        }
        return out;
    }

    private static void fan(List<float[]> out, float x0, float z0, float x1, float z1) {
        v(out, 0, 0, 0, 0, 0, 0);
        v(out, x1, 0, z1, 0, 0, 0);
        v(out, x0, 0, z0, 0, 0, 0);
        v(out, 0, 0, 0, 0, 0, 0);
        v(out, 0, 0, 0, 0, 0, 0);
        v(out, x0, 0, z0, 0, 0, 0);
        v(out, x1, 0, z1, 0, 0, 0);
        v(out, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void portalFanIsTheSame() {
        for (float pr : new float[]{0.375F * 0.9F, 0.3F, 0.5F, 1.25F}) same(oldFan(pr), newFan(pr));
    }
}
