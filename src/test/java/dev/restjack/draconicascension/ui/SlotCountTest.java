package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #236: every item count a slot can show fits {@link SlotCount#ROOM} in Minecraft's font (counts are always drawn with
 * it, whatever the screen's text look), so two counts side by side keep at least a 1 px gap.
 */
class SlotCountTest {
    /** The most a Rift Vault slot holds: the largest stack card the server config allows (65,536) times 64. */
    private static final long MOST = 64L << 16;

    private static void check(long v) {
        String s = SlotCount.text(v, FontWidths::pixel);
        if (v == 1) {
            assertNull(s, "a stack of 1 shows no count");
            return;
        }
        int w = FontWidths.pixel(s);
        assertTrue(w <= SlotCount.ROOM, v + " -> \"" + s + "\" is " + w + " px, room " + SlotCount.ROOM);
        assertTrue(SlotCount.gap(w) >= 1, v + " -> \"" + s + "\" leaves no gap to the next count");
        assertFalse(s.matches("\\.0+\\D*"), v + " -> \"" + s + "\" reads as nothing");
    }

    @Test
    void everyCountFitsWithAGap() {
        for (long v = 0; v <= 200_000; v++) check(v);
        for (long v = 200_000; v <= MOST; v += 97) check(v);
        for (long v : new long[]{999, 1_000, 9_999, 10_000, 99_999, 100_000, 999_999, 1_000_000, MOST - 1, MOST}) check(v);
    }

    @Test
    void theRoomLeavesAGap() {
        assertTrue(SlotCount.ROOM < SlotCount.PITCH, "a count as wide as the slot pitch touches the next one");
        assertEquals(1, SlotCount.gap(SlotCount.ROOM));
    }

    @Test
    void countsKeepWhatTheyCan() {
        assertEquals("64", SlotCount.text(64, FontWidths::pixel));
        assertEquals(".2k", SlotCount.text(256, FontWidths::pixel));
        assertEquals("4k", SlotCount.text(4_096, FontWidths::pixel));
        assertEquals("65k", SlotCount.text(65_536, FontWidths::pixel));
        assertEquals(".1M", SlotCount.text(131_072, FontWidths::pixel));
        assertEquals("4M", SlotCount.text(MOST, FontWidths::pixel));
    }
}
