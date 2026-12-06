package dev.restjack.draconicascension.vault;

import static dev.restjack.draconicascension.vault.VaultSides.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Run 2f: sides named from the latch, the mapping to world sides, and the migration of old saves. */
class VaultSidesTest {
    @Test
    void facingNorthMapsAsSeenFromTheLatch() {
        // the latch faces north; standing north of it, looking south: left is east, right is west
        assertEquals(NORTH, world(FRONT, NORTH));
        assertEquals(SOUTH, world(BACK, NORTH));
        assertEquals(EAST, world(LEFT, NORTH));
        assertEquals(WEST, world(RIGHT, NORTH));
        assertEquals(UP, world(TOP, NORTH));
        assertEquals(DOWN, world(BOTTOM, NORTH));
    }

    @Test
    void everyFacingIsAOneToOneMap() {
        for (int f = NORTH; f <= EAST; f++) {
            boolean[] seen = new boolean[6];
            for (int r = 0; r < COUNT; r++) {
                int w = world(r, f);
                assertFalse(seen[w], "facing " + f + ": world side " + w + " twice");
                seen[w] = true;
                assertEquals(r, relative(w, f), "round trip");
            }
            assertEquals(f, world(FRONT, f));
            // turning the vault turns left and right with it
            assertEquals(opposite(world(LEFT, f)), world(RIGHT, f));
        }
        assertEquals(EAST, world(FRONT, EAST));
        assertEquals(SOUTH, world(LEFT, EAST), "facing east, its left is south");
        assertEquals(NORTH, world(LEFT, WEST));
        assertEquals(WEST, world(LEFT, SOUTH));
        assertEquals(NORTH, facing(UP), "a vertical facing counts as north");
    }

    @Test
    void sidesFollowTheVaultWhenItIsTurned() {
        int[] rel = {VaultLogic.EXTRACT, VaultLogic.OFF, VaultLogic.INSERT, VaultLogic.BOTH, VaultLogic.INSERT, VaultLogic.OFF};
        for (int f = NORTH; f <= EAST; f++)
            for (int r = 0; r < COUNT; r++) {
                int w = world(r, f);
                assertEquals(rel[r], rel[relative(w, f)]);
            }
    }

    @Test
    void defaultsByScope() {
        for (int m : defaults(VaultKey.Scope.PUBLIC)) assertEquals(VaultLogic.BOTH, m);
        for (int m : defaults(VaultKey.Scope.TEAM)) assertEquals(VaultLogic.INSERT, m);
        for (int m : defaults(VaultKey.Scope.PERSONAL)) assertEquals(VaultLogic.INSERT, m);
        assertEquals(COUNT, defaults(VaultKey.Scope.PUBLIC).length);
    }

    @Test
    void oldSavesMigrateByFacingAndExport() {
        // world order: down, up, north, south, west, east
        int[] old = {VaultLogic.OFF, VaultLogic.BOTH, VaultLogic.EXTRACT, VaultLogic.INSERT, VaultLogic.BOTH, VaultLogic.EXTRACT};
        int[] on = migrate(old, true, EAST);
        assertEquals(VaultLogic.EXTRACT, on[FRONT], "front = east");
        assertEquals(VaultLogic.BOTH, on[BACK], "back = west");
        assertEquals(VaultLogic.INSERT, on[LEFT], "left = south");
        assertEquals(VaultLogic.EXTRACT, on[RIGHT], "right = north");
        assertEquals(VaultLogic.BOTH, on[TOP]);
        assertEquals(VaultLogic.OFF, on[BOTTOM]);
        int[] off = migrate(old, false, EAST);
        assertArrayEquals(new int[]{VaultLogic.OFF, VaultLogic.INSERT, VaultLogic.INSERT, VaultLogic.OFF, VaultLogic.INSERT, VaultLogic.OFF}, off);
        for (int m : off) assertFalse(VaultLogic.mayExtract(m), "export off: no side gives output after migration");
        // a short or missing array counts as the old default (Both) before export is applied
        for (int m : migrate(new int[0], false, NORTH)) assertEquals(VaultLogic.INSERT, m);
        for (int m : migrate(null, true, NORTH)) assertEquals(VaultLogic.BOTH, m);
    }

    @Test
    void cleanAndHidden() {
        assertArrayEquals(new int[]{1, 2, 0, 0, 0, 0}, clean(new int[]{1, 2, 9}));
        assertTrue(hidden(BACK) && hidden(LEFT) && hidden(BOTTOM));
        assertFalse(hidden(FRONT) || hidden(RIGHT) || hidden(TOP));
        assertEquals(COUNT, NAMES.length);
    }
}
