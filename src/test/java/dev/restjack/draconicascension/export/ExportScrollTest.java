package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #296: the scroll a shot needs to show one card of a scrolled page. */
class ExportScrollTest {
    @Test
    void aPageThatFitsStaysAtTheTop() {
        assertEquals(0, ExportScroll.toShow(120, 180, 200));
        assertEquals(0, ExportScroll.toShow(120, 200, 200));
    }

    @Test
    void theCardGoesToTheViewsTop() {
        // page 600 tall, view 200: 400 hidden; a card at 102 needs 100 scrolled (2 px kept above it)
        double pos = ExportScroll.toShow(102, 600, 200);
        assertEquals(0.25, pos, 1e-9);
        double offset = pos * (600 - 200);
        assertTrue(102 - offset >= 0 && 102 - offset <= ExportScroll.MARGIN, "the card's top is in view, at the top");
    }

    @Test
    void aCardNearTheEndScrollsToTheEnd() {
        assertEquals(1, ExportScroll.toShow(550, 600, 200));
    }

    @Test
    void theFirstCardNeedsNoScroll() {
        assertEquals(0, ExportScroll.toShow(1, 600, 200));
    }
}
