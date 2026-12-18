package dev.restjack.draconicascension.quarry.client;

import dev.restjack.draconicascension.ui.SidesLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #564: the Quarry's Sides tab uses the shared square (104 px), its legend fits above the button row, the column beside
 * it has room, and (the four key rows gone: the legend has them) its title, counts and hint sit beside the view.
 */
class QuarrySidesLayoutTest {
    @Test
    void theViewAndItsLegendFitThePage() {
        int s = SidesLayout.INLINE;
        // the screen's constants (inlined: no client class is loaded)
        assertTrue(QuarryScreen.PAGE_Y + SidesLayout.drawingHeight(s, true) <= QuarryScreen.BUTTONS_Y - 2, "legend above the buttons");
        assertTrue(QuarryScreen.CW - s - SidesLayout.LIST_GAP >= SidesLayout.LIST_MIN, "the key column beside it is as wide as a sides list");
        assertEquals(104, s, "the shared on-screen size");
        assertTrue(QuarryScreen.SIDES_COUNT_Y >= 1 + 9 + 2 && QuarryScreen.SIDES_HINT_Y >= QuarryScreen.SIDES_COUNT_Y + 9 + 2, "rows apart");
        assertTrue(QuarryScreen.SIDES_HINT_Y + 9 <= s, "the rows stay beside the view");
    }
}
