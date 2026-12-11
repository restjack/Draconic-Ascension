package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #324: tabs as wide as their labels, the spare room shared out, short labels when the full ones don't fit. */
class TabWidthsTest {
    @Test
    void labelsPlusPadAndTheRestShared() {
        TabWidths.Layout l = TabWidths.of(new int[]{10, 20, 30}, new int[]{10, 20, 30}, 100, 2);
        assertFalse(l.shortLabels());
        // 10 + 20 + 30 + 3 * PAD + 2 gaps = 82: 18 px over, 6 each
        assertArrayEquals(new int[]{22, 32, 42}, l.widths());
        assertEquals(0, l.x(0, 2));
        assertEquals(24, l.x(1, 2));
        assertEquals(58, l.x(2, 2));
        assertEquals(100, l.x(2, 2) + l.widths()[2]);
    }

    @Test
    void oddSpareGoesToTheFirstTabs() {
        assertArrayEquals(new int[]{8, 7}, TabWidths.of(new int[]{0, 0}, new int[]{0, 0}, 17, 2).widths());
    }

    @Test
    void shortLabelsWhenTheFullOnesDoNotFit() {
        TabWidths.Layout l = TabWidths.of(new int[]{50, 50}, new int[]{30, 30}, 90, 2);
        assertTrue(l.shortLabels());
        assertArrayEquals(new int[]{44, 44}, l.widths());
    }

    @Test
    void evenSplitWhenNothingFits() {
        TabWidths.Layout l = TabWidths.of(new int[]{80, 80}, new int[]{70, 70}, 50, 2);
        assertTrue(l.shortLabels());
        assertArrayEquals(new int[]{24, 24}, l.widths());
    }
}
