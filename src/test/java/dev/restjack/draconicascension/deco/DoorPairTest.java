package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** #362: the double door partner rule (which side, which doors pair). Facings: 0 south, 1 west, 2 north, 3 east. */
class DoorPairTest {
    private static final int SOUTH = 0, WEST = 1, NORTH = 2, EAST = 3;

    @Test
    void thePartnerIsOnTheSideAwayFromTheHinge() {
        assertEquals(EAST, DoorPair.partnerSide(NORTH, false), "north, left hinge: partner to the east");
        assertEquals(WEST, DoorPair.partnerSide(NORTH, true), "north, right hinge: partner to the west");
        assertEquals(NORTH, DoorPair.partnerSide(WEST, false));
        assertEquals(SOUTH, DoorPair.partnerSide(WEST, true));
        assertEquals(SOUTH, DoorPair.partnerSide(EAST, false), "wraps round");
        assertEquals(EAST, DoorPair.partnerSide(SOUTH, true), "wraps round the other way");
    }

    @Test
    void twoMirroredDoorsPointAtEachOther() {
        for (int f = 0; f < 4; f++) {
            int l = DoorPair.partnerSide(f, false), r = DoorPair.partnerSide(f, true);
            assertEquals((l + 2) % 4, r, "a left door's partner looks back at it: " + f);
            assertEquals(1, Math.abs(l - f) % 2, "beside the door, not in front or behind: " + f);
        }
    }

    @Test
    void onlySameFacingMirroredHingeSameHalfPairs() {
        assertTrue(DoorPair.pairs(NORTH, false, false, NORTH, true, false));
        assertTrue(DoorPair.pairs(EAST, true, true, EAST, false, true));
        assertFalse(DoorPair.pairs(NORTH, false, false, NORTH, false, false), "same hinge");
        assertFalse(DoorPair.pairs(NORTH, false, false, SOUTH, true, false), "other facing");
        assertFalse(DoorPair.pairs(NORTH, false, false, NORTH, true, true), "other half");
    }
}
