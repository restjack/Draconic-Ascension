package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.LightShapes;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #144 example screen: the crystal light shape picker fits the 320x240 rule and has a cell for every shape. The
 * screen's sizes are compile-time constants, so this reads them without loading client classes.
 */
class LightShapeLayoutTest {
    @Test
    void fitsTheWindowRule() {
        assertTrue(Layout.WIDTH <= Layout.MAX_WIDTH, "width " + Layout.WIDTH);
        assertTrue(Layout.HEIGHT <= Layout.MAX_HEIGHT, "height " + Layout.HEIGHT);
    }

    @Test
    void everyShapeHasACell() {
        assertTrue(LightShapes.COUNT <= Layout.COLS * Layout.ROWS);
        assertTrue(LightShapes.COUNT > Layout.COLS * (Layout.ROWS - 1), "a whole empty row");
    }

    @Test
    void iconsFitTheirCells() {
        assertTrue(16 * Layout.ICON <= Layout.CELL - 2);
    }

    /** Copies of the screen's constants (inlined by javac: no client class is loaded). */
    private static final class Layout {
        static final int WIDTH = LightShapeScreen.WIDTH;
        static final int HEIGHT = LightShapeScreen.HEIGHT;
        static final int COLS = LightShapeScreen.COLS;
        static final int ROWS = LightShapeScreen.ROWS;
        static final int CELL = LightShapeScreen.CELL;
        static final int ICON = LightShapeScreen.ICON;
        static final int MAX_WIDTH = dev.restjack.draconicascension.ui.Panel.MAX_WIDTH;
        static final int MAX_HEIGHT = dev.restjack.draconicascension.ui.Panel.MAX_HEIGHT;
    }
}
