package dev.restjack.draconicascension.shield;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #500: the Shield Gauntlet's numbers, mode and drain, the no-stacking pick and the sphere's edge. */
class ShieldMathTest {
    static final ShieldMath.Tuning U = ShieldMath.Tuning.DEFAULT;

    @Test
    void defaultsAsDecided() {
        assertArrayEquals(new int[]{3, 5, 8}, U.radius());
        assertEquals(3, ShieldMath.TIERS);
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            assertTrue(U.activeDrain()[t] >= 10 * U.standbyDrain()[t], "active drain is much bigger than standby");
            assertTrue(ShieldMath.capacity(U, t) / U.activeDrain()[t] >= 20 * 60, "a full gauntlet lasts at least a minute active");
            if (t > 0) assertTrue(ShieldMath.radius(U, t) > ShieldMath.radius(U, t - 1), "bigger each tier");
        }
        assertEquals(80, U.activeTicks());
        assertFalse(U.pvp(), "PvP off by default");
        assertEquals(1, ShieldMath.look(0), "Wyvern is DA colour 1");
        assertEquals(3, ShieldMath.look(2), "Chaotic is DA colour 3");
    }

    @Test
    void standbyThenActiveThenStandby() {
        long full = ShieldMath.capacity(U, 0);
        ShieldMath.Step s = ShieldMath.step(U, 0, full, 100, Long.MIN_VALUE);
        assertEquals(ShieldMath.Mode.STANDBY, s.mode());
        assertEquals(U.standbyDrain()[0], s.cost());
        long until = ShieldMath.activeUntil(U, 100);
        assertEquals(180, until);
        s = ShieldMath.step(U, 0, full, 179, until);
        assertEquals(ShieldMath.Mode.ACTIVE, s.mode());
        assertEquals(U.activeDrain()[0], s.cost());
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, 0, full, 180, until).mode(), "back to standby after the active time");
    }

    @Test
    void noEnergyNoShield() {
        assertEquals(new ShieldMath.Step(ShieldMath.Mode.OFF, 0), ShieldMath.step(U, 0, 0, 0, Long.MIN_VALUE));
        long standby = U.standbyDrain()[1];
        assertEquals(ShieldMath.Mode.OFF, ShieldMath.step(U, 1, standby - 1, 0, Long.MIN_VALUE).mode(), "one short of a tick");
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, 1, standby, 0, Long.MIN_VALUE).mode());
        // active with only standby energy left: off, not a quiet standby
        assertEquals(ShieldMath.Mode.OFF, ShieldMath.step(U, 1, standby, 0, 50).mode());
    }

    @Test
    void chargerRate() {
        long cap = ShieldMath.capacity(U, 0), rate = ShieldMath.receiveRate(cap);
        assertEquals(cap / ShieldMath.FILL_TICKS, rate);
        assertEquals(rate, ShieldMath.receive(0, cap, rate, Long.MAX_VALUE));
        assertEquals(5, ShieldMath.receive(cap - 5, cap, rate, 1000));
        assertEquals(0, ShieldMath.receive(cap, cap, rate, 1000));
    }

    @Test
    void pickTheHighestChargedTier() {
        assertEquals(-1, ShieldMath.pick(List.of()));
        assertEquals(1, ShieldMath.pick(List.of(new ShieldMath.Candidate(0, 10), new ShieldMath.Candidate(2, 10), new ShieldMath.Candidate(1, 10))));
        assertEquals(0, ShieldMath.pick(List.of(new ShieldMath.Candidate(0, 10), new ShieldMath.Candidate(2, 0))), "an empty Chaotic loses to a charged Wyvern");
        assertEquals(0, ShieldMath.pick(List.of(new ShieldMath.Candidate(1, 10), new ShieldMath.Candidate(1, 99))), "a tie: the first (Curios before the off hand)");
        assertEquals(0, ShieldMath.pick(List.of(new ShieldMath.Candidate(1, 0), new ShieldMath.Candidate(2, 0))), "none charged: the first, shown Off");
    }

    @Test
    void insideAndCrossing() {
        assertTrue(ShieldMath.inside(3, 0, 0, 0, 0, 0, 3), "the edge counts");
        assertFalse(ShieldMath.inside(3.01, 0, 0, 0, 0, 0, 3));
        assertTrue(ShieldMath.crosses(5, 0, 0, -3, 0, 0, 0, 0, 0, 3), "lands inside this tick");
        assertTrue(ShieldMath.crosses(10, 0.5, 0, -20, 0, 0, 0, 0, 0, 3), "passes right through in one tick");
        assertFalse(ShieldMath.crosses(10, 0, 0, 3, 0, 0, 0, 0, 0, 3), "moving away");
        assertFalse(ShieldMath.crosses(10, 5, 0, -20, 0, 0, 0, 0, 0, 3), "passes above");
        assertTrue(ShieldMath.crosses(1, 0, 0, 0, 0, 0, 0, 0, 0, 3), "already inside, standing still");
        assertFalse(ShieldMath.crosses(4, 0, 0, 0, 0, 0, 0, 0, 0, 3), "outside, standing still");
    }

    @Test
    void pushOutToTheRing() {
        double[] d = ShieldMath.pushOut(1, 0, 0, 0, 0, 0, 3, 0.5);
        assertEquals(2.5, d[0], 1e-9);
        assertEquals(0, d[1]);
        assertEquals(0, d[2], 1e-9);
        d = ShieldMath.pushOut(0, 0, -2, 0, 0, 0, 3, 0);
        assertEquals(-1, d[2], 1e-9, "sideways, away from the centre");
        // at a height of 2 the ring is sqrt(5) wide
        d = ShieldMath.pushOut(1, 2, 0, 0, 0, 0, 3, 0);
        assertEquals(Math.sqrt(5) - 1, d[0], 1e-9);
        assertArrayEquals(new double[]{0, 0, 0}, ShieldMath.pushOut(4, 0, 0, 0, 0, 0, 3, 0.5), "already out");
        assertArrayEquals(new double[]{0, 0, 0}, ShieldMath.pushOut(0, 4, 0, 0, 0, 0, 3, 0.5), "above the sphere");
        d = ShieldMath.pushOut(0, 0, 0, 0, 0, 0, 3, 0.5);
        assertEquals(3.5, d[0], 1e-9, "dead centre goes +x");
    }

    @Test
    void modeOrdinalsStay() {
        // the dome packet and the item's mode component carry the ordinal
        assertEquals(List.of(ShieldMath.Mode.OFF, ShieldMath.Mode.STANDBY, ShieldMath.Mode.ACTIVE), List.of(ShieldMath.Mode.values()));
        assertEquals(ShieldMath.Mode.OFF, ShieldMath.Mode.of(9));
        assertEquals(ShieldMath.Mode.ACTIVE, ShieldMath.Mode.of(2));
    }
}
