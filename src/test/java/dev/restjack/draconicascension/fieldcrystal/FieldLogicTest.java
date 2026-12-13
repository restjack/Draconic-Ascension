package dev.restjack.draconicascension.fieldcrystal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FieldLogicTest {
    @Test
    void boxFromRadiusAndOffset() {
        int[] b = FieldLogic.box(new int[]{2, 1, 2}, new int[]{0, 0, 0});
        assertArrayEquals(new int[]{-2, -1, -2, 2, 1, 2}, b);
        b = FieldLogic.box(new int[]{3, 0, 1}, new int[]{4, -2, 0});
        assertArrayEquals(new int[]{1, -2, -1, 7, -2, 1}, b);
        assertTrue(FieldLogic.inBox(b, 7, -2, 1));
        assertFalse(FieldLogic.inBox(b, 0, -2, 0)); // the crystal itself is outside this box
        assertEquals(7, b[3] - b[0] + 1); // radius 3 -> 7 blocks wide
    }

    @Test
    void listModes() {
        assertTrue(FieldLogic.allowed(FieldLogic.MODE_ALL, false));
        assertTrue(FieldLogic.allowed(FieldLogic.MODE_ALL, true));
        assertTrue(FieldLogic.allowed(FieldLogic.MODE_ALLOW, true));
        assertFalse(FieldLogic.allowed(FieldLogic.MODE_ALLOW, false));
        assertFalse(FieldLogic.allowed(FieldLogic.MODE_DENY, true));
        assertTrue(FieldLogic.allowed(FieldLogic.MODE_DENY, false));
    }

    @Test
    void capResolution() {
        assertEquals(8_000, FieldLogic.cap(-1, 8_000, 0));
        assertEquals(500, FieldLogic.cap(500, 8_000, 0));
        assertEquals(8_000, FieldLogic.cap(99_999, 8_000, 0)); // override clamped to tier max
        assertEquals(8_000, FieldLogic.cap(-1, 1_000_000, 0)); // default clamped too
        assertEquals(0, FieldLogic.cap(0, 8_000, 0));
        assertEquals(512_000, FieldLogic.perMachineMax(3));
        assertEquals(128, FieldLogic.machineMax(3));
        assertEquals(256_000_000L, FieldLogic.capacity(3));
    }

    @Test
    void redstoneAndNumbers() {
        assertTrue(FieldLogic.redstoneAllows(FieldLogic.RS_IGNORE, false));
        assertFalse(FieldLogic.redstoneAllows(FieldLogic.RS_NEED_SIGNAL, false));
        assertFalse(FieldLogic.redstoneAllows(FieldLogic.RS_NEED_NO_SIGNAL, true));
    }

    @Test
    void machineStorage() {
        assertEquals("12.4M/16M", FieldLogic.storage(12_400_000, 16_000_000));
        assertEquals("0/500", FieldLogic.storage(-5, 500));
        assertEquals("-", FieldLogic.storage(10, 0));
        assertTrue(FieldLogic.full(16_000_000, 16_000_000));
        assertFalse(FieldLogic.full(15_999_999, 16_000_000));
        assertFalse(FieldLogic.full(0, 0)); // no capacity is not "full"
        // emptiest first: by fill, stable for equal fills, no-capacity machines last
        long[][] m = {{900, 1000}, {5, 0}, {100, 1000}, {0, 50}, {50, 500}};
        java.util.List<Integer> order = new java.util.ArrayList<>(java.util.List.of(0, 1, 2, 3, 4));
        order.sort(java.util.Comparator.comparingDouble(i -> FieldLogic.fill(m[i][0], m[i][1])));
        assertEquals(java.util.List.of(3, 2, 4, 0, 1), order);
    }

    /** #138: the status line the screen and Jade share. */
    @Test
    void statusLine() {
        var stopped = dev.restjack.draconicascension.ui.StatusState.STOPPED;
        var waiting = dev.restjack.draconicascension.ui.StatusState.WAITING;
        var working = dev.restjack.draconicascension.ui.StatusState.WORKING;
        // #487: a redstone stop says what the Control panel says
        var l = FieldLogic.status(3, false, 100, 1, 3, 3, 8);
        assertEquals(stopped, l.state());
        assertEquals("ui.draconicascension.control.idle.off", l.key());
        l = FieldLogic.status(1, false, 100, 1, 3, 3, 8);
        assertEquals(waiting, l.state());
        assertEquals("ui.draconicascension.control.idle.needs_signal", l.key());
        assertEquals(FieldLogic.SUM + "no_link", FieldLogic.status(0, false, 0, 0, 3, 0, 8).key());
        assertEquals(stopped, FieldLogic.status(0, false, 0, 0, 3, 0, 8).state());
        assertEquals(FieldLogic.SUM + "empty", FieldLogic.status(0, false, 0, 2, 3, 0, 8).key());
        assertEquals(waiting, FieldLogic.status(0, false, 0, 2, 3, 0, 8).state());
        assertEquals(FieldLogic.SUM + "none", FieldLogic.status(0, false, 5, 1, 0, 0, 8).key());
        l = FieldLogic.status(0, false, 5, 1, 12, 8, 8);
        assertEquals(FieldLogic.SUM + "limit", l.key());
        assertEquals(java.util.List.of("8", "12", "8"), l.args());
        l = FieldLogic.status(0, false, 5, 1, 3, 3, 8);
        assertEquals(working, l.state());
        assertEquals(FieldLogic.SUM + "powering", l.key());
        assertEquals(java.util.List.of("3", "3"), l.args());
    }
}
