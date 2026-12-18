package dev.restjack.draconicascension.quarry.client;

import dev.restjack.draconicascension.ui.SidesLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #564: the Quarry's Sides tab uses the shared square, its legend fits above the button row, the key column has room. */
class QuarrySidesLayoutTest {
    @Test
    void theViewAndItsLegendFitThePage() {
        int s = SidesLayout.INLINE;
        // the screen's constants (inlined: no client class is loaded)
        assertTrue(QuarryScreen.PAGE_Y + SidesLayout.drawingHeight(s, true) <= QuarryScreen.BUTTONS_Y - 2, "legend above the buttons");
        assertTrue(QuarryScreen.CW - s - SidesLayout.LIST_GAP >= SidesLayout.LIST_MIN, "the key column beside it is as wide as a sides list");
    }
}
