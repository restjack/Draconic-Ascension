package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #320: the Weave Upgrade Kit takes only the tier just below it, and a tier's limits only grow on the way up. */
class WeaveKitTest {
    @Test
    void kitTakesOnlyTheTierBelow() {
        for (int kit = 1; kit <= 3; kit++)
            for (int have = 0; have <= 3; have++) {
                String want = have == WeaveLogic.CHAOTIC ? "top" : have >= kit ? "already" : have < kit - 1 ? "too_low" : "";
                assertEquals(want, WeaveLogic.kitRefusal(kit, have, false), "kit " + kit + " on tier " + have);
            }
        for (int kit = 1; kit <= 3; kit++) assertEquals("top", WeaveLogic.kitRefusal(kit, WeaveLogic.CHAOTIC, true), "Creative is the top");
    }

    @Test
    void limitsOnlyGrow() {
        WeaveLogic.Tuning u = WeaveLogic.DEFAULT;
        for (int[] row : new int[][]{u.colours(), u.remotes(), u.links(), u.range(), u.remoteRange()})
            for (int t = 1; t < row.length; t++) assertTrue(row[t] >= row[t - 1], "a tier's limit went down at tier " + t);
        int[] reach = u.remoteRange();
        assertEquals(8, reach[0]);
        assertEquals(24, reach[3]);
        for (int t = 1; t < 4; t++) {
            assertTrue(WeaveSides.perMove(false, t, WeaveSides.MAX) >= WeaveSides.perMove(false, t - 1, WeaveSides.MAX), "items per move at " + t);
            assertTrue(WeaveSides.perMove(true, t, WeaveSides.MAX) >= WeaveSides.perMove(true, t - 1, WeaveSides.MAX), "fluid per move at " + t);
        }
    }
}
