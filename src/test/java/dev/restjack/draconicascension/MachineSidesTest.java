package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.SideControl;
import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.MachineSides.*;
import static org.junit.jupiter.api.Assertions.*;

/** #436: a machine's packed pipe sides (the Repair Station's, later the Enchanter's). */
class MachineSidesTest {
    @Test
    void defaultIsBothEverywhere() {
        for (int d = 0; d < 6; d++) {
            assertEquals(BOTH, code(ALL_BOTH, d));
            assertTrue(mayIn(ALL_BOTH, d));
            assertTrue(mayOut(ALL_BOTH, d));
            assertFalse(mayIn(ALL_OFF, d));
            assertFalse(mayOut(ALL_OFF, d));
        }
    }

    @Test
    void setOneSideLeavesTheOthers() {
        int p = with(ALL_BOTH, 2, IN);
        p = with(p, 5, OUT);
        p = with(p, 0, OFF);
        assertArrayEquals(new int[]{OFF, BOTH, IN, BOTH, BOTH, OUT}, codes(p));
        assertTrue(mayIn(p, 2));
        assertFalse(mayOut(p, 2));
        assertFalse(mayIn(p, 5));
        assertTrue(mayOut(p, 5));
        assertFalse(mayIn(p, 0) || mayOut(p, 0));
    }

    @Test
    void brokenValues() {
        assertEquals(ALL_BOTH, with(ALL_BOTH, 7, OFF), "a side past 5 changes nothing");
        assertEquals(OFF, code(with(ALL_BOTH, 1, 9), 1), "a broken code is Off");
        assertEquals(OFF, code(ALL_BOTH, -1));
        assertEquals(ALL_BOTH, load(0xFFFFFFFF), "only the twelve side bits load");
    }

    @Test
    void codesAreTheRiftVaults() {
        assertSame(SideControl.VAULT, TABLE);
        assertEquals(SideControl.Mode.OFF, TABLE.mode(OFF));
        assertEquals(SideControl.Mode.IN, TABLE.mode(IN));
        assertEquals(SideControl.Mode.OUT, TABLE.mode(OUT));
        assertEquals(SideControl.Mode.BOTH, TABLE.mode(BOTH));
        for (int c = 0; c < 4; c++) assertEquals(c, TABLE.next(TABLE.next(TABLE.next(TABLE.next(c, false), false), false), false), "the picker cycles all four");
    }
}
