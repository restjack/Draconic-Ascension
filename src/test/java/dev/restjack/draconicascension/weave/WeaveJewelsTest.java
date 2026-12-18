package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.weave.WeaveJewels.Look.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #565: the Weave I/O's channel jewels: the masks, the throttle and each jewel's look. */
class WeaveJewelsTest {
    @Test
    void useWordJoinsSidesAndLinks() {
        assertEquals(0, WeaveJewels.useWord(0, 0, false));
        assertEquals(0b1011, WeaveJewels.useWord(0b0011, 0b1001, false));
        assertEquals(0b1 | WeaveJewels.OFF, WeaveJewels.useWord(0b1, 0, true));
        assertEquals(WeaveJewels.OFF, WeaveJewels.useWord(0, 0, true));
        assertEquals(0xFFFF, WeaveJewels.useWord(-1, 0, false)); // only 16 colour bits; OFF never comes from a mask
    }

    @Test
    void looks() {
        int use = 1 << 14; // red
        assertEquals(DARK, WeaveJewels.look(0, 0, 16, use, 0));
        assertEquals(LIT, WeaveJewels.look(1, 14, 16, use, 0));
        assertEquals(PULSE, WeaveJewels.look(1, 14, 16, use, 1 << 14));
        assertEquals(DARK, WeaveJewels.look(1, 0, 16, use, 1)); // traffic on an unused colour does not light it
        assertEquals(SOCKET, WeaveJewels.look(8, 14, 8, use, 1 << 14)); // past the tier's colours
        assertEquals(GREY, WeaveJewels.look(1, 14, 16, use | WeaveJewels.OFF, 1 << 14));
        assertEquals(GREY, WeaveJewels.look(1, 0, 16, WeaveJewels.OFF, 0));
    }

    @Test
    void trafficLastsOneSecond() {
        WeaveJewels.Traffic t = new WeaveJewels.Traffic();
        assertEquals(0, t.mask(0));
        assertEquals(0, t.mask(1_000_000));
        t.note(3, 100);
        assertEquals(1 << 3, t.mask(100));
        assertEquals(1 << 3, t.mask(100 + WeaveJewels.WINDOW - 1));
        assertEquals(0, t.mask(100 + WeaveJewels.WINDOW));
        t.note(-1, 100); // out of range: ignored
        t.note(16, 100);
        assertEquals(0, t.mask(100 + WeaveJewels.WINDOW));
        t.noteAll(0b101, 200);
        assertEquals(0b101, t.mask(205));
        t.note(0, 215);
        assertEquals(0b001, t.mask(225));
    }

    @Test
    void throttledToOneUpdateEveryStep() {
        for (long seed : new long[]{0, 7, -3, Long.MAX_VALUE / 3}) {
            int due = 0;
            long first = -1;
            for (long now = 0; now < 100; now++)
                if (WeaveJewels.due(now, seed)) {
                    if (first >= 0) assertEquals(0, (now - first) % WeaveJewels.STEP);
                    if (first < 0) first = now;
                    due++;
                }
            assertEquals(100 / WeaveJewels.STEP, due, "seed " + seed);
        }
        assertTrue(WeaveJewels.STEP < WeaveJewels.WINDOW, "a pulse must last past the next update");
    }

    @Test
    void trafficBitSeenAtTheNextUpdateAndGoneWithinTheWindowAndAStep() {
        // a move at tick m shows at the first update at or after m, and clears by m + WINDOW + STEP
        WeaveJewels.Traffic t = new WeaveJewels.Traffic();
        long seed = 4, m = 33;
        t.note(5, m);
        long on = -1, off = -1;
        for (long now = m; now < m + 100; now++) {
            if (!WeaveJewels.due(now, seed)) continue;
            boolean bit = (t.mask(now) >> 5 & 1) != 0;
            if (bit && on < 0) on = now;
            if (!bit && on >= 0 && off < 0) off = now;
        }
        assertTrue(on >= m && on < m + WeaveJewels.STEP, "on at " + on);
        assertTrue(off >= m + WeaveJewels.WINDOW && off < m + WeaveJewels.WINDOW + WeaveJewels.STEP, "off at " + off);
    }

    @Test
    void pulseStaysInRange() {
        for (float t = 0; t < 50; t += 0.37F) {
            float p = WeaveJewels.pulse(t);
            assertTrue(p >= 0 && p <= 1, "pulse " + p);
        }
        assertFalse(WeaveJewels.pulse(0) == WeaveJewels.pulse(WeaveJewels.PULSE_TICKS / 4));
    }
}
