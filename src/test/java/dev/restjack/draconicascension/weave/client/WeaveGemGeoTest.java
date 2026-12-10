package dev.restjack.draconicascension.weave.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #261: the Weave gem (diamond and edge lines) is built once in {@link WeaveGemGeo}. {@link #oldDiamond} and
 * {@link #oldEdges} are copies of WeaveRenderer's per-frame build (main before #261) on plain lists; the new build reads
 * the tables the way WeaveRenderer now does. Same vertices, normals and colours, bit for bit, in every gem state.
 */
class WeaveGemGeoTest {
    private static final int SEG = 8, RUBY = 0xFF2030;
    private static final float R = 4F / 16F, CROWN = 2F / 16F, PAVILION = 4F / 16F;

    // LookGeo.mix / argb (plain integer maths), as the renderer uses them
    private static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    private static int argb(int rgb, float alpha) {
        return Math.clamp((int) (alpha * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private static int shade(int rgb, float alpha, float f) {
        int c = f >= 1 ? mix(rgb, 0xFFFFFF, Math.min(1F, f - 1)) : mix(rgb, 0x000000, 1 - Math.max(0F, f));
        return argb(c, alpha);
    }

    /** x, y, z, nx, ny, nz, colour per vertex (floats widened to doubles exactly). */
    private static void quad(List<double[]> out, int argb, float nx, float ny, float nz, float... q) {
        for (int i = 0; i < 4; i++) out.add(new double[]{q[i * 3], q[i * 3 + 1], q[i * 3 + 2], nx, ny, nz, argb});
    }

    private static List<double[]> oldDiamond(int rgb, float alpha) {
        List<double[]> out = new ArrayList<>();
        float table = R * 0.55F;
        int top = argb(mix(rgb, 0xFFFFFF, 0.2F), alpha);
        for (int i = 0; i < SEG; i++) {
            double a0 = Math.PI * 2 * i / SEG, a1 = Math.PI * 2 * (i + 1) / SEG;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            float facing = 0.5F + 0.5F * (float) Math.cos((a0 + a1) / 2 - 0.8), alt = (i & 1) == 0 ? 0.08F : -0.08F;
            int crown = shade(rgb, alpha, 0.55F + 0.45F * facing + alt);
            int pav = shade(rgb, alpha, 0.3F + 0.4F * facing - alt);
            quad(out, top, 0, 1, 0, 0, CROWN, 0, 0, CROWN, 0, c1 * table, CROWN, s1 * table, c0 * table, CROWN, s0 * table);
            quad(out, crown, cm * 0.7F, 0.7F, sm * 0.7F, c0 * table, CROWN, s0 * table, c1 * table, CROWN, s1 * table, c1 * R, 0, s1 * R, c0 * R, 0, s0 * R);
            quad(out, pav, cm * 0.6F, -0.8F, sm * 0.6F, c0 * R, 0, s0 * R, c1 * R, 0, s1 * R, 0, -PAVILION, 0, 0, -PAVILION, 0);
        }
        return out;
    }

    private static void quadAt(List<double[]> out, int argb, float[] n, int no, float[] q, int qo) {
        for (int i = 0; i < 4; i++)
            out.add(new double[]{q[qo + i * 3], q[qo + i * 3 + 1], q[qo + i * 3 + 2], n[no], n[no + 1], n[no + 2], argb});
    }

    private static List<double[]> newDiamond(int rgb, float alpha) {
        List<double[]> out = new ArrayList<>();
        int top = argb(mix(rgb, 0xFFFFFF, 0.2F), alpha);
        float[] q = WeaveGemGeo.QUADS, n = WeaveGemGeo.NORMALS;
        for (int i = 0; i < WeaveGemGeo.SEG; i++) {
            int crown = shade(rgb, alpha, WeaveGemGeo.CROWN_SHADE[i]);
            int pav = shade(rgb, alpha, WeaveGemGeo.PAVILION_SHADE[i]);
            quadAt(out, top, n, i * 9, q, i * 36);
            quadAt(out, crown, n, i * 9 + 3, q, i * 36 + 12);
            quadAt(out, pav, n, i * 9 + 6, q, i * 36 + 24);
        }
        return out;
    }

    private static List<double[]> oldEdges() {
        List<double[]> out = new ArrayList<>();
        float table = R * 0.55F;
        for (int i = 0; i < SEG; i++) {
            double a0 = Math.PI * 2 * i / SEG, a1 = Math.PI * 2 * (i + 1) / SEG;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            out.add(new double[]{c0 * R, 0, s0 * R, c1 * R, 0, s1 * R});
            out.add(new double[]{c0 * table, CROWN, s0 * table, c1 * table, CROWN, s1 * table});
            out.add(new double[]{c0 * table, CROWN, s0 * table, c0 * R, 0, s0 * R});
            out.add(new double[]{c0 * R, 0, s0 * R, 0, -PAVILION, 0});
        }
        return out;
    }

    private static List<double[]> newEdges() {
        List<double[]> out = new ArrayList<>();
        float[] e = WeaveGemGeo.EDGES;
        for (int k = 0; k < e.length; k += 6) out.add(new double[]{e[k], e[k + 1], e[k + 2], e[k + 3], e[k + 4], e[k + 5]});
        return out;
    }

    private static void same(List<double[]> a, List<double[]> b) {
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++)
            for (int k = 0; k < a.get(i).length; k++)
                assertEquals(Double.doubleToLongBits(a.get(i)[k]), Double.doubleToLongBits(b.get(i)[k]), "vertex " + i + " value " + k);
    }

    @Test
    void diamondIsTheSameInEveryState() {
        // idle (alpha 1) and glowing at several points of its pulse (0.85 + 0.15 sin(t * 0.2)), and another colour
        for (float t : new float[]{0, 3.7F, 12.5F, 100.25F, 7777.1F}) {
            float glow = 0.85F + 0.15F * (float) Math.sin(t * 0.2);
            same(oldDiamond(RUBY, glow), newDiamond(RUBY, glow));
        }
        same(oldDiamond(RUBY, 1F), newDiamond(RUBY, 1F));
        same(oldDiamond(0x3060FF, 0.5F), newDiamond(0x3060FF, 0.5F));
        assertEquals(SEG * 12, newDiamond(RUBY, 1F).size());
    }

    @Test
    void edgesAreTheSame() {
        same(oldEdges(), newEdges());
        assertEquals(SEG * 4, newEdges().size());
    }

    @Test
    void sizesMatchTheRenderer() {
        assertEquals(R, WeaveGemGeo.R);
        assertEquals(CROWN, WeaveGemGeo.CROWN);
        assertEquals(PAVILION, WeaveGemGeo.PAVILION);
    }
}
