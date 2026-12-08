package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * No block model has two faces that z-fight: in the same plane, facing the same way, overlapping, but not the very same
 * quad (the very same quad twice is an overlay, drawn in order, and doesn't flicker). The owner saw flicker on the crystal
 * lights (a box and its 45-degree twin share a top face) and the crystal fence gate. Same check as
 * tools/model_faces.py, which nudges such faces apart when it writes the decorative models.
 */
class ModelOverlapTest {
    private static final Path MODELS = Path.of("src/main/resources/assets/draconicascension/models/block");
    private static final Map<String, double[]> NORMAL = Map.of("up", new double[]{0, 1, 0}, "down", new double[]{0, -1, 0},
            "north", new double[]{0, 0, -1}, "south", new double[]{0, 0, 1}, "west", new double[]{-1, 0, 0}, "east", new double[]{1, 0, 0});

    record Face(int element, String name, double[] n, double d, double[][] poly) {}

    @Test
    void noCoplanarFacesOverlap() throws IOException {
        List<String> bad = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.walk(MODELS)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject m = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                if (!m.has("elements")) continue;
                checked++;
                List<Face> faces = faces(m.getAsJsonArray("elements"));
                for (int a = 0; a < faces.size(); a++)
                    for (int b = a + 1; b < faces.size(); b++) {
                        double area = overlap(faces.get(a), faces.get(b));
                        if (area > 1e-3) bad.add(MODELS.relativize(p) + ": element " + faces.get(a).element + " " + faces.get(a).name
                                + " and element " + faces.get(b).element + " " + faces.get(b).name + " (" + Math.round(area * 100) / 100.0 + " px²)");
                    }
            }
        }
        assertTrue(checked > 100, "found the models");
        assertTrue(bad.isEmpty(), bad.size() + " z-fighting face pairs:\n" + String.join("\n", bad.subList(0, Math.min(40, bad.size()))));
    }

    @Test
    void theCheckSeesATwinBox() {
        JsonArray els = JsonParser.parseString("""
                [{"from":[4,0,4],"to":[12,2,12],"faces":{"up":{},"down":{}}},
                 {"from":[4,0,4],"to":[12,2,12],"faces":{"up":{},"down":{}},"rotation":{"axis":"y","angle":45,"origin":[8,8,8]}},
                 {"from":[4,0,4],"to":[12,2,12],"faces":{"up":{}}}]""").getAsJsonArray();
        List<Face> f = faces(els);
        assertTrue(overlap(f.get(0), f.get(2)) > 1, "a box and its 45-degree twin share their top face");
        assertEquals(0, overlap(f.get(0), f.get(4)), 1e-9, "the very same quad twice is an overlay");
        assertEquals(0, overlap(f.get(0), f.get(1)), 1e-9, "up and down never fight");
    }

    static List<Face> faces(JsonArray elements) {
        List<Face> out = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            JsonObject e = elements.get(i).getAsJsonObject();
            double[] a = vec(e.getAsJsonArray("from")), b = vec(e.getAsJsonArray("to"));
            JsonObject rot = e.has("rotation") ? e.getAsJsonObject("rotation") : null;
            for (String f : e.getAsJsonObject("faces").keySet()) {
                double[][] poly = corners(f, a, b);
                for (int k = 0; k < 4; k++) poly[k] = rotate(poly[k], rot);
                double[] o = rotate(new double[]{0, 0, 0}, rot), tip = rotate(NORMAL.get(f).clone(), rot);
                double[] n = {tip[0] - o[0], tip[1] - o[1], tip[2] - o[2]};
                out.add(new Face(i, f, n, dot(n, poly[0]), poly));
            }
        }
        return out;
    }

    static double overlap(Face a, Face b) {
        if (a.element == b.element || dot(a.n, b.n) < 1 - 1e-6 || Math.abs(a.d - b.d) > 1e-3 || same(a.poly, b.poly)) return 0;
        double[][] uv = basis(a.n);
        double[][] p = ccw(flat(a.poly, uv)), q = ccw(flat(b.poly, uv));
        double[][] inter = clip(p, q);
        return inter.length < 3 ? 0 : area(inter);
    }

    private static double[] vec(JsonArray a) {
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static double[][] corners(String f, double[] a, double[] b) {
        double x1 = a[0], y1 = a[1], z1 = a[2], x2 = b[0], y2 = b[1], z2 = b[2];
        return switch (f) {
            case "up" -> new double[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}};
            case "down" -> new double[][]{{x1, y1, z1}, {x2, y1, z1}, {x2, y1, z2}, {x1, y1, z2}};
            case "north" -> new double[][]{{x1, y1, z1}, {x2, y1, z1}, {x2, y2, z1}, {x1, y2, z1}};
            case "south" -> new double[][]{{x1, y1, z2}, {x2, y1, z2}, {x2, y2, z2}, {x1, y2, z2}};
            case "west" -> new double[][]{{x1, y1, z1}, {x1, y1, z2}, {x1, y2, z2}, {x1, y2, z1}};
            default -> new double[][]{{x2, y1, z1}, {x2, y1, z2}, {x2, y2, z2}, {x2, y2, z1}};
        };
    }

    private static double[] rotate(double[] p, JsonObject r) {
        if (r == null) return p;
        double ang = Math.toRadians(r.get("angle").getAsDouble()), c = Math.cos(ang), s = Math.sin(ang);
        double[] o = vec(r.getAsJsonArray("origin"));
        double x = p[0] - o[0], y = p[1] - o[1], z = p[2] - o[2];
        switch (r.get("axis").getAsString()) {
            case "x" -> { double ny = y * c - z * s, nz = y * s + z * c; y = ny; z = nz; }
            case "y" -> { double nx = x * c + z * s, nz = -x * s + z * c; x = nx; z = nz; }
            default -> { double nx = x * c - y * s, ny = x * s + y * c; x = nx; y = ny; }
        }
        return new double[]{x + o[0], y + o[1], z + o[2]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static boolean same(double[][] a, double[][] b) {
        return Arrays.equals(key(a), key(b));
    }

    private static String[] key(double[][] poly) {
        return Arrays.stream(poly).map(p -> Math.round(p[0] * 1000) + "," + Math.round(p[1] * 1000) + "," + Math.round(p[2] * 1000)).sorted().toArray(String[]::new);
    }

    private static double[][] basis(double[] n) {
        double[] a = Math.abs(n[0]) < 0.9 ? new double[]{1, 0, 0} : new double[]{0, 1, 0};
        double[] u = cross(n, a);
        double l = Math.sqrt(dot(u, u));
        u = new double[]{u[0] / l, u[1] / l, u[2] / l};
        return new double[][]{u, cross(n, u)};
    }

    private static double[][] flat(double[][] poly, double[][] uv) {
        double[][] out = new double[poly.length][];
        for (int i = 0; i < poly.length; i++) out[i] = new double[]{dot(poly[i], uv[0]), dot(poly[i], uv[1])};
        return out;
    }

    private static double signed(double[][] p) {
        double s = 0;
        for (int i = 0; i < p.length; i++) {
            double[] a = p[(i + p.length - 1) % p.length], b = p[i];
            s += a[0] * b[1] - b[0] * a[1];
        }
        return s / 2;
    }

    private static double area(double[][] p) {
        return Math.abs(signed(p));
    }

    private static double[][] ccw(double[][] p) {
        if (signed(p) >= 0) return p;
        double[][] r = new double[p.length][];
        for (int i = 0; i < p.length; i++) r[i] = p[p.length - 1 - i];
        return r;
    }

    /** Sutherland-Hodgman: subject clipped by a convex counter-clockwise polygon. */
    private static double[][] clip(double[][] subject, double[][] clip) {
        List<double[]> out = new ArrayList<>(Arrays.asList(subject));
        for (int i = 0; i < clip.length && !out.isEmpty(); i++) {
            double[] a = clip[(i + clip.length - 1) % clip.length], b = clip[i];
            List<double[]> in = out;
            out = new ArrayList<>();
            for (int j = 0; j < in.size(); j++) {
                double[] p = in.get((j + in.size() - 1) % in.size()), q = in.get(j);
                boolean qi = inside(q, a, b), pi = inside(p, a, b);
                if (qi) {
                    if (!pi) out.add(meet(p, q, a, b));
                    out.add(q);
                } else if (pi) out.add(meet(p, q, a, b));
            }
        }
        return out.toArray(new double[0][]);
    }

    private static boolean inside(double[] p, double[] a, double[] b) {
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) >= -1e-9;
    }

    private static double[] meet(double[] p, double[] q, double[] a, double[] b) {
        double den = (p[0] - q[0]) * (a[1] - b[1]) - (p[1] - q[1]) * (a[0] - b[0]);
        if (Math.abs(den) < 1e-12) return q;
        double t = ((p[0] - a[0]) * (a[1] - b[1]) - (p[1] - a[1]) * (a[0] - b[0])) / den;
        return new double[]{p[0] + t * (q[0] - p[0]), p[1] + t * (q[1] - p[1])};
    }
}
