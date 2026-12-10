package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #181: the Creative Weave Relay / I/O read the Chaotic row raised to the config's most; the other rows stay. */
class WeaveCreativeTest {
    private static final WeaveLogic.Tuning U = WeaveLogic.DEFAULT;

    @Test
    void chaoticRowRaisedOthersKept() {
        WeaveLogic.Tuning c = WeaveLogic.creative(U);
        assertEquals(WeaveLogic.CREATIVE_LINKS, c.links()[WeaveLogic.CHAOTIC]);
        assertEquals(WeaveLogic.CREATIVE_RANGE, c.range()[WeaveLogic.CHAOTIC]);
        assertEquals(WeaveLogic.CREATIVE_THREADS, c.remotes()[WeaveLogic.CHAOTIC]);
        assertEquals(WeaveLogic.CREATIVE_THREAD_RANGE, c.remoteRange()[WeaveLogic.CHAOTIC]);
        assertEquals(WeaveLogic.CREATIVE_COLOURS, c.colours()[WeaveLogic.CHAOTIC]);
        for (int t = WeaveLogic.DRAKE; t < WeaveLogic.CHAOTIC; t++) {
            assertEquals(U.links()[t], c.links()[t]);
            assertEquals(U.range()[t], c.range()[t]);
        }
        assertArrayEquals(new int[]{2, 4, 8, 16}, U.links(), "the shared default is not changed");
        assertEquals(U.clockLimit(), c.clockLimit());
        assertEquals(U.threadSpeed(), c.threadSpeed());
    }

    @Test
    void reachesFurtherThanChaotic() {
        double far = 200.0 * 200.0;
        assertFalse(WeaveLogic.linkInRange(U, WeaveLogic.CHAOTIC, WeaveLogic.CHAOTIC, far));
        assertTrue(WeaveLogic.linkInRange(WeaveLogic.creative(U), WeaveLogic.CHAOTIC, WeaveLogic.CHAOTIC, far));
        assertTrue(WeaveLogic.remoteInRange(WeaveLogic.creative(U), WeaveLogic.CHAOTIC, 60.0 * 60.0));
    }

    @Test
    void neverLowersAServerValue() {
        WeaveLogic.Tuning big = new WeaveLogic.Tuning(new int[]{16, 16, 16, 16}, new int[]{32, 32, 32, 32}, new int[]{32, 32, 32, 32},
                new int[]{256, 256, 256, 256}, new int[]{64, 64, 64, 64}, 10);
        WeaveLogic.Tuning c = WeaveLogic.creative(big);
        assertEquals(256, c.range()[WeaveLogic.CHAOTIC]);
        assertEquals(32, c.links()[WeaveLogic.CHAOTIC]);
    }
}
