package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.quarry.QuarryMath.State;
import dev.restjack.draconicascension.quarry.QuarryPower.Level;
import dev.restjack.draconicascension.quarry.QuarryPower.Status;
import dev.restjack.draconicascension.quarry.QuarryThrottle.Limit;
import dev.restjack.draconicascension.quarry.QuarryThrottle.Step;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #520 options 5 and 6: the speed factor of Auto-throttle and the Power cap, the reserve, the shown percent, the
 * estimate at the cap, and the power status that carries them (level, sync).
 */
class QuarryThrottleTest {
    /** Drake one chunk away: 5,100 OP a block, 40 blocks a second, one head: 10,200 OP a tick at full speed. */
    private static final long COST = 5_100;
    private static final double FULL = QuarryThrottle.fullDraw(COST, 40, 1, 1);
    private static final long RESERVE = QuarryThrottle.reserve(COST, 1, 10_000_000);

    @Test
    void fullDrawCountsHeadsAndChrono() {
        assertEquals(10_200, FULL, 1e-9);
        assertEquals(20_400 * 16, QuarryThrottle.fullDraw(COST, 40, 2, 16), 1e-9, "two heads, 16x Chrono");
        assertEquals(0, QuarryThrottle.fullDraw(0, 40, 1, 1), "free (Creative): nothing to slow");
        assertEquals(0, QuarryThrottle.fullDraw(COST, 0, 1, 1), "no speed");
    }

    @Test
    void reserveIsAFewBlocksAHeadAtMostHalfTheStore() {
        assertEquals(4 * COST, RESERVE);
        assertEquals(3 * 4 * COST, QuarryThrottle.reserve(COST, 3, 10_000_000), "for each head");
        assertEquals(10_000, QuarryThrottle.reserve(COST, 1, 20_000), "half a small store");
        assertEquals(0, QuarryThrottle.reserve(-5, 1, 20_000));
    }

    @Test
    void autoThrottleMatchesTheInputAtTheReserve() {
        assertEquals(2_000 / FULL, QuarryThrottle.powerTarget(FULL, 2_000, RESERVE, RESERVE), 1e-9, "at the reserve: the input");
        assertTrue(QuarryThrottle.powerTarget(FULL, 2_000, RESERVE + 40_000, RESERVE) > 2_000 / FULL, "over it: spends the extra");
        assertTrue(QuarryThrottle.powerTarget(FULL, 2_000, RESERVE / 2, RESERVE) < 2_000 / FULL, "under it: fills back");
        assertEquals(0, QuarryThrottle.powerTarget(FULL, 2_000, 0, 1_000_000), "far under: waits while it fills");
        assertEquals(1, QuarryThrottle.powerTarget(FULL, 20_000, RESERVE, RESERVE), "more in than it needs: full speed, never more");
        assertEquals(1, QuarryThrottle.powerTarget(FULL, 2_000, 9_000_000, RESERVE), "a full store: full speed");
    }

    @Test
    void nothingComingInSpendsTheStoreAsBefore() {
        assertEquals(1, QuarryThrottle.powerTarget(FULL, 0, RESERVE, RESERVE), "no input: full speed until it runs out, then waits");
        assertEquals(1, QuarryThrottle.powerTarget(0, 2_000, 0, RESERVE), "nothing to slow");
    }

    @Test
    void capKeepsTheDrawUnder() {
        assertEquals(0.25, QuarryThrottle.capTarget(FULL, 2_550), 1e-9);
        assertEquals(1, QuarryThrottle.capTarget(FULL, 50_000), "a cap over the draw is not reached");
        assertEquals(1, QuarryThrottle.capTarget(FULL, 0), "no cap");
        Step s = QuarryThrottle.step(1, false, 2_550, FULL, 0, 0, 0);
        assertEquals(0.25, s.factor(), 1e-9, "down at once");
        assertEquals(Limit.CAP, s.limit());
        assertTrue(s.factor() * FULL <= 2_550 + 1e-9, "the draw stays under the cap");
    }

    @Test
    void lowerOfTheTwoWins() {
        Step power = QuarryThrottle.step(1, true, 5_100, FULL, 1_020, RESERVE, RESERVE);
        assertEquals(0.1, power.factor(), 1e-9, "the input (10%) under the cap (50%)");
        assertEquals(Limit.POWER, power.limit());
        Step cap = QuarryThrottle.step(1, true, 1_020, FULL, 5_100, RESERVE, RESERVE);
        assertEquals(0.1, cap.factor(), 1e-9, "the cap (10%) under the input (50%)");
        assertEquals(Limit.CAP, cap.limit());
        assertEquals(Step.FULL, QuarryThrottle.step(1, false, 0, FULL, 0, 0, 0), "neither: full speed");
        assertEquals(Step.FULL, QuarryThrottle.step(1, true, 0, FULL, 20_000, RESERVE, RESERVE), "enough power: full speed");
    }

