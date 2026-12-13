package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #468: the Compact Core sphere's winding and face normals, and what the renderer's pose does to them. */
class MeshWindingTest {
    private static final Path SPHERE = Path.of("src/main/resources/assets/draconicascension/models/block/compact_core_sphere.obj");

    /** The sphere's faces as corner positions, in the OBJ's own order. */
    private static List<double[][]> sphereFaces() throws IOException {
        List<double[]> v = new ArrayList<>();
        List<double[][]> faces = new ArrayList<>();
        for (String line : Files.readAllLines(SPHERE)) {
            String[] s = line.trim().split("\\s+");
            if (s[0].equals("v")) v.add(new double[]{Double.parseDouble(s[1]), Double.parseDouble(s[2]), Double.parseDouble(s[3])});
            else if (s[0].equals("f")) {
                double[][] f = new double[s.length - 1][];
                for (int i = 1; i < s.length; i++) f[i - 1] = v.get(Integer.parseInt(s[i].split("/")[0]) - 1);
                faces.add(f);
            }
        }
        return faces;
    }

    private static double[] centroid(double[][] f) {
        double[] c = new double[3];
        for (double[] p : f) for (int i = 0; i < 3; i++) c[i] += p[i] / f.length;
        return c;
    }

    private static double length(double[] a) {
        return Math.sqrt(MeshWinding.dot(a, a));
    }

    /** Rotation about a unit axis (Rodrigues), row major. */
    private static double[] rotation(double[] axis, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle), t = 1 - c, x = axis[0], y = axis[1], z = axis[2];
        return new double[]{t * x * x + c, t * x * y - s * z, t * x * z + s * y,
                t * x * y + s * z, t * y * y + c, t * y * z - s * x,
                t * x * z - s * y, t * y * z + s * x, t * z * z + c};
    }

    private static double[] apply(double[] m, double scale, double[] p) {
        return new double[]{scale * (m[0] * p[0] + m[1] * p[1] + m[2] * p[2]),
                scale * (m[3] * p[0] + m[4] * p[1] + m[5] * p[2]),
                scale * (m[6] * p[0] + m[7] * p[1] + m[8] * p[2])};
    }

    private static double[][] apply(double[] m, double scale, double[][] f) {
        double[][] out = new double[f.length][];
        for (int i = 0; i < f.length; i++) out[i] = apply(m, scale, f[i]);
        return out;
    }

    @Test
    void newellNormalOfAPlainQuad() {
        double[][] square = {{0, 0, 0}, {1, 0, 0}, {1, 1, 0}, {0, 1, 0}}; // counter-clockwise from +z
        assertArrayEquals(new double[]{0, 0, 1}, MeshWinding.faceNormal(square), 1e-12);
        assertArrayEquals(new double[]{0, 0, 0}, MeshWinding.faceNormal(new double[][]{{1, 1, 1}, {1, 1, 1}, {1, 1, 1}}), 0);
    }

    /** A pole quad (first two corners the same point): CCL's first-edge normal is zero, Newell's points outward. */
    @Test
    void repeatedFirstCornerStillGetsAnOutwardNormal() {
        double[][] pole = {{0, 1, 0}, {0, 1, 0}, {0.5, 0.866, 0.1}, {0.5, 0.866, -0.1}};
        double[] n = MeshWinding.faceNormal(pole);
        assertEquals(1, length(n), 1e-9);
        assertTrue(MeshWinding.dot(n, centroid(pole)) > 0, "points away from the centre");
        assertEquals(0, length(MeshWinding.firstEdgeNormal(pole)), 1e-12, "the old normal had no length");
    }

    @Test
    void reversedKeepsTheFirstCorner() {
        assertArrayEquals(new int[]{0, 3, 2, 1}, MeshWinding.reversed(4));
        assertArrayEquals(new int[]{0, 2, 1}, MeshWinding.reversed(3));
    }

    /** The OBJ is wound counter-clockwise from outside; the top pole row is the one CCL gave no normal. */
    @Test
    void sphereObjNormalsPointOutward() throws IOException {
        List<double[][]> faces = sphereFaces();
        assertEquals(288, faces.size());
        int zeroFirstEdge = 0;
        for (double[][] f : faces) {
            double[] n = MeshWinding.faceNormal(f);
            assertEquals(1, length(n), 1e-9);
            assertTrue(MeshWinding.dot(n, centroid(f)) > 0, "outward");
            if (length(MeshWinding.firstEdgeNormal(f)) < 1e-9) {
                zeroFirstEdge++;
                assertTrue(centroid(f)[1] > 0.9, "only the top pole row");
            }
        }
        assertEquals(24, zeroFirstEdge, "one per top pole quad");
    }

    /** Placed through the centre: the same corners as the -1 pose would give, still outward, every normal set. */
    @Test
    void throughCentreIsTheMirroredSphereWoundOutward() throws IOException {
        for (double[][] f : sphereFaces()) {
            double[][] g = MeshWinding.throughCentre(f);
            int[] order = MeshWinding.reversed(f.length);
            for (int i = 0; i < f.length; i++)
                assertArrayEquals(new double[]{-f[order[i]][0], -f[order[i]][1], -f[order[i]][2]}, g[i], 0);
            double[] n = MeshWinding.faceNormal(g);
            assertEquals(1, length(n), 1e-9);
            assertTrue(MeshWinding.dot(n, centroid(g)) > 0, "outward");
        }
    }

    /**
     * The renderer's pose (scale, then the inner spin about (0, 1, 0.5)) seen from a camera in front: with the old -radius
     * pose every near face was wound clockwise (culled by entitySolid); with the mesh through the centre and +radius every
     * near face is counter-clockwise (drawn), and each corner lands in the same place as before.
     */
    @Test
    void nearHalfFacesTheCameraAfterThePose() throws IOException {
        double r = 0.24;
        double[] axis = {0, 1 / Math.sqrt(1.25), 0.5 / Math.sqrt(1.25)};
        double[] camera = {0.3, 0.4, 3};
        for (double angle : new double[]{0, 0.7, 2.5, 4.1}) {
            double[] rot = rotation(axis, angle);
            double[] oldLinear = new double[9], newLinear = new double[9];
            for (int i = 0; i < 9; i++) {
                oldLinear[i] = -r * rot[i];
                newLinear[i] = r * rot[i];
            }
            assertTrue(MeshWinding.flipsWinding(oldLinear), "-radius mirrors");
            assertFalse(MeshWinding.flipsWinding(newLinear), "+radius does not");
            int near = 0;
            for (double[][] f : sphereFaces()) {
                double[][] before = apply(rot, -r, f), after = apply(rot, r, MeshWinding.throughCentre(f));
                int[] order = MeshWinding.reversed(f.length);
                for (int i = 0; i < f.length; i++) assertArrayEquals(before[order[i]], after[i], 1e-12, "same place");
                double[] c = centroid(after), toCamera = MeshWinding.sub(camera, c);
                if (MeshWinding.dot(c, toCamera) <= 0.01) continue; // not on the near side
                near++;
                assertTrue(MeshWinding.dot(MeshWinding.faceNormal(after), toCamera) > 0, "near face drawn now");
                assertTrue(MeshWinding.dot(MeshWinding.faceNormal(before), toCamera) < 0, "near face was culled");
            }
            assertTrue(near > 100, "about half the sphere is near");
        }
    }
}
