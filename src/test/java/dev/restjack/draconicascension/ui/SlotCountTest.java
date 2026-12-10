package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #236: every item count a slot can show fits {@link SlotCount#ROOM} in Minecraft's font (counts are always drawn with
 * it, whatever the screen's text look), so two counts side by side keep at least a 1 px gap. The shadow falls straight
 * down and takes no width, so 0-999 show in full.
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
        if (v < 1000) assertEquals(Long.toString(v), s, "0-999 show in full");
    }

    @Test
    void everyCountFitsWithAGap() {
        for (long v = 0; v <= 200_000; v++) check(v);
        for (long v = 200_000; v <= MOST; v += 97) check(v);
        for (long v : new long[]{999, 1_000, 9_999, 10_000, 99_999, 100_000, 999_999, 1_000_000, MOST - 1, MOST}) check(v);
    }

    @Test
    void theRoomLeavesAGap() {
        assertEquals(1, SlotCount.gap(SlotCount.ROOM));
        assertEquals(0, SlotCount.gap(SlotCount.ROOM + 1), "a count 1 px wider than the room touches the next one");
        assertEquals(SlotCount.ROOM, FontWidths.pixel("999"), "the room is the widest 3-digit count");
    }

    @Test
    void theShadowTakesNoWidth() {
        assertEquals(0, SlotCount.SHADOW_DX, "a sideways shadow fills the 1 px gap");
        assertEquals(1, SlotCount.SHADOW_DY);
        assertNotEquals(SlotCount.DARK_INK, SlotCount.DARK_SHADOW);
        assertNotEquals(SlotCount.LIGHT_INK, SlotCount.LIGHT_SHADOW);
    }

    @Test
    void countsKeepWhatTheyCan() {
        assertEquals("64", SlotCount.text(64, FontWidths::pixel));
        assertEquals("256", SlotCount.text(256, FontWidths::pixel));
        assertEquals("999", SlotCount.text(999, FontWidths::pixel));
        assertEquals("1k", SlotCount.text(1_000, FontWidths::pixel));
        assertEquals("1k", SlotCount.text(1_999, FontWidths::pixel)); // cut down, never up to 2k
        assertEquals("4k", SlotCount.text(4_096, FontWidths::pixel));
        assertEquals("65k", SlotCount.text(65_536, FontWidths::pixel));
        assertEquals("99k", SlotCount.text(99_999, FontWidths::pixel)); // never up to .1M
        assertEquals(".1M", SlotCount.text(131_072, FontWidths::pixel));
        assertEquals(".6M", SlotCount.text(654_321, FontWidths::pixel));
        assertEquals("4M", SlotCount.text(MOST, FontWidths::pixel));
    }
}
