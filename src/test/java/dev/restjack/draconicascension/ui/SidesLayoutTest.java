package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #564: one set of size rules for every sides view, and room for the 3D view in every square. */
class SidesLayoutTest {
    @Test
    void everySquareGetsTheThreeDView() {
        assertTrue(SidesLayout.INLINE >= SidesScene.MIN_SIZE, "a sides view on a screen is big enough for 3D");
        assertTrue(SidesLayout.WINDOW >= SidesLayout.INLINE, "the Sides window is never smaller than a view on a screen");
    }

    @Test
    void theFlatDrawingFitsTheSameSquare() {
        // every flat size sits in the 3D view's square, so the fallback keeps the same frame
        for (SidesIso iso : new SidesIso[]{SidesIso.SMALL, SidesIso.MEDIUM}) {
            assertEquals(SidesLayout.INLINE, SidesLayout.square(false, iso.size), "on a screen: " + iso.size);
            assertEquals(SidesLayout.WINDOW, SidesLayout.square(true, iso.size), "in the window: " + iso.size);
        }
        // the Rift Vault's own 112 px art sets its square
        assertEquals(SidesIso.VAULT.size, SidesLayout.square(false, SidesIso.VAULT.size));
    }

    @Test
    void layouts() {
        int s = SidesLayout.INLINE;
        assertEquals(s + SidesLayout.LIST_GAP + SidesLayout.LIST_MIN, SidesLayout.fullWidth(s));
        assertEquals(s + 1 + SidesLayout.LEGEND_H, SidesLayout.drawingHeight(s, true));
        assertEquals(s, SidesLayout.drawingHeight(s, false));
        // the six rows and the legend fit beside the square
        assertEquals(s, SidesLayout.fullHeight(s));
        assertTrue(4 + 6 * SidesLayout.ROW + 2 + SidesLayout.LEGEND_H <= s);
    }
}
