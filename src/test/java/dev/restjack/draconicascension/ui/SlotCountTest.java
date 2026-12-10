package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #236, #277: every item count a slot can show fits {@link SlotCount#ROOM} in Minecraft's font (counts are always drawn
 * with it, whatever the screen's text look), so two counts side by side keep at least a 1 px gap with vanilla's shadow.
 * 0-99 show in full, 100-999 as ".1k" to ".9k" (cut down).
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
        if (v < 100) assertEquals(Long.toString(v), s, "0-99 show in full");
        else if (v < 1000) assertEquals("." + v / 100 + "k", s, "100-999 show as .1k to .9k, cut down");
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
        assertTrue(FontWidths.pixel("999") > SlotCount.ROOM, "3 digits would touch the next count");
        assertEquals(SlotCount.ROOM, FontWidths.pixel("85k"), "the room is the widest 2-digit k count");
    }

    @Test
    void neighboursKeepAGap() {
        // #277: right-aligned counts in two slots side by side, drawn as pixels with vanilla's shadow: the left count's
        // last lit column (text or shadow) and the right count's first glyph column have at least 1 clear px between.
        for (long a = 2; a <= 200_000; a += a < 2_000 ? 1 : 37) {
            int wa = FontWidths.pixel(SlotCount.text(a, FontWidths::pixel));
            int lastLit = 17 - 1 - 1 + SlotCount.SHADOW_DX; // text ends at x + 17, the last glyph column is 2 px before
            for (long b : new long[]{2, 64, 100, 256, 999, 1_000, 4_096, 85_156, 99_999, 654_321, MOST}) {
                int wb = FontWidths.pixel(SlotCount.text(b, FontWidths::pixel));
                int firstLit = SlotCount.PITCH + 17 - wb;
                assertTrue(firstLit - lastLit - 1 >= 1, a + " next to " + b + ": no gap");
                assertEquals(firstLit - lastLit - 1, SlotCount.gap(wb), "gap() matches the pixels");
            }
            assertTrue(wa <= SlotCount.ROOM);
        }
    }

    @Test
    void vanillaShadow() {
        assertEquals(1, SlotCount.SHADOW_DX, "vanilla's shadow: 1 px right");
        assertEquals(1, SlotCount.SHADOW_DY, "vanilla's shadow: 1 px down");
        assertEquals(0xFFFFFFFF, SlotCount.INK, "white on both themes");
    }

    @Test
    void countsKeepWhatTheyCan() {
        assertEquals("64", SlotCount.text(64, FontWidths::pixel));
        assertEquals("99", SlotCount.text(99, FontWidths::pixel));
        assertEquals(".1k", SlotCount.text(100, FontWidths::pixel));
        assertEquals(".1k", SlotCount.text(199, FontWidths::pixel)); // cut down, never up to .2k
        assertEquals(".2k", SlotCount.text(256, FontWidths::pixel));
        assertEquals(".9k", SlotCount.text(999, FontWidths::pixel)); // never up to 1k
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
