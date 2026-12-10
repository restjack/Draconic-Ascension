package dev.restjack.draconicascension.client;

import codechicken.lib.math.MathHelper;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.fusion.ConductorBeams;
import net.minecraft.gametest.framework.GameTestHelper;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * #294: renderers that stopped making CCL objects every frame must draw the very same floats. Each test runs the old
 * code (copied from main before #294, on the real CCL Matrix4 / Vector3, which the test server loads) and the new
 * scratch maths on many inputs, and compares them bit for bit. The renderers themselves are client only, so the
 * inputs are the ranges they use, not the renderer classes.
 */
public final class RenderScratchGameTests {
    private RenderScratchGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("socket_crystal_pose_matches_ccl", DAGameTests.AIR_5x4x5, 20, RenderScratchGameTests::crystalPose),
                new DAGameTests.Test("fusion_beam_math_matches_ccl", DAGameTests.AIR_5x4x5, 20, RenderScratchGameTests::fusionBeams));
    }

    // ------------------------------------------------------------------ Field / Ward crystal pose

    private static final double SOCKET_Y = 5 / 16D, CRYSTAL_SCALE = 0.55; // FieldCrystalModel and WardModel (the same)

    /** FieldCrystalModel / WardModel crystalMat(time).toMatrix4f() before #294 (new Matrix4() is the identity, as new Matrix4(new PoseStack()) was). */
    private static Matrix4f oldPose(float time) {
        Matrix4 mat = new Matrix4();
        mat.translate(0.5, SOCKET_Y - 0.005, 0.5);
        mat.rotate(180 * MathHelper.torad, new Vector3(1, 0, 0));
        mat.scale(-CRYSTAL_SCALE);
        mat.rotate(time / 400F, new Vector3(0, 1, 0));
        return mat.toMatrix4f();
    }

    static void crystalPose(GameTestHelper helper) {
        helper.assertValueEqual(SocketCrystalPose.TORAD, MathHelper.torad, "torad");
        double[] scratch = new double[16];
        Random rnd = new Random(294);
        float[] a = new float[16], b = new float[16];
        for (int n = 0; n < 20_000; n++) {
            float time = n < 100 ? n * 0.37F : rnd.nextFloat() * 24000 * (n % 3 == 0 ? 50 : 1); // also long-running clocks
            oldPose(time).get(a);
            SocketCrystalPose.pose(0.5, SOCKET_Y - 0.005, 0.5, CRYSTAL_SCALE, time / 400F, scratch).get(b);
            for (int k = 0; k < 16; k++)
                if (Float.floatToRawIntBits(a[k]) != Float.floatToRawIntBits(b[k]))
                    helper.fail("crystal pose at time " + time + ", value " + k + ": old " + a[k] + ", new " + b[k]);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ Fusion Conductor beams and arcs

    /** RenderTileFusionConductor.beam before #294, writing x, y, z, u, v per vertex. */
    private static void oldBeam(List<Float> out, Vector3 from, Vector3 to, float width, float time) {
        Vector3 dir = to.copy().subtract(from);
        double len = dir.mag();
        if (len < 0.01) return;
        dir.normalize();
        Vector3 pa = dir.copy().perpendicular().normalize().multiply(width);
        Vector3 pb = dir.copy().crossProduct(pa).normalize().multiply(width);
        float v0 = time / -15F, v1 = v0 + (float) len * 0.2F;
        for (Vector3 off : new Vector3[]{pa, pb}) {
            Vector3 a1 = from.copy().add(off), a2 = from.copy().subtract(off), b1 = to.copy().add(off), b2 = to.copy().subtract(off);
            bv(out, a1, 0, v0); bv(out, a2, 1, v0); bv(out, b2, 1, v1); bv(out, b1, 0, v1);
            bv(out, b1, 0, v1); bv(out, b2, 1, v1); bv(out, a2, 1, v0); bv(out, a1, 0, v0);
        }
    }

    private static void bv(List<Float> out, Vector3 p, float u, float v) {
        out.add((float) p.x); out.add((float) p.y); out.add((float) p.z); out.add(u * 0.53F); out.add(v);
    }

    /** RenderTileFusionConductor.arcs' inner loop before #294 (one arc, both widths). */
    private static void oldArc(List<Float> out, Random r, float cx, float tipY, float cz, float[] c, float time) {
        Vector3 from = new Vector3(cx, tipY, cz), to = new Vector3(c[0], -0.06, c[1]);
        Vector3 prev = from;
        int segs = 8;
        for (int i = 1; i <= segs; i++) {
            double t = i / (double) segs;
            Vector3 p = from.copy().add(to.copy().subtract(from).multiply(t));
            if (i < segs) {
                double amp = Math.sin(Math.PI * t) * 0.18;
                p.add((r.nextDouble() - 0.5) * amp, (r.nextDouble() - 0.5) * amp * 0.5, (r.nextDouble() - 0.5) * amp);
            }
            oldBeam(out, prev, p, 0.035F, time);
            oldBeam(out, prev, p, 0.012F, time);
            prev = p;
        }
    }

    private static void newBeam(List<Float> out, double fx, double fy, double fz, double tx, double ty, double tz, float width, float time, float[] q) {
        if (!ConductorBeams.beam(fx, fy, fz, tx, ty, tz, width, time, q)) return;
        for (float f : q) out.add(f);
    }

    private static void newArc(List<Float> out, Random r, float cx, float tipY, float cz, float[] c, float time, double[] pts, float[] q) {
        ConductorBeams.arc(r, cx, tipY, cz, c[0], -0.06, c[1], pts);
        for (int i = 1; i <= ConductorBeams.ARC_SEGS; i++) {
            int a = (i - 1) * 3, e = i * 3;
            newBeam(out, pts[a], pts[a + 1], pts[a + 2], pts[e], pts[e + 1], pts[e + 2], 0.035F, time, q);
            newBeam(out, pts[a], pts[a + 1], pts[a + 2], pts[e], pts[e + 1], pts[e + 2], 0.012F, time, q);
        }
    }

    private static void same(GameTestHelper helper, List<Float> a, List<Float> b, String what) {
        if (a.size() != b.size()) helper.fail(what + ": old " + a.size() + " floats, new " + b.size());
        for (int i = 0; i < a.size(); i++)
            if (Float.floatToRawIntBits(a.get(i)) != Float.floatToRawIntBits(b.get(i)))
                helper.fail(what + ", float " + i + ": old " + a.get(i) + ", new " + b.get(i));
    }

    static void fusionBeams(GameTestHelper helper) {
        float cx = 0.5F, cz = 0.5F; // the Conductor's centre
        float[][] corners = {{0.06F, 0.06F}, {0.94F, 0.06F}, {0.06F, 0.94F}, {0.94F, 0.94F}};
        double[] pts = new double[ConductorBeams.ARC_DOUBLES];
        float[] q = new float[ConductorBeams.BEAM_FLOATS];
        Random rnd = new Random(294);
        int drawn = 0;
        for (int n = 0; n < 5_000; n++) {
            float time = rnd.nextFloat() * 24000, bob = (float) Math.sin(time / 20F) * 0.04F, cy = 0.5F + bob;
            // beams to injectors: whole-block offsets up to 16 away, also straight up / down / along an axis (z == 0 path)
            int dx = rnd.nextInt(33) - 16, dy = rnd.nextInt(33) - 16, dz = n % 4 == 0 ? 0 : rnd.nextInt(33) - 16;
            if (n % 7 == 0) { dx = 0; dz = 0; }
            List<Float> a = new ArrayList<>(), b = new ArrayList<>();
            oldBeam(a, new Vector3(cx, cy, cz), new Vector3(dx + 0.5, dy + 0.5, dz + 0.5), 0.035F, time);
            newBeam(b, cx, cy, cz, dx + 0.5, dy + 0.5, dz + 0.5, 0.035F, time, q);
            same(helper, a, b, "beam " + n);
            if (!a.isEmpty()) drawn++;
            // arcs: the same seed both ways, two arcs like a crafting slot
            long seed = rnd.nextLong();
            Random ro = new Random(seed), rn = new Random(seed);
            a.clear();
            b.clear();
            for (int k = 0; k < 2; k++) {
                oldArc(a, ro, cx, cy - 0.22F, cz, corners[ro.nextInt(4)], time);
                newArc(b, rn, cx, cy - 0.22F, cz, corners[rn.nextInt(4)], time, pts, q);
            }
            same(helper, a, b, "arc " + n);
        }
        // a beam too short to draw is skipped both ways
        List<Float> a = new ArrayList<>(), b = new ArrayList<>();
        oldBeam(a, new Vector3(0.5, 0.5, 0.5), new Vector3(0.5, 0.505, 0.5), 0.035F, 3);
        newBeam(b, 0.5, 0.5, 0.5, 0.5, 0.505, 0.5, 0.035F, 3, q);
        helper.assertTrue(a.isEmpty() && b.isEmpty(), "a beam under 0.01 long draws nothing");
        helper.assertTrue(drawn > 4_900, "most beams drew (" + drawn + ")");
        helper.succeed();
    }
}
