package dev.restjack.draconicascension.lance;

import dev.restjack.draconicascension.scythe.ScytheMath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #374: the Chaos Lance's numbers per tier, the energy a shot costs, the cooldown, the charge and who the beam hits. */
class LanceMathTest {
    private static final LanceMath.Tuning U = LanceMath.Tuning.DEFAULT;

    @Test
    void numbersPerTierAsPicked() {
        double[] damage = new double[4];
        int[] range = new int[4], pierce = new int[4];
        long[] cost = new long[4], cap = new long[4];
        for (int t = 0; t < 4; t++) {
            damage[t] = LanceMath.damage(U, t);
            range[t] = LanceMath.range(U, t);
            pierce[t] = LanceMath.pierce(U, t);
            cost[t] = LanceMath.cost(U, t, false);
            cap[t] = LanceMath.capacity(U, t);
        }
        assertArrayEquals(new double[]{8, 12, 18, 28}, damage);
        assertArrayEquals(new int[]{16, 24, 32, 48}, range);
        assertArrayEquals(new int[]{1, 2, 3, 4}, pierce);
        assertArrayEquals(new long[]{4_000, 16_000, 64_000, 256_000}, cost);
        assertArrayEquals(new long[]{400_000, 1_600_000, 6_400_000, 25_600_000}, cap);
        assertEquals(20, U.cooldown());
        assertFalse(U.hitPlayers(), "players are spared by default");
    }

    @Test
    void eachTierRaisesDamageRangeAndCost() {
        for (int t = 1; t < 4; t++) {
            assertTrue(LanceMath.damage(U, t) > LanceMath.damage(U, t - 1), "damage " + t);
            assertTrue(LanceMath.range(U, t) > LanceMath.range(U, t - 1), "range " + t);
            assertTrue(LanceMath.cost(U, t, false) > LanceMath.cost(U, t - 1, false), "cost " + t);
            assertTrue(LanceMath.pierce(U, t) >= LanceMath.pierce(U, t - 1), "pierce " + t);
            assertEquals(100, LanceMath.shots(U, t), "a full lance is 100 shots at every tier");
        }
    }

    @Test
    void tiersOutsideTheTableClamp() {
        assertEquals(LanceMath.damage(U, 0), LanceMath.damage(U, -3));
        assertEquals(LanceMath.range(U, 3), LanceMath.range(U, 9));
    }

    @Test
    void oddConfigValuesStaySane() {
        LanceMath.Tuning odd = new LanceMath.Tuning(new double[]{-1, 0, 0, 0}, new int[]{0, 999, 1, 1}, new long[]{-5, 0, 1, 1},
                new long[]{0, 1, 1, 1}, new int[]{0, 0, 1, 1}, 20, false);
        assertEquals(0, LanceMath.damage(odd, 0));
        assertEquals(1, LanceMath.range(odd, 0));
        assertEquals(LanceMath.MAX_RANGE, LanceMath.range(odd, 1));
        assertEquals(0, LanceMath.cost(odd, 0, false));
        assertEquals(1, LanceMath.capacity(odd, 0));
        assertEquals(1, LanceMath.pierce(odd, 0), "a shot always may hit one");
        assertEquals(Long.MAX_VALUE, LanceMath.shots(odd, 1), "free shots never run out");
    }

    @Test
    void energyCostAndSpending() {
        long cost = LanceMath.cost(U, 2, false);
        assertEquals(0, LanceMath.cost(U, 2, true), "creative mode is free");
        assertEquals(-1, LanceMath.afterShot(cost - 1, cost), "one short: no shot");
        assertEquals(0, LanceMath.afterShot(cost, cost), "exactly one shot");
        assertEquals(5, LanceMath.afterShot(cost + 5, cost));
        assertEquals(7, LanceMath.afterShot(7, 0), "a free shot takes nothing");
    }

    @Test
    void charging() {
        long cap = LanceMath.capacity(U, 0), rate = LanceMath.receiveRate(cap);
        assertEquals(cap / LanceMath.FILL_TICKS, rate, "full in 5 seconds");
        assertEquals(1, LanceMath.receiveRate(5), "never a zero rate");
        assertEquals(rate, LanceMath.receive(0, cap, rate, Long.MAX_VALUE), "capped by the rate");
        assertEquals(10, LanceMath.receive(0, cap, rate, 10), "takes what is offered");
        assertEquals(3, LanceMath.receive(cap - 3, cap, rate, 1_000), "up to full");
        assertEquals(0, LanceMath.receive(cap, cap, rate, 1_000), "nothing when full");
        assertEquals(0, LanceMath.receive(cap + 9, cap, rate, 1_000), "never negative over a lowered capacity");
    }

    @Test
    void cooldown() {
        int cd = U.cooldown();
        assertFalse(LanceMath.coolingDown(100, Long.MIN_VALUE, cd), "never fired");
        assertTrue(LanceMath.coolingDown(100, 100, cd), "same tick");
        assertTrue(LanceMath.coolingDown(100 + cd - 1, 100, cd), "one tick short");
        assertFalse(LanceMath.coolingDown(100 + cd, 100, cd), "ready after the cooldown");
        assertFalse(LanceMath.coolingDown(50, 100, cd), "a clock that went back is free");
        assertEquals(cd, LanceMath.ticksLeft(100, 100, cd));
        assertEquals(1, LanceMath.ticksLeft(100 + cd - 1, 100, cd));
        assertEquals(0, LanceMath.ticksLeft(100 + cd, 100, cd));
    }

    // ------------------------------------------------------------------ who it hits

    private static ScytheMath.Target mob() {
        return new ScytheMath.Target(false, false, false, false, false, false, false, false, false, false, false);
    }

