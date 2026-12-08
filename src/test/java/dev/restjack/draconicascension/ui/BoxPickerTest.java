package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The shared box model (#109): limits, anchors, and that the old per-block rules still give the same boxes. */
class BoxPickerTest {
    @Test
    void sizeWidthVolume() {
        assertEquals(1, BoxPicker.width(0));
        assertEquals(17, BoxPicker.width(8));
        assertEquals("17x5x9", BoxPicker.size(new int[]{8, 2, 4}));
        assertEquals(17L * 5 * 9, BoxPicker.volume(new int[]{8, 2, 4}));
    }

    @Test
    void centredBoxMatchesTheFieldCrystalsOldBox() {
        int[] r = {2, 0, 3}, o = {1, -4, 0};
        assertArrayEquals(new int[]{-1, -4, -3, 3, -4, 3}, BoxPicker.box(r, o));
        assertArrayEquals(FieldLogic.box(r, o), BoxPicker.box(r, o));
    }

    @Test
    void perAxisLimitsAreSeparate() {
        var lim = BoxPicker.Limits.perAxis(4, 8);
        int[] r = {9, -1, 4}, o = {20, -20, 3};
        BoxPicker.clamp(r, o, lim);
        assertArrayEquals(new int[]{4, 0, 4}, r);
        assertArrayEquals(new int[]{8, -8, 3}, o, "a big radius does not pull the offset in");
        assertEquals(0, lim.spec(true).min());
        assertEquals(4, lim.spec(true).max());
        assertEquals(-8, lim.spec(false).min());
        assertEquals(8, lim.spec(false).max());
    }

    @Test
    void reachKeepsEveryEdgeInReach() {
        var lim = BoxPicker.Limits.reach(8);
        int[] r = {6, 8, 0}, o = {8, 3, -8};
        BoxPicker.clamp(r, o, lim);
        assertArrayEquals(new int[]{6, 8, 0}, r);
        assertArrayEquals(new int[]{2, 0, -8}, o);
        int[] b = BoxPicker.box(r, o);
        for (int v : b) assertTrue(Math.abs(v) <= 8, "edge " + v);
    }

    @Test
    void reachMatchesTheMagnetsOldClampForEveryBox() {
        Random rnd = new Random(109);
        for (int n = 0; n < 2000; n++) {
            int reach = rnd.nextInt(33);
            int[] r = new int[3], o = new int[3];
            for (int a = 0; a < 3; a++) {
                r[a] = rnd.nextInt(80) - 20;
                o[a] = rnd.nextInt(80) - 40;
            }
            int[] r1 = r.clone(), o1 = o.clone(), r2 = r.clone(), o2 = o.clone();
            BoxPicker.clamp(r1, o1, BoxPicker.Limits.reach(reach));
            // the rule MagnetLogic.clampBox had before #109, written out here so a change to either shows
            for (int a = 0; a < 3; a++) {
                r2[a] = Math.max(0, Math.min(reach, r2[a]));
                o2[a] = Math.max(r2[a] - reach, Math.min(reach - r2[a], o2[a]));
            }
            assertArrayEquals(r2, r1);
            assertArrayEquals(o2, o1);
            int[] r3 = r.clone(), o3 = o.clone();
            MagnetLogic.clampBox(r3, o3, reach);
            assertArrayEquals(r2, r3);
            assertArrayEquals(o2, o3);
        }
    }

    @Test
    void growingTheRadiusPushesTheBoxBack() {
        var lim = BoxPicker.Limits.reach(8);
        int[] r = {2, 2, 2}, o = {6, 0, 0};
        var c = BoxPicker.set(r, o, lim, true, 0, 4);
        assertTrue(c.changed());
        assertTrue(c.shifted());
        assertEquals(4, c.after());
        assertEquals(4, c.offsetAfter());
        assertArrayEquals(new int[]{4, 0, 0}, o);
    }

    @Test
    void atTheLimitNothingChanges() {
        var lim = BoxPicker.Limits.perAxis(4, 8);
        int[] r = {4, 0, 0}, o = {0, 0, 0};
        var c = BoxPicker.set(r, o, lim, true, 0, 5);
        assertFalse(c.changed());
        assertEquals(4, c.after());
        var d = BoxPicker.set(r, o, lim, false, 1, -9);
        assertTrue(d.changed());
        assertEquals(-8, d.after());
        assertFalse(d.shifted());
    }

    @Test
    void faceFromDirectionSteps() {
        assertEquals(new BoxPicker.Face(2, -1), BoxPicker.Face.of(0, 0, -1)); // north
        assertEquals(new BoxPicker.Face(0, 1), BoxPicker.Face.of(1, 0, 0)); // east
        assertEquals(new BoxPicker.Face(1, 1), BoxPicker.Face.of(0, 1, 0)); // up
        assertEquals(new BoxPicker.Face(0, -1), new BoxPicker.Face(0, -5));
        assertThrows(IllegalArgumentException.class, () -> new BoxPicker.Face(3, 1));
    }

    @Test
    void frontOfFaceBoxTouchesTheFace() {
        var north = BoxPicker.Face.of(0, 0, -1);
        int[] r = {2, 1, 3}, o = {0, 0, 0};
        int[] b = BoxPicker.box(r, o, BoxPicker.Anchor.FRONT, north);
        // X and Y centred on the block; Z from -1 (touching the north face) to -7 (2*3+1 deep)
        assertArrayEquals(new int[]{-2, -1, -7, 2, 1, -1}, b);
        var east = BoxPicker.Face.of(1, 0, 0);
        assertArrayEquals(new int[]{1, -1, -3, 5, 1, 3}, BoxPicker.box(r, o, BoxPicker.Anchor.FRONT, east));
        // the face is ignored for a centred box
        assertArrayEquals(BoxPicker.box(r, o), BoxPicker.box(r, o, BoxPicker.Anchor.CENTRE, north));
    }

    @Test
    void frontOfFaceStaysInReach() {
        var lim = BoxPicker.Limits.reach(8);
        var south = BoxPicker.Face.of(0, 0, 1);
        Random rnd = new Random(126);
        for (int n = 0; n < 500; n++) {
            int[] r = {rnd.nextInt(12), rnd.nextInt(12), rnd.nextInt(12)}, o = {rnd.nextInt(30) - 15, rnd.nextInt(30) - 15, rnd.nextInt(30) - 15};
            BoxPicker.clamp(r, o, lim, BoxPicker.Anchor.FRONT, south);
            for (int v : BoxPicker.box(r, o, BoxPicker.Anchor.FRONT, south)) assertTrue(Math.abs(v) <= 8, "edge " + v);
        }
        // the biggest radius still fits, pulled back to centre on the block
        int[] r = {8, 8, 8}, o = {0, 0, 0};
        BoxPicker.clamp(r, o, lim, BoxPicker.Anchor.FRONT, south);
        assertArrayEquals(new int[]{8, 8, 8}, r);
        assertArrayEquals(new int[]{0, 0, -9}, o);
        assertArrayEquals(new int[]{-8, -8, -8, 8, 8, 8}, BoxPicker.box(r, o, BoxPicker.Anchor.FRONT, south));
        // a small front box at offset 0 is left alone
        int[] r2 = {1, 1, 2}, o2 = {0, 0, 0};
        BoxPicker.clamp(r2, o2, lim, BoxPicker.Anchor.FRONT, south);
        assertArrayEquals(new int[]{0, 0, 0}, o2);
    }
}
