package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #204 (#210): the Info window grows to its text: rows, paragraph gaps, and the window's minimum. */
class InfoHeightTest {
    @Test
    void oneRowIsTenPixels() {
        assertEquals(10, InfoHeight.text(new int[]{1}, new boolean[]{false}));
    }

    @Test
    void paragraphsAreThreeApartAndOneAfterAHeading() {
        // heading (1 row) + 1, paragraph of 3 rows + 3, paragraph of 2 rows; no gap after the last
        assertEquals(10 + 1 + 30 + 3 + 20, InfoHeight.text(new int[]{1, 3, 2}, new boolean[]{true, false, false}));
    }

    @Test
    void anEmptyParagraphStillTakesARow() {
        assertEquals(10 + 3 + 10, InfoHeight.text(new int[]{0, 1}, new boolean[]{false, false}));
    }

    @Test
    void noTextIsZero() {
        assertEquals(0, InfoHeight.text(new int[0], new boolean[0]));
    }

    @Test
    void theWindowNeverShrinksUnderItsMinimum() {
        assertEquals(120, InfoHeight.window(13, 20, 120));
        // a long text in the smooth font grows the window past the old fixed size (the cut last paragraph)
        assertEquals(13 + 150 + 4, InfoHeight.window(13, 150, 120));
    }
}
