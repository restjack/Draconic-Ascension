package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #527: the Job page's Restore: which area, the fill choice, the second press, and the cost sums. */
class QuarryFillTest {
    @Test
    void area() {
        assertEquals(QuarryFill.Area.RUNNING, QuarryFill.area(true, true, false, false));
        assertEquals(QuarryFill.Area.RESUME, QuarryFill.area(false, true, true, false));
        assertEquals(QuarryFill.Area.JOB, QuarryFill.area(false, true, false, true));
        assertEquals(QuarryFill.Area.DONE, QuarryFill.area(false, false, false, true));
        assertEquals(QuarryFill.Area.SETUP, QuarryFill.area(false, false, false, false));
    }

    @Test
    void fillChoice() {
        var d = QuarryRestoreSettings.DEFAULT;
        assertEquals(QuarryRestoreSettings.FILL_ORIGINAL, d.fill());
        assertFalse(d.picked());
        var p = d.withFill(QuarryRestoreSettings.FILL_PICKED);
        assertTrue(p.picked());
        assertTrue(p.withMaterial(1).withReserve(3).withTiming(1).withSource(0).withSwitch(QuarryRestoreSettings.TUFF, true).picked(), "kept by every step");
        assertEquals(QuarryRestoreSettings.FILL_ORIGINAL, new QuarryRestoreSettings(0, 0, 0, 0, 0, 9).fill());
        assertEquals("minecraft:grass_block", d.pickedTop());
        var noDirt = d.withSwitch(QuarryRestoreSettings.DIRT, false);
        assertEquals("minecraft:stone", noDirt.pickedTop());
        assertEquals("minecraft:sand", noDirt.withSwitch(QuarryRestoreSettings.SAND, true).pickedTop());
        assertEquals("minecraft:gravel", noDirt.withSwitch(QuarryRestoreSettings.GRAVEL, true).pickedTop());
    }

    @Test
    void secondPress() {
        assertFalse(QuarryFill.confirmed(Long.MIN_VALUE, 10, 0, 0), "never asked");
        assertTrue(QuarryFill.confirmed(100, 100 + QuarryFill.ASK_TICKS, 7, 7));
        assertFalse(QuarryFill.confirmed(100, 101 + QuarryFill.ASK_TICKS, 7, 7), "too late");
        assertFalse(QuarryFill.confirmed(100, 150, 7, 8), "another area or choice");
    }

    @Test
    void costSums() {
        long[] need = new long[QuarryRestoreSettings.NEEDS];
        // grass at y 10, filled from y 4: 7 spots, the one at y 8 taken (not open)
        long n = QuarryFill.column(need, "minecraft:grass_block", 10, 4, 100, y -> y != 8);
        assertEquals(6, n);
        assertEquals(3, need[QuarryRestoreSettings.NEED_DIRT]); // 10, 9, 7 (8 taken)
        assertEquals(3, need[QuarryRestoreSettings.NEED_STONE]); // 6, 5, 4
        assertEquals(0, QuarryFill.column(new long[QuarryRestoreSettings.NEEDS], "minecraft:stone", 3, 4, 100, y -> true), "ground under the area");
        long[] have = {1, 5, 0, 0, 0};
        assertEquals(2, QuarryFill.missing(need, have), "dirt short by 2, stone covered");
        assertArrayEquals(new long[]{3, 3, 0, 0, 0}, need);
    }
}
