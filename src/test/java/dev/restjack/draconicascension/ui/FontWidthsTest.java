package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #327: the smooth font measure matches the game. Numbers read from the smooth-font screen exports (Weave I/O, items
 * tab), where the side list's last line "Threads 0/8 · up to 16 blocks" has its "b" 182 screen px after its "T" at GUI
 * scale 2 and 279 at scale 3 (FreeType's sum is 278; the rest is the two letters' own left edges).
 */
class FontWidthsTest {
    private static final String BEFORE_B = "Threads 0/8 · up to 16 ";

    @Test
    void matchesTheExports() {
        assertEquals(91, FontWidths.smoothAt(BEFORE_B, 2), "182 screen px at scale 2");
        assertEquals(93, FontWidths.smoothAt(BEFORE_B, 3), "278 screen px at scale 3");
        // "Redstone" on the tab row is 38.3 GUI px of ink at scale 3; the old measure (per ascent - descent) said 33
        assertTrue(FontWidths.smooth("Redstone") >= 39, "Redstone: " + FontWidths.smooth("Redstone"));
    }

    @Test
    void widestOfScalesOneToThree() {
        for (String s : new String[]{"Redstone 1 on", "Quarter", "32 items/10 ticks"})
            assertEquals(Math.max(FontWidths.smoothAt(s, 1), Math.max(FontWidths.smoothAt(s, 2), FontWidths.smoothAt(s, 3))), FontWidths.smooth(s), s);
        // #328: GUI scale 1 draws some texts wider than 2 and 3 do, so it is checked too
        assertTrue(FontWidths.smoothAt("Redstone 1 on", 1) > Math.max(FontWidths.smoothAt("Redstone 1 on", 2), FontWidths.smoothAt("Redstone 1 on", 3)));
    }

    @Test
    void skippedAndMissingCharactersUseThePixelFont() {
        assertEquals(FontWidths.pixel("•"), FontWidths.smooth("•"), "the font skips the dot");
        assertEquals(3, FontWidths.pixel("•"), "the pixel font's dot");
        assertEquals(FontWidths.pixel("✔"), FontWidths.smooth("✔"), "the tick comes from DA's icon sheet in both (#568)");
        assertEquals(8, FontWidths.pixel("✔"), "7 px of art and 1 px space");
    }
}
