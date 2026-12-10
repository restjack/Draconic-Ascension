package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #179: the shared scroll mark of the hand-drawn Portal Pedestal and Portal Tablet lists. */
class ScrollMarkTest {
    @Test
    void noMarkWhenEverythingFits() {
        assertNull(ScrollMark.place(117, 9, 0, 0));
        assertNull(ScrollMark.place(117, 9, 9, 0));
        assertNull(ScrollMark.place(117, 0, 5, 0));
    }

    @Test
    void lengthIsTheShownShareAndMovesTopToBottom() {
        double[] top = ScrollMark.place(117, 9, 18, 0), end = ScrollMark.place(117, 9, 18, 9);
        assertEquals(0, top[0]);
        assertEquals(58.5, top[1], 1e-9);
        assertEquals(117 - 58.5, end[0], 1e-9, "the last step puts the mark at the bottom");
        assertEquals(117 - 58.5, ScrollMark.place(117, 9, 18, 50)[0], 1e-9, "a scroll past the end stays at the bottom");
        assertEquals(0, ScrollMark.place(117, 9, 18, -3)[0], "and before the start at the top");
    }

    @Test
    void longListsKeepAMarkThatCanBeSeen() {
        double[] p = ScrollMark.place(130, 10, 1000, 990);
        assertEquals(ScrollMark.MIN_LENGTH, p[1]);
        assertEquals(130 - ScrollMark.MIN_LENGTH, p[0], 1e-9);
    }

    /** The same numbers the four pages worked out by hand before #179. */
    @Test
    void matchesTheOldCopies() {
        int rows = 10, rowH = 13;
        for (int total = 11; total < 60; total += 7)
            for (int scroll = 0; scroll <= total - rows; scroll++) {
                double track = rows * rowH, bar = Math.max(8, track * rows / total);
                double at = (track - bar) * scroll / Math.max(1, total - rows);
                double[] p = ScrollMark.place(track, rows, total, scroll);
                assertEquals(at, p[0], 1e-9);
                assertEquals(bar, p[1], 1e-9);
            }
    }

    /** #253: the flat scroll bar hides when its slider fills the track. */
    @Test
    void flatBarHidesWhenEverythingFits() {
        assertTrue(ScrollMark.fits(90, 90));
        assertTrue(ScrollMark.fits(89.6, 90)); // rounding
        assertTrue(ScrollMark.fits(0, 0)); // not laid out yet
        assertFalse(ScrollMark.fits(45, 90));
        assertFalse(ScrollMark.fits(89, 90));
    }
}
