package dev.restjack.draconicascension.grinder.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #261: the Mob Grinder's sword is built once in {@link SwordMesh}. {@link #old} is a copy of GrinderRenderer.box's
 * per-frame loop (main before #261), with the sword's placement left out: both builds move every corner and normal with
 * the same placement, unchanged, so the sword frame lists must match. Same corners, UVs, normals and windings, in the
 * same order, bit for bit.
 */
class SwordMeshTest {
    private static final double[][] PARTS = {
            {-0.02, -0.51, -0.03, 0.02, -0.46, 0.03, 8, 0, 12, 4},
            {-0.015, -0.46, -0.02, 0.015, -0.30, 0.02, 4, 4, 8, 10},
            {-0.025, -0.30, -0.13, 0.025, -0.24, 0.13, 4, 0, 8, 4},
            {-0.012, -0.24, -0.045, 0.012, 0.28, 0.045, 0, 2, 4, 12},
            {-0.008, 0.28, -0.022, 0.008, 0.33, 0.022, 0, 0, 4, 2},
    };

    /** x, y, z, u, v, nx, ny, nz (the normal with the winding's sign) per corner, as doubles. */
    private static List<double[]> old() {
        List<double[]> out = new ArrayList<>();
        for (double[] p : PARTS) {
            double x0 = p[0], y0 = p[1], z0 = p[2], x1 = p[3], y1 = p[4], z1 = p[5];
            float u0 = (float) p[6] / 16F, v0 = (float) p[7] / 16F, u1 = (float) p[8] / 16F, v1 = (float) p[9] / 16F;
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
                double[] n = f[4];
                for (int side = 0; side < 2; side++) {
                    float s = side == 0 ? 1F : -1F;
                    for (int k = 0; k < 4; k++) {
                        int c = side == 0 ? k : 3 - k;
                        out.add(new double[]{f[c][0], f[c][1], f[c][2], uv[c][0], uv[c][1], s * (float) n[0], s * (float) n[1], s * (float) n[2]});
                    }
                }
            }
        }
        return out;
    }

    private static List<double[]> mesh() {
        List<double[]> out = new ArrayList<>();
        for (int f = 0; f < SwordMesh.FACES; f++)
            for (int j = 0; j < 8; j++) {
                int c = f * 8 + j;
                float s = j < 4 ? 1F : -1F;
                double[] n = {SwordMesh.NORMAL[f * 3], SwordMesh.NORMAL[f * 3 + 1], SwordMesh.NORMAL[f * 3 + 2]};
                out.add(new double[]{SwordMesh.POS[c * 3], SwordMesh.POS[c * 3 + 1], SwordMesh.POS[c * 3 + 2], SwordMesh.UV[c * 2], SwordMesh.UV[c * 2 + 1],
                        s * (float) n[0], s * (float) n[1], s * (float) n[2]});
            }
        return out;
    }

    @Test
    void swordIsTheSame() {
        List<double[]> a = old(), b = mesh();
        assertEquals(PARTS.length * 6 * 8, a.size());
        assertEquals(a.size(), b.size());
        assertEquals(SwordMesh.CORNERS, b.size());
        for (int i = 0; i < a.size(); i++)
            for (int k = 0; k < 8; k++)
                assertEquals(Double.doubleToLongBits(a.get(i)[k]), Double.doubleToLongBits(b.get(i)[k]), "corner " + i + " value " + k);
    }

    @Test
    void partsAreTheArtsRegions() {
        assertArrayEquals(PARTS, SwordMesh.PARTS);
    }
}