    @Test
    void risesSmoothlyFallsAtOnce() {
        Step s = new Step(0.2, Limit.POWER);
        for (int k = 1; k <= 5; k++) {
            s = QuarryThrottle.step(s.factor(), true, 0, FULL, 20_000, RESERVE, RESERVE);
            assertEquals(Math.min(1, 0.2 + k * QuarryThrottle.RISE), s.factor(), 1e-9, "rises " + QuarryThrottle.RISE + " a tick");
        }
        s = QuarryThrottle.step(s.factor(), true, 0, FULL, 2_040, RESERVE, RESERVE);
        assertEquals(0.2, s.factor(), 1e-9, "drops at once");
        double prev = s.factor();
        for (int k = 0; k < 40; k++) { // a steady input and store: no flicker
            s = QuarryThrottle.step(s.factor(), true, 0, FULL, 2_040, RESERVE, RESERVE);
            assertEquals(prev, s.factor(), 1e-12);
        }
    }

    @Test
    void storeSettlesAtTheReserve() {
        // a simple store: 2,000 OP in a tick, the quarry draws factor x full; starts empty
        long stored = 0, cap = 10_000_000;
        Step s = Step.FULL;
        for (int t = 0; t < 2_000; t++) {
            s = QuarryThrottle.step(s.factor(), true, 0, FULL, 2_000, stored, RESERVE);
            stored = Math.max(0, Math.min(cap, stored + 2_000 - Math.round(s.factor() * FULL)));
        }
        assertEquals(RESERVE, stored, COST / 4.0, "settles at the reserve, never runs dry");
        assertEquals(2_000 / FULL, s.factor(), 0.01, "at the input's speed");
        assertEquals(20, s.percent());
    }

    @Test
    void percentShown() {
        assertEquals(100, QuarryThrottle.percent(1));
        assertEquals(100, QuarryThrottle.percent(1.5), "never above normal");
        assertEquals(40, QuarryThrottle.percent(0.4));
        assertEquals(99, QuarryThrottle.percent(0.999), "not full is not 100");
        assertEquals(1, QuarryThrottle.percent(0.001), "a little is not 0");
        assertEquals(0, QuarryThrottle.percent(0));
    }

    @Test
    void estimateAtTheCap() {
        // 41M OP at a cap of 2k OP/t: 41M / 40k a second = 1,025 s
        assertEquals(1_025, QuarryThrottle.cappedSeconds(41_000_000, 600, 2_000));
        assertEquals(2_000, QuarryThrottle.cappedSeconds(41_000_000, 2_000, 2_000), "slower already: unchanged");
        assertEquals(600, QuarryThrottle.cappedSeconds(41_000_000, 600, 0), "no cap");
    }

    // ------------------------------------------------------------------ the status

    @Test
    void statusSlowedOrCapped() {
        Status slowed = new Status(2_000, 2_000, 20_000, 10_000_000, true, 20, 0, false);
        assertTrue(slowed.slowed() && !slowed.capped());
        assertEquals(Level.LOW, QuarryPower.level(State.RUNNING, slowed), "slowed for power: Low");
        Status capped = new Status(2_550, 20_000, 10_000_000, 10_000_000, false, 25, 2_550, true);
        assertTrue(capped.capped() && !capped.slowed());
        assertEquals(Level.OK, QuarryPower.level(State.RUNNING, capped), "the cap is a choice: OK");
        Status full = new Status(1, 1, 1, 10, false);
        assertEquals(100, full.speed());
        assertFalse(full.slowed() || full.capped());
        assertFalse(new Status(1, 1, 1, 10, false, 100, 2_000, true).byCap(), "at full speed nothing caps it");
        assertEquals(100, new Status(1, 1, 1, 10, false, 250, -3, false).speed(), "kept sane");
    }

    @Test
    void readoutCarriesSpeedAndCap() {
        Status p = new Status(2_550, 20_000, 9_000_000, 10_000_000, false, 25, 2_550, true);
        QuarryInfo.Readout r = new QuarryInfo.Readout(State.RUNNING.ordinal(), 41, 3_600, 2_550, 75, 0, 2, 3, true, 0, p);
        assertEquals(p, r.aged(30).power(), "an old reading keeps it (the sync tag is checked in GameTest quarry_throttle_settings_kept)");
        assertEquals(Level.OK, r.powerLevel());
    }
}
