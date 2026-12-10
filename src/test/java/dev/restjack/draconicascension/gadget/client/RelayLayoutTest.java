package dev.restjack.draconicascension.gadget.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #239: the Relay page grows with its wrapped text: the list starts under the description and everything fits. */
class RelayLayoutTest {
    /** The Relay page's height in the Weave window (240 high: status box 28 + 4 px, top row 16). */
    private static final int PAGE_H = 240 - 28 - 4 - 16;

    @Test
    void twoLinesKeepTheOldLayout() {
        assertEquals(42, RelayLayout.boxY(2));
        assertEquals(7, RelayLayout.rows(PAGE_H, 2, 1));
        assertEquals(42 + 7 * 18 + 2 + 4, RelayLayout.rangeY(2, 7));
    }

    @Test
    void theListStartsUnderEveryLineOfTheDescription() {
        for (int lines = 1; lines <= 6; lines++) {
            int textBottom = RelayLayout.TEXT_Y + 2 + lines * RelayLayout.LINE;
            assertTrue(RelayLayout.boxY(lines) >= textBottom + 2, lines + " lines: the list covers the text");
            assertTrue(RelayLayout.boxY(lines) <= textBottom + 6, lines + " lines: too big a gap");
        }
        assertEquals(RelayLayout.boxY(2) + RelayLayout.LINE, RelayLayout.boxY(3), "a third line moves the list down one line");
    }

    @Test
    void theRangeLineFitsThePageWhateverWraps() {
        for (int desc = 1; desc <= 5; desc++)
            for (int range = 1; range <= 3; range++) {
                int rows = RelayLayout.rows(PAGE_H, desc, range);
                assertTrue(rows >= 1 && rows <= RelayLayout.MAX_ROWS);
                int bottom = RelayLayout.rangeY(desc, rows) + range * RelayLayout.LINE;
                assertTrue(bottom <= PAGE_H, desc + " / " + range + " lines: the range line ends at " + bottom + ", past " + PAGE_H);
            }
    }

    @Test
    void longerTextShowsFewerRowsNotCutText() {
        assertTrue(RelayLayout.rows(PAGE_H, 3, 2) < RelayLayout.MAX_ROWS);
        assertTrue(RelayLayout.rows(PAGE_H, 3, 2) >= 5, "the list still shows most links");
    }
}
