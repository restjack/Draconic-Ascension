package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.ui.SideFrame.*;
import static org.junit.jupiter.api.Assertions.*;

/** #87: relative and world sides, and which way the drawing turns for a block with no front. */
class SideFrameTest {
    @Test
    void worldAndRelativeAreInverse() {
        for (int f = NORTH; f <= EAST; f++) {
            boolean[] seen = new boolean[COUNT];
            for (int r = 0; r < COUNT; r++) {
                int w = world(r, f);
                assertFalse(seen[w], "each world side once");
                seen[w] = true;
                assertEquals(r, relative(w, f));
            }
        }
    }

    @Test
    void theDrawingFacesTheViewer() {
        // looking north (standing south of the block): its south side faces the player, east is on the right
        int front = towardViewer(NORTH);
        assertEquals(SOUTH, front);
        assertEquals(EAST, world(RIGHT, front));
        assertEquals(WEST, world(LEFT, front));
        assertEquals(NORTH, world(BACK, front));
        assertEquals(UP, world(TOP, front));
        assertEquals(EAST, towardViewer(WEST));
        assertEquals(SOUTH, towardViewer(-1), "no player (screen export): south");
        assertEquals(SOUTH, towardViewer(UP), "never up or down");
    }

    @Test
    void theListShowsEverySideOnce() {
        boolean[] seen = new boolean[COUNT];
        for (int w : WORLD_LIST) {
            assertFalse(seen[w]);
            seen[w] = true;
        }
        assertEquals(UP, WORLD_LIST[0]);
    }

    @Test
    void hiddenSidesAreTheFarOnes() {
        assertTrue(hidden(BACK) && hidden(LEFT) && hidden(BOTTOM));
        assertFalse(hidden(FRONT) || hidden(RIGHT) || hidden(TOP));
    }
}
