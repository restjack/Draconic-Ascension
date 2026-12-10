package dev.restjack.draconicascension.gadget.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The Weave I/O side list's rows: the threads line has its own room (#285). */
class SideRowLayoutTest {
    /** A glyph's height (the line height less its 1 px gap). */
    private static final int GLYPH = SideRowLayout.LINE - 1;

    @Test
    void theThreadsLineSitsInsideItsRow() {
        // the rule leaves room under the row above's second line (that row's text reaches the row's bottom)
        assertTrue(SideRowLayout.ROW + SideRowLayout.FOOT_RULE_Y > SideRowLayout.UNDER_Y + GLYPH, "rule on the row above's text");
        assertTrue(SideRowLayout.FOOT_TEXT_Y >= SideRowLayout.FOOT_RULE_Y + 3, "text on the rule");
        // the list's bottom edge is drawn just under the last row: keep 2 px clear
        assertTrue(SideRowLayout.FOOT_TEXT_Y + GLYPH <= SideRowLayout.ROW - 2, "text on the list's bottom edge");
    }
}
