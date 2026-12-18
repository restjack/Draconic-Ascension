package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #592: what each Quarry animation look draws ({@link QuarryLookCost}): Light clearly cheaper than Full, Off the cheapest. */
class QuarryLookCostTest {
    private static final QuarryFrame.Look FULL = QuarryFrame.Look.FULL, LIGHT = QuarryFrame.Look.LIGHT, OFF = QuarryFrame.Look.OFF;

    @Test
    void fullIsUnchanged() {
        // #591's count for one mining quarry with 3 heads: crystal 9, frame 8, shards 9, rays 9, arcs 24
        assertEquals(59, QuarryLookCost.beams(FULL, 3));
        assertEquals(QuarrySwarm.SHARDS, QuarryLookCost.shardsPerHead(FULL));
        assertEquals(QuarrySwarm.SHARDS, QuarryLookCost.raysPerHead(FULL));
        assertEquals(0, QuarryLookCost.lasersPerHead(FULL));
        assertEquals(8, QuarryLookCost.frameBeams(FULL));
        assertEquals(QuarryLookCost.VANILLA_BREAK, QuarryLookCost.breakParticles(FULL), "the game's own break effect");
    }

    @Test
    void lightIsAboutTwentyBeams() {
        assertEquals(1, QuarryLookCost.shardsPerHead(LIGHT));
        assertEquals(0, QuarryLookCost.raysPerHead(LIGHT));
        assertEquals(1, QuarryLookCost.lasersPerHead(LIGHT));
        assertEquals(4, QuarryLookCost.frameBeams(LIGHT), "edges, no corner beams");
        assertTrue(QuarrySwarm.ARC_LIGHT >= 1 && QuarrySwarm.ARC_LIGHT <= 2);
        int light = QuarryLookCost.beams(LIGHT, 3);
        assertEquals(9 + 4 + 3 * (1 + 1 + QuarrySwarm.ARC_LIGHT), light);
        assertTrue(light <= 25 && light * 2 < QuarryLookCost.beams(FULL, 3), "under half of Full: " + light);
        int p = QuarryLookCost.breakParticles(LIGHT);
        assertTrue(p > 0 && p <= 8, "a few break particles: " + p);
    }

    @Test
    void offIsTheCheapest() {
        assertEquals(3, QuarryLookCost.beams(OFF, 3), "each head's laser");
        assertEquals(0, QuarryLookCost.breakParticles(OFF));
        assertTrue(QuarryLookCost.beams(OFF, 3) < QuarryLookCost.beams(LIGHT, 3));
        assertTrue(QuarryLookCost.breakParticles(OFF) < QuarryLookCost.breakParticles(LIGHT));
        assertEquals(0, QuarryLookCost.beams(OFF, 0));
    }

    @Test
    void arcCapsOnlyAtItsOuterEnds() {
        for (int n : new int[]{1, 2, QuarrySwarm.ARC_FULL}) {
            int starts = 0, ends = 0;
            for (int i = 0; i < n; i++) {
                if (QuarryLookCost.arcCapStart(i, n)) starts++;
                if (QuarryLookCost.arcCapEnd(i, n)) ends++;
            }
            assertEquals(1, starts, "one cap at the crystal, n " + n);
            assertEquals(1, ends, "one cap at the head, n " + n);
            assertTrue(QuarryLookCost.arcCapStart(0, n) && QuarryLookCost.arcCapEnd(n - 1, n));
        }
    }
}
