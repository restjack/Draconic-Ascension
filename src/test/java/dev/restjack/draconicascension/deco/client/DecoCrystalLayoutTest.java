package dev.restjack.draconicascension.deco.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #224: the Decorative Crystal picker fits the 320x240 rule, has a cell for every style and tier, and its two option
 * columns fit the window. The screen's sizes are compile-time constants, so this reads them without loading client classes.
 */
class DecoCrystalLayoutTest {
    @Test
    void fitsTheWindowRule() {
        assertTrue(Layout.WIDTH <= Layout.MAX_WIDTH, "width " + Layout.WIDTH);
        assertTrue(Layout.HEIGHT <= Layout.MAX_HEIGHT, "height " + Layout.HEIGHT);
    }

    @Test
    void everyStyleAndTierHasACell() {
        assertEquals(dev.restjack.draconicascension.deco.DecoCrystalLook.STYLES.size(), Layout.STYLES);
        assertEquals(dev.restjack.draconicascension.deco.DecoIds.TIERS.length, Layout.TIERS);
        assertTrue(Layout.TIER_LEFT + Layout.TIERS * Layout.CELL <= Layout.WIDTH, "the tier row fits");
        assertTrue(16 * Layout.ICON <= Layout.CELL - 2, "icons fit their cells");
    }

    @Test
    void optionButtonsFit() {
        assertTrue(2 * Layout.BUTTON_W + Layout.BUTTON_GAP <= Layout.WIDTH - 8, "two columns");
        assertTrue(Layout.BUTTON_W >= 90, "room for \"Motion: Slow spin\"");
    }

    /** Copies of the screen's constants (inlined by javac: no client class is loaded). */
    private static final class Layout {
        static final int WIDTH = DecoCrystalScreen.WIDTH, HEIGHT = DecoCrystalScreen.HEIGHT;
        static final int STYLES = DecoCrystalScreen.STYLES, TIERS = DecoCrystalScreen.TIERS, CELL = DecoCrystalScreen.CELL, ICON = DecoCrystalScreen.ICON;
        static final int TIER_LEFT = DecoCrystalScreen.TIER_LEFT, BUTTON_W = DecoCrystalScreen.BUTTON_W, BUTTON_GAP = DecoCrystalScreen.BUTTON_GAP;
        static final int MAX_WIDTH = dev.restjack.draconicascension.ui.Panel.MAX_WIDTH;
        static final int MAX_HEIGHT = dev.restjack.draconicascension.ui.Panel.MAX_HEIGHT;
    }
}
