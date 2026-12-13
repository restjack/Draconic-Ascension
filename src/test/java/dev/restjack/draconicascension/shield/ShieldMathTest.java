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

    // ------------------------------------------------------------------ step 2

    static final ShieldMath.Combat K = ShieldMath.Combat.DEFAULT;

    @Test
    void combatDefaults() {
        assertFalse(ShieldMath.canReflect(K, ShieldMath.WYVERN), "reflect is a Draconic upgrade");
        assertTrue(ShieldMath.canReflect(K, ShieldMath.DRACONIC));
        assertTrue(ShieldMath.canReflect(K, ShieldMath.CHAOTIC));
        ShieldMath.Combat off = new ShieldMath.Combat(false, K.reflectCost(), K.pulseCost(), K.pulseCooldown(), K.pulseOnHit(), K.maxHits(),
                K.hitWindow(), K.heavyHit(), K.breakTicks(), K.lowPowerPercent(), K.friendsTeam(), K.friendsPets());
        assertFalse(ShieldMath.canReflect(off, ShieldMath.CHAOTIC), "the server turned it off");
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            assertTrue(K.pulseCost()[t] * 10 <= ShieldMath.capacity(U, t), "at least ten pulses in a full gauntlet");
            if (t > 0) {
                assertTrue(K.maxHits()[t] > K.maxHits()[t - 1], "higher tiers take more hits");
                assertTrue(K.breakTicks()[t] < K.breakTicks()[t - 1], "and come back sooner");
            }
        }
        assertTrue(K.friendsTeam() && K.friendsPets(), "friends pass by default");
    }

    @Test
    void brokenIsOffAndFree() {
        long full = ShieldMath.capacity(U, 0);
        assertEquals(new ShieldMath.Step(ShieldMath.Mode.OFF, 0), ShieldMath.step(U, 0, full, 100, 200, 150), "broken until 150");
        assertEquals(ShieldMath.Mode.ACTIVE, ShieldMath.step(U, 0, full, 150, 200, 150).mode(), "back at 150");
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, 0, full, 300, 200, Long.MIN_VALUE).mode());
        assertEquals(1_000 + K.breakTicks()[1], ShieldMath.brokenUntil(K, 1, 1_000));
    }

    @Test
    void overload() {
        ShieldMath.Hits h = ShieldMath.Hits.NONE;
        for (int i = 0; i < K.maxHits()[0]; i++) h = h.add(10, K.hitWindow());
        assertEquals(K.maxHits()[0], h.count());
        assertFalse(ShieldMath.overloaded(K, 0, h, 0), "as many hits as it takes: holds");
        assertTrue(ShieldMath.overloaded(K, 0, h.add(10, K.hitWindow()), 0), "one more breaks it");
        assertEquals(1, h.add(10 + K.hitWindow(), K.hitWindow()).count(), "a hit after the window starts a new count");
        assertTrue(ShieldMath.overloaded(K, 0, ShieldMath.Hits.NONE.add(0, 40), K.heavyHit()[0]), "one heavy hit");
        assertFalse(ShieldMath.overloaded(K, 2, ShieldMath.Hits.NONE.add(0, 40), K.heavyHit()[0]), "not heavy for a Chaotic one");
        ShieldMath.Combat never = new ShieldMath.Combat(true, K.reflectCost(), K.pulseCost(), K.pulseCooldown(), K.pulseOnHit(), K.maxHits(),
                K.hitWindow(), new float[]{0, 0, 0}, K.breakTicks(), K.lowPowerPercent(), true, true);
        assertFalse(ShieldMath.overloaded(never, 0, ShieldMath.Hits.NONE.add(0, 40), 1_000), "heavy hit 0: never");
    }

    @Test
    void pulseAndLowPower() {
        assertTrue(ShieldMath.pulseReady(K, 100, 100 - K.pulseCooldown()));
        assertFalse(ShieldMath.pulseReady(K, 100, 101 - K.pulseCooldown()));
        assertEquals(20, ShieldMath.pulseWait(K, 100, 120 - K.pulseCooldown()));
        assertEquals(0, ShieldMath.pulseWait(K, 100, 0));
        assertTrue(ShieldMath.lowPower(99, 1_000, 10));
        assertFalse(ShieldMath.lowPower(100, 1_000, 10));
        assertFalse(ShieldMath.lowPower(0, 1_000, 0), "0 percent: never");
        assertTrue(ShieldMath.lowPower(0, 32_000_000_000L, 10), "no overflow");
    }

    @Test
    void aimAndOutward() {
        double[] v = ShieldMath.aim(0, 0, 0, 10, 0, 0, 2, 0);
        assertArrayEquals(new double[]{2, 0, 0}, v, 1e-9, "straight at it, at the speed");
        double[] g = ShieldMath.aim(0, 0, 0, 10, 0, 0, 2, 0.05);
        assertTrue(g[1] > 0, "aimed higher for gravity");
        assertEquals(2, Math.sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2]), 1e-9, "same speed");
        assertArrayEquals(new double[]{0, 0, 0}, ShieldMath.aim(1, 1, 1, 1, 1, 1, 2, 0), 1e-9);
        assertArrayEquals(new double[]{0, -1}, ShieldMath.outward(5, 2, 5, 7), 1e-9);
        assertArrayEquals(new double[]{1, 0}, ShieldMath.outward(5, 7, 5, 7), 1e-9, "straight above: +x");
    }
}
