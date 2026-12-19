package dev.restjack.draconicascension.quarry;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** #523: the Crystal Quarry area preview's lines: the outer edge, and every chunk border inside the area. */
class PreviewLinesTest {
    record L(double x0, double y0, double z0, double x1, double y1, double z1, boolean inner) {}

    static List<L> lines(int[] b, double pad) {
        List<L> out = new ArrayList<>();
        PreviewLines.emit(b, pad, (x0, y0, z0, x1, y1, z1, in) -> out.add(new L(x0, y0, z0, x1, y1, z1, in)));
        return out;
    }

    @Test
    void lineCounts() {
        int[] three = {0, -60, 0, 47, 80, 47}, eight = {0, -60, 0, 127, 80, 127};
        assertEquals(24, PreviewLines.count(three), "3 x 3 chunks: 8 outer + 4 borders x 4");
        assertEquals(64, PreviewLines.count(eight), "8 x 8 chunks: 8 outer + 14 borders x 4");
        assertEquals(24, lines(three, 0).size());
        assertEquals(64, lines(eight, 0).size());
        assertEquals(8, PreviewLines.count(new int[]{0, 0, 0, 15, 10, 15}), "one chunk: the outer edge only");
    }

    @Test
    void outerEdgeIsSeparateAndOnTheBox() {
        int[] b = {0, 10, 0, 47, 20, 31};
        double pad = 0.004;
        List<L> all = lines(b, pad);
        List<L> outer = all.stream().filter(l -> !l.inner()).toList();
        assertEquals(PreviewLines.OUTER, outer.size());
        for (L l : outer) {
            assertTrue(l.y0() == l.y1() && (l.y0() == 10 - pad || l.y0() == 21 + pad), "level edges at the top or bottom: " + l);
            boolean alongX = l.z0() == l.z1() && (l.z0() == -pad || l.z0() == 32 + pad) && l.x0() == -pad && l.x1() == 48 + pad;
            boolean alongZ = l.x0() == l.x1() && (l.x0() == -pad || l.x0() == 48 + pad) && l.z0() == -pad && l.z1() == 32 + pad;
            assertTrue(alongX || alongZ, "on the box's edge: " + l);
        }
    }

    @Test
    void innerLinesPerChunkBorderAndNoneOutside() {
        int[] b = {5, 0, -20, 40, 30, 3}; // off the grid and below zero: x borders 16, 32; z borders -16, 0
        double pad = 0.004, x0 = 5 - pad, x1 = 41 + pad, y0 = -pad, y1 = 31 + pad, z0 = -20 - pad, z1 = 4 + pad;
        List<L> inner = lines(b, pad).stream().filter(L::inner).toList();
        assertEquals(PreviewLines.PER_BORDER * 4, inner.size());
        TreeSet<Double> xs = new TreeSet<>(), zs = new TreeSet<>();
        for (L l : inner) {
            for (double x : new double[]{l.x0(), l.x1()}) assertTrue(x >= x0 && x <= x1, "inside on x: " + l);
            for (double y : new double[]{l.y0(), l.y1()}) assertTrue(y >= y0 && y <= y1, "inside on y: " + l);
            for (double z : new double[]{l.z0(), l.z1()}) assertTrue(z >= z0 && z <= z1, "inside on z: " + l);
            if (l.x0() == l.x1() && l.x0() % 16 == 0) xs.add(l.x0());
            if (l.z0() == l.z1() && l.z0() % 16 == 0) zs.add(l.z0());
        }
        assertEquals(List.of(16.0, 32.0), List.copyOf(xs));
        assertEquals(List.of(-16.0, 0.0), List.copyOf(zs));
        // each border: one line across the top, one across the bottom, one up each of the two walls it meets
        long top16 = inner.stream().filter(l -> l.x0() == 16 && l.x1() == 16 && l.y0() == y1 && l.y1() == y1).count();
        long bottom16 = inner.stream().filter(l -> l.x0() == 16 && l.x1() == 16 && l.y0() == y0 && l.y1() == y0).count();
        long walls16 = inner.stream().filter(l -> l.x0() == 16 && l.x1() == 16 && l.y0() == y0 && l.y1() == y1).count();
        assertEquals(1, top16);
        assertEquals(1, bottom16);
        assertEquals(2, walls16);
        // matches the shared helper the chunk count is built on
        assertArrayEquals(QuarryMath.chunkBorders(b[0], b[3]), xs.stream().mapToInt(Double::intValue).toArray());
        assertArrayEquals(QuarryMath.chunkBorders(b[2], b[5]), zs.stream().mapToInt(Double::intValue).toArray());
    }

    @Test
    void borderOnTheAreaEdgeIsNotInner() {
        assertEquals(0, PreviewLines.borders(16, 31), "edges on chunk borders: none inside");
        assertEquals(1, PreviewLines.borders(15, 16), "two blocks across a border");
        assertTrue(lines(new int[]{16, 0, 16, 31, 5, 31}, 0).stream().noneMatch(L::inner));
    }
}