    private static ScytheMath.Target with(String what) {
        return new ScytheMath.Target(what.equals("self"), false, what.equals("ally"), what.equals("ridden"), what.equals("gone"),
                what.equals("stand"), what.startsWith("player"), what.equals("player_pvp"), what.equals("pet"), what.equals("villager"),
                what.equals("named"));
    }

    @Test
    void neverSelfAlliesMountsStandsOrTheDead() {
        for (String w : List.of("self", "ally", "ridden", "gone", "stand")) {
            assertFalse(LanceMath.mayHit(with(w), true, true), w + " aimed");
            assertFalse(LanceMath.mayHit(with(w), false, true), w + " further on");
        }
    }

    @Test
    void playersOnlyWhenAllowedAndPvp() {
        assertFalse(LanceMath.mayHit(with("player_pvp"), true, false), "spared by default");
        assertTrue(LanceMath.mayHit(with("player_pvp"), true, true), "server allows, PvP allows");
        assertFalse(LanceMath.mayHit(with("player"), true, true), "PvP or teams say no");
    }

    @Test
    void theAimedOneIsHitBystandersAreSpared() {
        for (String w : List.of("pet", "villager", "named")) {
            assertTrue(LanceMath.mayHit(with(w), true, false), w + " aimed at");
            assertFalse(LanceMath.mayHit(with(w), false, false), w + " further on the line");
        }
        assertTrue(LanceMath.mayHit(mob(), false, false), "a plain mob further on");
    }

    @Test
    void pickTakesTheNearestUpToPierce() {
        List<ScytheMath.Target> line = List.of(mob(), with("villager"), mob(), mob(), mob());
        assertEquals(List.of(0), LanceMath.pick(line, 1, false));
        assertEquals(List.of(0, 2), LanceMath.pick(line, 2, false), "the villager further on is passed through");
        assertEquals(List.of(0, 2, 3, 4), LanceMath.pick(line, 9, false));
        assertEquals(List.of(1, 2), LanceMath.pick(List.of(with("ally"), with("named"), mob()), 2, false),
                "through a team mate; the named mob behind it is the aimed one");
        assertEquals(List.of(2), LanceMath.pick(List.of(with("player_pvp"), with("self"), mob()), 1, false), "through a spared player");
        assertEquals(List.of(), LanceMath.pick(List.of(), 3, false), "a miss");
        assertEquals(List.of(0), LanceMath.pick(List.of(with("named"), with("named")), 4, false), "the aimed named mob only");
    }

    // ------------------------------------------------------------------ #428: the Creative Chaos Lance

    @Test
    void creativeNumbersAsPicked() {
        LanceMath.Creative c = LanceMath.Creative.DEFAULT;
        assertEquals(40, c.damage());
        assertEquals(64, c.range());
        assertEquals(8, c.pierce());
        assertEquals(0, c.cooldown(), "no wait by default");
        LanceMath.Stats st = LanceMath.creative(U, c);
        assertEquals(new LanceMath.Stats(40, 64, 8, 0, 0), st);
        assertTrue(st.damage() > LanceMath.damage(U, LanceMath.CHAOTIC), "hits harder than Chaotic");
        assertTrue(st.range() > LanceMath.range(U, LanceMath.CHAOTIC), "reaches farther than Chaotic");
        assertTrue(st.pierce() > LanceMath.pierce(U, LanceMath.CHAOTIC), "pierces more than Chaotic");
        assertEquals(0, st.cost(), "never costs energy");
    }

    @Test
    void creativeNeverBelowChaotic() {
        LanceMath.Stats low = LanceMath.creative(U, new LanceMath.Creative(1, 1, 1, 0));
        assertEquals(LanceMath.damage(U, LanceMath.CHAOTIC), low.damage(), "Chaotic damage at least");
        assertEquals(LanceMath.range(U, LanceMath.CHAOTIC), low.range(), "Chaotic range at least");
        assertEquals(LanceMath.pierce(U, LanceMath.CHAOTIC), low.pierce(), "Chaotic targets at least");
        LanceMath.Stats high = LanceMath.creative(U, new LanceMath.Creative(500, 999, 64, 5000));
        assertEquals(500, high.damage());
        assertEquals(LanceMath.MAX_RANGE, high.range(), "the longest beam the config allows");
        assertEquals(64, high.pierce());
        assertEquals(U.cooldown(), high.cooldown(), "never a longer wait than the other lances");
        assertEquals(10, LanceMath.creative(U, new LanceMath.Creative(40, 64, 8, 10)).cooldown(), "a wait from the config");
        assertEquals(0, LanceMath.creative(U, new LanceMath.Creative(40, 64, 8, -3)).cooldown());
    }

    @Test
    void tierStatsMatchTheTable() {
        for (int t = 0; t < 4; t++) {
            LanceMath.Stats st = LanceMath.stats(U, t, false);
            assertEquals(new LanceMath.Stats(LanceMath.damage(U, t), LanceMath.range(U, t), LanceMath.pierce(U, t), LanceMath.cost(U, t, false), U.cooldown()), st);
            assertEquals(0, LanceMath.stats(U, t, true).cost(), "creative mode is free");
        }
    }

    @Test
    void beamColours() {
        assertEquals(LanceMath.CREATIVE_RGB, LanceMath.beamRgb(LanceMath.CREATIVE), "the Creative lance is the Creative pink (#503)");
        assertEquals(dev.restjack.draconicascension.laserdrill.LaserDrillLook.CREATIVE_RGB, LanceMath.CREATIVE_RGB, "the Creative drill's colour");
        for (int t = 0; t < 4; t++) assertEquals(dev.restjack.draconicascension.ui.TierColours.rgb(t), LanceMath.beamRgb(t), "tier " + t);
    }
}
