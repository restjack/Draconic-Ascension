package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #521: the Swarm look's maths ({@link QuarrySwarm}). */
class QuarrySwarmTest {
    @Test
    void curveRunsFromEndToEndOverTheTop() {
        double[] a = {0, 70, 0}, b = {16, 60, 0};
        assertArrayEquals(a, QuarrySwarm.curve(a, b, 0), 1e-9);
        assertArrayEquals(b, QuarrySwarm.curve(a, b, 1), 1e-9);
        double[] mid = QuarrySwarm.curve(a, b, 0.5);
        assertEquals(8, mid[0], 1e-9);
        assertTrue(mid[1] > 70, "it arcs over both ends: " + mid[1]);
        assertArrayEquals(b, QuarrySwarm.curve(a, b, 3), 1e-9, "clamped");
    }

    @Test
    void flightTakesFlyTicksAndStops() {
        float out = 0;
        for (int i = 0; i < QuarrySwarm.FLY_TICKS; i++) out = QuarrySwarm.fly(out, true);
        assertEquals(1F, out, 1e-4);
        assertEquals(1F, QuarrySwarm.fly(out, true));
        for (int i = 0; i < QuarrySwarm.FLY_TICKS; i++) out = QuarrySwarm.fly(out, false);
        assertEquals(0F, out, 1e-4);
        assertEquals(0F, QuarrySwarm.fly(0, false));
    }

    @Test
    void crystalShrinksWithShardsOutAndPulses() {
        double home = QuarrySwarm.crystalSize(0, true, 0), two = QuarrySwarm.crystalSize(0, true, 2);
        assertEquals(QuarrySwarm.CRYSTAL_SIZE, home, 1e-9);
        assertTrue(two < home && two > home * 0.7, "a little smaller with two clusters out");
        double lo = Double.MAX_VALUE, hi = 0;
        for (int t = 0; t < 100; t++) {
            lo = Math.min(lo, QuarrySwarm.crystalSize(t, true, 0));
            hi = Math.max(hi, QuarrySwarm.crystalSize(t, true, 0));
        }
        assertTrue(hi - lo > 0.1, "it pulses");
    }

    @Test
    void ratesAndColoursFollowTheState() {
        assertTrue(QuarrySwarm.spinRate(true, false) > QuarrySwarm.spinRate(false, false), "faster while mining");
        assertTrue(QuarrySwarm.spinRate(true, true) < QuarrySwarm.spinRate(true, false), "slower on low power");
        assertTrue(QuarrySwarm.orbitRate(true) < QuarrySwarm.orbitRate(false), "shards slow on low power");
        assertEquals(QuarryFrame.PURPLE, QuarrySwarm.rgb(false, false));
        assertEquals(QuarryFrame.ORANGE, QuarrySwarm.rgb(false, true));
        assertEquals(QuarryFrame.GREEN, QuarrySwarm.rgb(true, true));
        assertEquals(2 * Math.PI / 3, QuarrySwarm.shardAngle(0, 1) - QuarrySwarm.shardAngle(0, 0), 1e-9);
        int shown = 0;
        for (long t = 0; t < 100; t++) {
            assertTrue(QuarrySwarm.sparkShows(t, false));
            if (QuarrySwarm.sparkShows(t, true)) shown++;
        }
        assertTrue(shown > 20 && shown < 80, "low power: the sparks flicker (" + shown + " of 100)");
    }
}
