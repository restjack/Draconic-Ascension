package dev.restjack.draconicascension.shield;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #500: the Shield Gauntlet's numbers, mode and drain, the no-stacking pick and the sphere's edge. */
class ShieldMathTest {
    static final ShieldMath.Tuning U = ShieldMath.Tuning.DEFAULT;
    /** #602: the tier numbers (0 is Drake now). */
    static final int W = ShieldMath.WYVERN, D = ShieldMath.DRACONIC, C = ShieldMath.CHAOTIC;

    @Test
    void defaultsAsDecided() {
        assertArrayEquals(new int[]{2, 3, 5, 8}, U.radius());
        assertEquals(4, ShieldMath.TIERS);
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            assertTrue(U.activeDrain()[t] >= 10 * U.standbyDrain()[t], "active drain is much bigger than standby");
            assertTrue(ShieldMath.capacity(U, t) / U.activeDrain()[t] >= 20 * 60, "a full gauntlet lasts at least a minute active");
            if (t > 0) assertTrue(ShieldMath.radius(U, t) > ShieldMath.radius(U, t - 1), "bigger each tier");
        }
        assertEquals(80, U.activeTicks());
        assertFalse(U.pvp(), "PvP off by default");
        assertEquals(0, ShieldMath.look(ShieldMath.DRAKE), "Drake is DA colour 0");
        assertEquals(1, ShieldMath.look(W), "Wyvern is DA colour 1");
        assertEquals(3, ShieldMath.look(C), "Chaotic is DA colour 3");
    }

    @Test
    void standbyThenActiveThenStandby() {
        long full = ShieldMath.capacity(U, W);
        ShieldMath.Step s = ShieldMath.step(U, W, full, 100, Long.MIN_VALUE);
        assertEquals(ShieldMath.Mode.STANDBY, s.mode());
        assertEquals(U.standbyDrain()[W], s.cost());
        long until = ShieldMath.activeUntil(U, 100);
        assertEquals(180, until);
        s = ShieldMath.step(U, W, full, 179, until);
        assertEquals(ShieldMath.Mode.ACTIVE, s.mode());
        assertEquals(U.activeDrain()[W], s.cost());
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, W, full, 180, until).mode(), "back to standby after the active time");
    }

    @Test
    void noEnergyNoShield() {
        assertEquals(new ShieldMath.Step(ShieldMath.Mode.OFF, 0), ShieldMath.step(U, W, 0, 0, Long.MIN_VALUE));
        long standby = U.standbyDrain()[D];
        assertEquals(ShieldMath.Mode.OFF, ShieldMath.step(U, D, standby - 1, 0, Long.MIN_VALUE).mode(), "one short of a tick");
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, D, standby, 0, Long.MIN_VALUE).mode());
        // active with only standby energy left: off, not a quiet standby
        assertEquals(ShieldMath.Mode.OFF, ShieldMath.step(U, D, standby, 0, 50).mode());
    }

    @Test
    void chargerRate() {
        long cap = ShieldMath.capacity(U, W), rate = ShieldMath.receiveRate(cap);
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

    /**
     * #602: the settings screen's Reflect switch is usable (ShieldScreen.reflectAllowed is canReflect) on Draconic and up,
     * and greyed on Drake and Wyvern, whose tooltip names the lowest tier that can.
     */
    @Test
    void reflectSwitchActiveFromDraconic() {
        assertFalse(ShieldMath.canReflect(K, ShieldMath.DRAKE), "Drake: greyed");
        assertFalse(ShieldMath.canReflect(K, ShieldMath.WYVERN), "Wyvern: greyed");
        assertTrue(ShieldMath.canReflect(K, ShieldMath.DRACONIC), "Draconic: usable");
        assertEquals(ShieldMath.DRACONIC, ShieldMath.lowestReflectTier(K), "the tooltip names Draconic by default");
    }

    @Test
    void combatDefaults() {
        assertFalse(ShieldMath.canReflect(K, ShieldMath.WYVERN), "reflect is a Draconic upgrade");
        assertTrue(ShieldMath.canReflect(K, ShieldMath.DRACONIC));
        assertTrue(ShieldMath.canReflect(K, ShieldMath.CHAOTIC));
        ShieldMath.Combat off = new ShieldMath.Combat(false, K.reflectCost(), K.pulseCost(), K.pulseCooldown(), K.pulseOnHit(), K.maxHits(),
                K.hitWindow(), K.heavyHit(), K.breakTicks(), K.lowPowerPercent(), K.friendsTeam(), K.friendsPets());
        assertFalse(ShieldMath.canReflect(off, ShieldMath.CHAOTIC), "the server turned it off");
        assertEquals(-1, ShieldMath.lowestReflectTier(off), "no tier reflects when the server turned it off");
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
        long full = ShieldMath.capacity(U, W);
        assertEquals(new ShieldMath.Step(ShieldMath.Mode.OFF, 0), ShieldMath.step(U, W, full, 100, 200, 150), "broken until 150");
        assertEquals(ShieldMath.Mode.ACTIVE, ShieldMath.step(U, W, full, 150, 200, 150).mode(), "back at 150");
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, W, full, 300, 200, Long.MIN_VALUE).mode());
        assertEquals(1_000 + K.breakTicks()[D], ShieldMath.brokenUntil(K, D, 1_000));
    }

    @Test
    void overload() {
        ShieldMath.Hits h = ShieldMath.Hits.NONE;
        for (int i = 0; i < K.maxHits()[W]; i++) h = h.add(10, K.hitWindow());
        assertEquals(K.maxHits()[W], h.count());
        assertFalse(ShieldMath.overloaded(K, W, h, 0), "as many hits as it takes: holds");
        assertTrue(ShieldMath.overloaded(K, W, h.add(10, K.hitWindow()), 0), "one more breaks it");
        assertEquals(1, h.add(10 + K.hitWindow(), K.hitWindow()).count(), "a hit after the window starts a new count");
        assertTrue(ShieldMath.overloaded(K, W, ShieldMath.Hits.NONE.add(0, 40), K.heavyHit()[W]), "one heavy hit");
        assertFalse(ShieldMath.overloaded(K, C, ShieldMath.Hits.NONE.add(0, 40), K.heavyHit()[W]), "not heavy for a Chaotic one");
        ShieldMath.Combat never = new ShieldMath.Combat(true, K.reflectCost(), K.pulseCost(), K.pulseCooldown(), K.pulseOnHit(), K.maxHits(),
                K.hitWindow(), new float[]{0, 0, 0, 0}, K.breakTicks(), K.lowPowerPercent(), true, true);
        assertFalse(ShieldMath.overloaded(never, W, ShieldMath.Hits.NONE.add(0, 40), 1_000), "heavy hit 0: never");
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

    // ------------------------------------------------------------------ step 3

    static final ShieldMath.Utility X = ShieldMath.Utility.DEFAULT;

    @Test
    void step3Defaults() {
        assertEquals(32, X.plantRange());
        assertEquals(150, X.plantedDrainPercent());
        assertTrue(X.fallCover() && X.fireCover() && X.armorTopUp());
        assertEquals(100, X.fireTicks(), "5 s of lava a contact");
        assertEquals(25, X.armorReserve());
    }

    @Test
    void plantedDrainIsHalfAgain() {
        assertEquals(30, ShieldMath.plantedDrain(X, 20));
        assertEquals(2, ShieldMath.plantedDrain(X, 1), "rounded up");
        assertEquals(0, ShieldMath.plantedDrain(X, 0));
        long full = ShieldMath.capacity(U, W);
        ShieldMath.Step s = ShieldMath.step(U, W, full, 100, Long.MIN_VALUE, Long.MIN_VALUE, X);
        assertEquals(ShieldMath.Mode.STANDBY, s.mode());
        assertEquals(30, s.cost(), "Wyvern standby 20 x 150%");
        assertEquals(ShieldMath.Mode.OFF, ShieldMath.step(U, W, 25, 100, Long.MIN_VALUE, Long.MIN_VALUE, X).mode(), "25 is enough unplanted, not planted");
        assertEquals(ShieldMath.Mode.STANDBY, ShieldMath.step(U, W, 25, 100, Long.MIN_VALUE, Long.MIN_VALUE, null).mode());
    }

    @Test
    void fallTakesWhatItCanPayFor() {
        assertEquals(10F, ShieldMath.fallCovered(10, 1_000_000, 20_000));
        assertEquals(2.5F, ShieldMath.fallCovered(10, 50_000, 20_000), 1e-6);
        assertEquals(0F, ShieldMath.fallCovered(10, 0, 20_000));
        assertEquals(10F, ShieldMath.fallCovered(10, 0, 0), "free when the cost is 0");
        assertEquals(50_000, ShieldMath.fallCost(2.5F, 20_000));
        assertEquals(0, ShieldMath.fallCost(0, 20_000));
    }

    @Test
    void fireWindowAndReset() {
        long start = ShieldMath.fireStart(100, -1000, -1000);
        assertEquals(100, start, "a first touch starts a contact");
        assertTrue(ShieldMath.fireCovered(X, 199, start));
        assertFalse(ShieldMath.fireCovered(X, 200, start), "after fireCoverSeconds it runs out");
        assertEquals(100, ShieldMath.fireStart(150, 149, start), "still the same contact");
        assertEquals(100, ShieldMath.fireStart(209, 149, start), "60 ticks out is not enough");
        assertEquals(210, ShieldMath.fireStart(210, 149, start), "more than 60 ticks out: a new contact");
        assertFalse(ShieldMath.fireCovered(new ShieldMath.Utility(32, 150, true, 1, false, 1, 100, true, 25), 100, 100), "fireCover off");
    }

    @Test
    void armorKeepsItsReserve() {
        assertEquals(1_000, ShieldMath.armorTake(X, 5_000, 1_000, 1_000_000, 1_000_000), "at most the rate");
        assertEquals(500, ShieldMath.armorTake(X, 500, 1_000, 1_000_000, 1_000_000), "at most the room");
        assertEquals(100, ShieldMath.armorTake(X, 5_000, 1_000, 250_100, 1_000_000), "never under 25%");
        assertEquals(0, ShieldMath.armorTake(X, 5_000, 1_000, 250_000, 1_000_000));
        assertEquals(0, ShieldMath.armorTake(new ShieldMath.Utility(32, 150, true, 1, true, 1, 100, false, 25), 5_000, 1_000, 1_000_000, 1_000_000), "off");
    }

    @Test
    void domeLookScalesAlpha() {
        assertEquals(0x48, ShieldMath.DomeLook.NORMAL.alpha(0x48));
        assertTrue(ShieldMath.DomeLook.FAINT.alpha(0x48) < 0x48 && ShieldMath.DomeLook.FAINT.alpha(0x48) > 0);
        assertEquals(0, ShieldMath.DomeLook.HIDDEN.alpha(0x48));
    }

    /** #506: the size picked is kept between 1 and the tier's radius; 0 is the full size. */
    @Test
    void sizeStaysInTheTier() {
        assertEquals(5, ShieldMath.radius(U, D, 0), "0: full size");
        assertEquals(3, ShieldMath.radius(U, D, 3));
        assertEquals(5, ShieldMath.radius(U, D, 99), "never above the tier's radius");
        assertEquals(5, ShieldMath.radius(U, D, -4));
    }

    /** #506: a smaller shield drains (size / full)^2 of the drain, rounded up, at least 1; never more than the full drain. */
    @Test
    void smallerDrainsLess() {
        assertEquals(25, ShieldMath.radiusDrain(100, 5, 10), "half the size: a quarter");
        assertEquals(100, ShieldMath.radiusDrain(100, 10, 10));
        assertEquals(100, ShieldMath.radiusDrain(100, 12, 10), "never more");
        assertEquals(1, ShieldMath.radiusDrain(20, 1, 8), "20 / 64 rounds up to 1");
        assertEquals(0, ShieldMath.radiusDrain(0, 1, 8));
        ShieldMath.Step full = ShieldMath.step(U, C, 1_000_000, 0, Long.MIN_VALUE, Long.MIN_VALUE, null);
        ShieldMath.Step half = ShieldMath.step(U, C, 1_000_000, 0, Long.MIN_VALUE, Long.MIN_VALUE, null, 4);
        assertEquals(80, full.cost());
        assertEquals(20, half.cost(), "radius 4 of 8: a quarter of 80");
    }

    /** #506: edge damage numbers, its cooldown, and the fainter of two dome looks. */
    @Test
    void edgeAndLook() {
        ShieldMath.Edge e = ShieldMath.Edge.DEFAULT;
        assertTrue(e.on());
        for (int t = 1; t < ShieldMath.TIERS; t++) assertTrue(ShieldMath.edgeDamage(e, t) >= ShieldMath.edgeDamage(e, t - 1), "no less each tier");
        assertTrue(ShieldMath.edgeDamage(e, C) <= 4, "only a little damage");
        assertFalse(ShieldMath.edgeReady(e, 10, 0));
        assertTrue(ShieldMath.edgeReady(e, 20, 0));
        assertEquals(ShieldMath.DomeLook.FAINT, ShieldMath.DomeLook.NORMAL.fainter(ShieldMath.DomeLook.FAINT));
        assertEquals(ShieldMath.DomeLook.HIDDEN, ShieldMath.DomeLook.HIDDEN.fainter(ShieldMath.DomeLook.NORMAL));
        assertEquals(ShieldMath.DomeLook.NORMAL, ShieldMath.DomeLook.of(7));
    }

    /** #509: blast cost and overload, the planted dome's end and cooldown. */
    @Test
    void deflectNumbers() {
        ShieldMath.Deflect d = ShieldMath.Deflect.DEFAULT;
        assertEquals(100_000, ShieldMath.blastCost(d, W, 4F), "TNT on a Wyvern gauntlet: 4 x 25,000");
        assertEquals(75_000, ShieldMath.blastCost(d, W, 3F), "a creeper");
        assertEquals(0, ShieldMath.blastCost(d, W, 0F));
        assertFalse(ShieldMath.blastOverloads(d, W, 6F), "a charged creeper: just held by a Wyvern gauntlet");
        assertTrue(ShieldMath.blastOverloads(d, W, 7F), "a wither spawning: too much");
        assertFalse(ShieldMath.blastOverloads(d, C, 7F), "the Chaotic one holds it");
        ShieldMath.Deflect never = new ShieldMath.Deflect(true, new long[]{1, 1, 1, 1}, new float[]{0, 0, 0, 0}, true, true, true, false, new int[]{0, 0, 0, 0}, 0);
        assertFalse(ShieldMath.blastOverloads(never, W, 1000F), "0: never");
        assertEquals(1_600, ShieldMath.plantedUntil(d, D, 1_000), "30 s");
        assertEquals(Long.MAX_VALUE, ShieldMath.plantedUntil(never, D, 1_000), "0: no limit");
        assertEquals(200, ShieldMath.plantWait(d, 1_000, 1_000));
        assertEquals(50, ShieldMath.plantWait(d, 1_150, 1_000));
        assertEquals(0, ShieldMath.plantWait(d, 1_200, 1_000));
        assertEquals(0, ShieldMath.plantWait(never, 1_000, 1_000));
    }

    /** #509: a blast's effect is held when it and the blast's middle are on different sides of the edge. */
    @Test
    void otherSide() {
        assertTrue(ShieldMath.otherSide(1, 0, 0, 5, 0, 0, 0, 0, 0, 3), "inside, blast outside");
        assertTrue(ShieldMath.otherSide(5, 0, 0, 1, 0, 0, 0, 0, 0, 3), "outside, blast inside");
        assertFalse(ShieldMath.otherSide(1, 0, 0, -1, 0, 0, 0, 0, 0, 3), "both inside");
        assertFalse(ShieldMath.otherSide(5, 0, 0, 9, 0, 0, 0, 0, 0, 3), "both outside");
    }

    /** #509: a trapped thing is moved back to the margin inside the edge: sideways at its height, else toward the middle. */
    @Test
    void pushIn() {
        double[] d = ShieldMath.pushIn(4, 0, 0, 0, 0, 0, 3, 0.5);
        assertEquals(-1.5, d[0], 1e-9);
        assertEquals(0, d[1], 1e-9);
        assertArrayEquals(new double[]{0, 0, 0}, ShieldMath.pushIn(2, 0, 0, 0, 0, 0, 3, 0.5), "already in");
        d = ShieldMath.pushIn(0, 4, 0, 0, 0, 0, 3, 0.5);
        assertEquals(0, d[0], 1e-9);
        assertEquals(-1.5, d[1], 1e-9, "straight above: down toward the middle");
        d = ShieldMath.pushIn(3, 1, 4, 0, 0, 0, 3, 0.5);
        double x = 3 + d[0], y = 1 + d[1], z = 4 + d[2];
        assertEquals(0, d[1], 1e-9, "sideways");
        assertEquals(2.5, Math.sqrt(x * x + y * y + z * z), 1e-9, "to 0.5 inside the edge");
    }

    /**
     * #602: the Drake gauntlet below Wyvern: radius 2, 500k charge, half of Wyvern's drains, costs and hit limits, 2 s
     * longer broken, holds a creeper (3) but not TNT (4), and a planted dome of 15 s (not 0, which means "until picked up").
     */
    @Test
    void drakeNumbers() {
        int k = ShieldMath.DRAKE;
        assertEquals(0, k);
        assertEquals("drake", ShieldMath.TIER_NAMES[k]);
        assertEquals(2, ShieldMath.radius(U, k));
        assertEquals(500_000, ShieldMath.capacity(U, k));
        assertEquals(10, ShieldMath.drain(U, k, ShieldMath.Mode.STANDBY));
        assertEquals(400, ShieldMath.drain(U, k, ShieldMath.Mode.ACTIVE));
        assertEquals(ShieldMath.capacity(U, W) / 4, ShieldMath.capacity(U, k), "a quarter of Wyvern's charge");
        assertEquals(U.standbyDrain()[W] / 2, U.standbyDrain()[k], "half of Wyvern's standby drain");
        assertEquals(25_000, K.pulseCost()[k]);
        assertEquals(K.pulseCost()[W] / 2, K.pulseCost()[k]);
        assertEquals(5, K.maxHits()[k]);
        assertEquals(K.maxHits()[W] / 2, K.maxHits()[k]);
        assertEquals(6F, K.heavyHit()[k]);
        assertEquals(240, K.breakTicks()[k], "12 s broken");
        assertFalse(ShieldMath.canReflect(K, k), "no reflect");
        ShieldMath.Edge e = ShieldMath.Edge.DEFAULT;
        assertEquals(0.5F, ShieldMath.edgeDamage(e, k));
        assertEquals(2_500, ShieldMath.edgeCost(e, k));
        ShieldMath.Deflect d = ShieldMath.Deflect.DEFAULT;
        assertEquals(37_500, ShieldMath.blastCost(d, k, 3F), "a creeper: 3 x 12,500");
        assertFalse(ShieldMath.blastOverloads(d, k, 3F), "holds a creeper");
        assertTrue(ShieldMath.blastOverloads(d, k, 4F), "TNT breaks it");
        assertFalse(ShieldMath.blastOverloads(d, W, 4F), "Wyvern still holds TNT");
        assertEquals(300, d.plantTicks()[k], "15 s planted");
        assertEquals(1_300, ShieldMath.plantedUntil(d, k, 1_000), "a real time limit, not \"until picked up\"");
        long standbyMinutes = ShieldMath.capacity(U, k) / U.standbyDrain()[k] / 20 / 60;
        assertTrue(standbyMinutes >= 40, "about 40 minutes on standby");
        assertTrue(ShieldMath.capacity(U, k) / U.activeDrain()[k] >= 20 * 60, "about a minute active");
    }

    /** #602: the old gauntlets keep their numbers after the Drake one came in below them. */
    @Test
    void oldTiersKeepTheirNumbers() {
        assertEquals(3, ShieldMath.radius(U, W));
        assertEquals(5, ShieldMath.radius(U, D));
        assertEquals(8, ShieldMath.radius(U, C));
        assertEquals(2_000_000, ShieldMath.capacity(U, W));
        assertEquals(32_000_000, ShieldMath.capacity(U, C));
        assertEquals(10, K.maxHits()[W]);
        assertEquals(200, K.breakTicks()[W]);
        assertEquals(25_000, K.reflectCost()[D]);
        assertEquals(40_000, K.reflectCost()[C]);
        assertEquals(6F, ShieldMath.Deflect.DEFAULT.maxBlast()[W]);
        assertEquals(600, ShieldMath.Deflect.DEFAULT.plantTicks()[W]);
        assertEquals(List.of("drake", "wyvern", "draconic", "chaotic"), List.of(ShieldMath.TIER_NAMES), "config sections stay by name");
    }
}
