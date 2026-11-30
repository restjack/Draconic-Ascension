package dev.restjack.draconicascension.pedestal;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.pedestal.PortalFace.*;
import static org.junit.jupiter.api.Assertions.*;

class PortalFaceTest {
    @Test
    void lookFromThePedestalOutwards() {
        assertEquals(SOUTH, look(true, 0.5, 0.5, 0.5, 3.5));
        assertEquals(NORTH, look(true, 0.5, 0.5, 0.5, -2.5));
        assertEquals(EAST, look(false, 0.5, 0.5, 3.5, 0.5));
        assertEquals(WEST, look(false, 0.5, 0.5, -2.5, 0.5));
    }

    @Test
    void columnsCountFromTheViewersLeft() {
        // looking north, the viewer's left is west (smaller x)
        assertArrayEquals(new int[]{0, 0, 3, 3}, cell(10, 64, 10, 12, 64, 66, NORTH));
        assertArrayEquals(new int[]{2, 2, 3, 3}, cell(12, 66, 10, 12, 64, 66, NORTH));
        // looking south, the viewer's left is east (bigger x)
        assertArrayEquals(new int[]{0, 1, 3, 3}, cell(12, 65, 10, 12, 64, 66, SOUTH));
        // looking east, left is north (smaller z); looking west, left is south
        assertArrayEquals(new int[]{0, 0, 2, 3}, cell(-5, 0, -5, -4, 0, 2, EAST));
        assertArrayEquals(new int[]{1, 0, 2, 3}, cell(-5, 0, -5, -4, 0, 2, WEST));
        assertTrue(flipped(SOUTH) && flipped(WEST) && !flipped(NORTH) && !flipped(EAST));
    }
}
