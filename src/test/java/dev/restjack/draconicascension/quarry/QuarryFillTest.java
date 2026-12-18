package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #527: the Restore button: which area, the second press, the cost sums; the redesign's feed rule and speed hook. */
class QuarryFillTest {
    /** #540: one cost look every ESTIMATE_GAP ticks at most, whatever presses and Fill with changes come between. */
    @Test
    void estimateRateLimit() {
        assertFalse(QuarryFill.tooSoon(Long.MIN_VALUE, 0), "the first look");
        assertTrue(QuarryFill.tooSoon(100, 100));
        assertTrue(QuarryFill.tooSoon(100, 100 + QuarryFill.ESTIMATE_GAP - 1));
        assertFalse(QuarryFill.tooSoon(100, 100 + QuarryFill.ESTIMATE_GAP));
        assertFalse(QuarryFill.tooSoon(100, 50), "time went back (a world loaded): not held");
    }

    @Test
    void area() {
        assertEquals(QuarryFill.Area.RUNNING, QuarryFill.area(true, true, false, false));
        assertEquals(QuarryFill.Area.RESUME, QuarryFill.area(false, true, true, false));
        assertEquals(QuarryFill.Area.JOB, QuarryFill.area(false, true, false, true));
        assertEquals(QuarryFill.Area.DONE, QuarryFill.area(false, false, false, true));
        assertEquals(QuarryFill.Area.SETUP, QuarryFill.area(false, false, false, false));
    }

    /** #527 redesign: the blocks come from what is fed: dirt only gives dirt, stone only stone, both dirt on top. */
    @Test
    void feedOrder() {
        // a grass or dirt spot: its own items, then stone (cobblestone and cobbled deepslate count as stone)
        assertEquals(List.of("minecraft:dirt", "minecraft:grass_block", "minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate",
                "minecraft:cobbled_deepslate"), QuarryFill.order(List.of("minecraft:dirt", "minecraft:grass_block")));
        // a stone spot: stone, cobblestone, then deepslate, then dirt
        assertEquals(List.of("minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate", "minecraft:cobbled_deepslate", "minecraft:dirt",
                "minecraft:grass_block"), QuarryFill.order(List.of("minecraft:stone", "minecraft:cobblestone")));
        // a sand top: sand if fed, else dirt, else stone
        assertEquals(List.of("minecraft:sand", "minecraft:dirt", "minecraft:grass_block", "minecraft:stone", "minecraft:cobblestone",
                "minecraft:deepslate", "minecraft:cobbled_deepslate"), QuarryFill.order(List.of("minecraft:sand")));
    }

    @Test
    void standIns() {
        assertEquals("minecraft:grass_block", QuarryFill.standIn("minecraft:dirt", "minecraft:grass_block"), "dirt on top is grass");
        assertEquals("minecraft:dirt", QuarryFill.standIn("minecraft:dirt", "minecraft:stone"), "dirt only: a stone spot gets dirt");
        assertEquals("minecraft:dirt", QuarryFill.standIn("minecraft:grass_block", "minecraft:sand"));
        assertEquals("minecraft:stone", QuarryFill.standIn("minecraft:cobblestone", "minecraft:grass_block"), "stone only: the top is stone");
        assertEquals("minecraft:stone", QuarryFill.standIn("minecraft:stone", "minecraft:dirt"));
        assertEquals("minecraft:deepslate", QuarryFill.standIn("minecraft:cobbled_deepslate", "minecraft:stone"), "cobbled deepslate is real deepslate");
        assertNull(QuarryFill.standIn("minecraft:sand", "minecraft:sand"));
    }

    @Test
    void speedHook() {
        assertEquals(40.0, QuarryFill.speed(20, 2), "two heads fill at twice the speed");
        assertEquals(20.0, QuarryFill.speed(20, 0), "at least one head");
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
        long[] have = {1, 5};
        assertEquals(0, QuarryFill.missing(need, have), "dirt short by 2, the spare stone fills in");
        assertEquals(2, QuarryFill.shortOf(need, have, QuarryRestoreSettings.NEED_DIRT));
        assertEquals(0, QuarryFill.shortOf(need, have, QuarryRestoreSettings.NEED_STONE));
        assertEquals(1, QuarryFill.missing(need, new long[]{1, 4}), "one short in all");
        assertArrayEquals(new long[]{3, 3}, need);
    }

    @Test
    void littleWarning() {
        assertTrue(QuarryFill.little(0, 100), "nothing of 100 open columns");
        assertTrue(QuarryFill.little(4, 100), "4% is little");
        assertFalse(QuarryFill.little(5, 100), "5% is not");
        assertFalse(QuarryFill.little(0, 0), "no open column: nothing to warn about");
        assertTrue(new QuarryFill.Estimate(1, 0, 0, 0, new int[4], 1, 3_657, new long[2]).little(), "the pit case: 1 column of thousands");
    }
}
