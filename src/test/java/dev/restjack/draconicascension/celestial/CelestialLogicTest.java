package dev.restjack.draconicascension.celestial;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.celestial.CelestialLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class CelestialLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    @Test
    void weatherCostsHalveEachTier() {
        assertEquals(128_000, costOf(T, WYVERN, CLEAR, 0, 1));
        assertEquals(128_000, costOf(T, WYVERN, RAIN, 0, 1));
        assertEquals(192_000, costOf(T, WYVERN, STORM, 0, 1));
        assertEquals(64_000, costOf(T, DRACONIC, CLEAR, 0, 1));
        assertEquals(48_000, costOf(T, CHAOTIC, STORM, 0, 1));
        // DE's own (Drake) numbers kept for reference
        assertEquals(256_000, costOf(T, DRAKE, CLEAR, 0, 1));
    }

    @Test
    void skipLengthsAndCosts() {
        assertEquals(0, ticksTill(0, 0));
        assertEquals(5900, ticksTill(0, 5900));
        assertEquals(24_000 - 1000, ticksTill(1000, 0)); // past sunrise: next sunrise
        assertEquals(12_000, ticksTill(24_000 * 5 + 1000, 13_000)); // later days
        assertEquals(12_000, skipLength(T, WYVERN, SUNSET, 0, 1));
        assertEquals(0, skipLength(T, WYVERN, CLEAR, 0, 1));
        // Skip days: clamped to the tier's longest skip
        assertEquals(24_000, skipLength(T, WYVERN, SKIP_DAYS, 0, 7));
        assertEquals(7 * 24_000, skipLength(T, DRACONIC, SKIP_DAYS, 0, 7));
        assertEquals(7 * 24_000, skipLength(T, DRACONIC, SKIP_DAYS, 0, 99));
        assertEquals(30 * 24_000, skipLength(T, CHAOTIC, SKIP_DAYS, 0, 30));
        assertEquals(24_000, skipLength(T, CHAOTIC, SKIP_DAYS, 0, 0));
        // A day: 3.84M / 1.92M / 0.96M OP
        assertEquals(3_840_000, costOf(T, WYVERN, SKIP_DAYS, 0, 1));
        assertEquals(1_920_000, costOf(T, DRACONIC, SKIP_DAYS, 0, 1));
        assertEquals(960_000, costOf(T, CHAOTIC, SKIP_DAYS, 0, 1));
        // Draconic 7 days fits its 64M buffer, Chaotic 30 days fits 256M
        assertTrue(costOf(T, DRACONIC, SKIP_DAYS, 0, 7) <= T.buffer()[DRACONIC]);
        assertTrue(costOf(T, CHAOTIC, SKIP_DAYS, 0, 30) <= T.buffer()[CHAOTIC]);
    }

    @Test
    void warpStepRateTailAndPower() {
        assertEquals(100, warpStep(T, WYVERN, 10_000, Long.MAX_VALUE));
        assertEquals(400, warpStep(T, CHAOTIC, 10_000, Long.MAX_VALUE));
        assertEquals(50, warpStep(T, WYVERN, 500, Long.MAX_VALUE)); // slows over the last 1,000 ticks
        assertEquals(2, warpStep(T, WYVERN, 5, Long.MAX_VALUE)); // never below 2...
        assertEquals(1, warpStep(T, WYVERN, 1, Long.MAX_VALUE)); // ...or past the end
        assertEquals(3, warpStep(T, WYVERN, 10_000, 160 * 3 + 10)); // only what the OP pays for
        assertEquals(0, warpStep(T, WYVERN, 10_000, 100)); // out of power
        assertEquals(0, warpStep(T, WYVERN, 0, Long.MAX_VALUE));
        assertTrue(skipSeconds(T, CHAOTIC, 24_000) < skipSeconds(T, WYVERN, 24_000));
    }

    @Test
    void alreadyRules() {
        assertEquals("already_clear", already(CLEAR, false, false));
        assertNull(already(CLEAR, true, false));
        assertEquals("already_raining", already(RAIN, true, false));
        assertNull(already(RAIN, true, true)); // storm -> plain rain is a change
        assertEquals("already_storming", already(STORM, true, true));
        assertNull(already(STORM, true, false));
        assertNull(already(NOON, true, true));
    }

    @Test
    void timeSpeedMaths() {
        assertEquals(0, rateSteps(NORMAL_RATE));
        assertEquals(1, rateSteps(2)); // 1/2
        assertEquals(1, rateSteps(4)); // 2
        assertEquals(2, rateSteps(1)); // 1/4
        assertEquals(3, rateSteps(0)); // stopped
        assertEquals(3, rateSteps(6)); // 8x
        assertEquals(0, speedCost(T, NORMAL_RATE));
        assertEquals(4_096, speedCost(T, 4));
        assertEquals(8_192, speedCost(T, 1));
        assertEquals(12_288, speedCost(T, 0));
        assertEquals(12_288, speedCost(T, 99)); // clamped to 8x
        assertEquals(NORMAL_RATE, nearestRate(1F));
        assertEquals(6, nearestRate(8F));
        assertEquals(6, nearestRate(20F));
        assertEquals(0, nearestRate(0F));
        assertEquals(5, nearestRate(3.9F));
        // Reset a leftover rate only when DA set it and nobody changed it since
        assertTrue(resetRate(4F, 4F));
        assertFalse(resetRate(4F, 2F));
        assertFalse(resetRate(1F, 1F));
        assertTrue(resetRate(0F, 0F));
    }

    @Test
    void weatherLockRules() {
        assertNull(lockPlan(LOCK_OFF));
        WeatherSet clear = lockPlan(LOCK_CLEAR);
        assertFalse(clear.rain());
        assertFalse(clear.thunder());
        assertEquals(LOCK_HOLD, clear.clearTime());
        WeatherSet storm = lockPlan(LOCK_STORM);
        assertTrue(storm.rain() && storm.thunder());
        assertEquals(0, storm.clearTime());
        assertEquals(LOCK_HOLD, storm.rainTime());
        assertEquals(LOCK_HOLD, storm.thunderTime());
        WeatherSet rain = lockPlan(LOCK_RAIN);
        assertTrue(rain.rain());
        assertFalse(rain.thunder());
        assertTrue(lockMatches(LOCK_CLEAR, false, false));
        assertFalse(lockMatches(LOCK_CLEAR, true, false));
        assertTrue(lockMatches(LOCK_RAIN, true, false));
        assertFalse(lockMatches(LOCK_RAIN, true, true));
        assertTrue(lockMatches(LOCK_STORM, true, true));
        assertFalse(lockMatches(LOCK_STORM, true, false));
        assertTrue(hasLock(DRACONIC) && hasLock(CHAOTIC));
        assertFalse(hasLock(WYVERN));
        assertTrue(hasSpeed(CHAOTIC));
        assertFalse(hasSpeed(DRACONIC));
    }

    @Test
    void claims() {
        assertTrue(mayClaim("", "a", 0, 50));
        assertTrue(mayClaim("a", "a", 0, 50));
        assertFalse(mayClaim("b", "a", 0, 50));
        assertTrue(mayClaim("b", "a", 0, CLAIM_STALE + 1)); // holder went away
        assertTrue(mayClaim("b", "a", 500, 10)); // clock went back (new world data)
    }

    @Test
    void redstone() {
        assertEquals(-1, actionForStrength(0));
        assertEquals(CLEAR, actionForStrength(1));
        assertEquals(SKIP_DAYS, actionForStrength(10));
        assertEquals(-2, actionForStrength(11));
        assertEquals(-2, actionForStrength(15));
        assertFalse(isNight(12_999));
        assertTrue(isNight(13_000));
        assertTrue(isNight(22_999));
        assertFalse(isNight(23_000));
        assertTrue(isNight(24_000 * 3 + 18_000));
    }

    @Test
    void permissions() {
        // ANYONE: everyone, unless the owner lock is on
        assertTrue(mayUse(RULE_ANYONE, false, false, true, false, false));
        assertFalse(mayUse(RULE_ANYONE, true, false, true, false, false));
        assertTrue(mayUse(RULE_ANYONE, true, false, true, false, true)); // team mate
        // TEAM: owner, team, operator; an unowned block can be claimed
        assertTrue(mayUse(RULE_TEAM, false, false, true, true, false));
        assertTrue(mayUse(RULE_TEAM, false, false, true, false, true));
        assertFalse(mayUse(RULE_TEAM, false, false, true, false, false));
        assertTrue(mayUse(RULE_TEAM, false, true, true, false, false));
        assertTrue(mayUse(RULE_TEAM, false, false, false, false, false));
        // OP: operators only, even the owner
        assertFalse(mayUse(RULE_OP, false, false, true, true, true));
        assertTrue(mayUse(RULE_OP, false, true, true, false, false));
        assertEquals(RULE_OP, ruleOf("op"));
        assertEquals(RULE_ANYONE, ruleOf(" Anyone "));
        assertEquals(RULE_TEAM, ruleOf("nonsense"));
        // Defaults: Wyvern anyone, Draconic and Chaotic team
        assertEquals(RULE_ANYONE, T.rule()[WYVERN]);
        assertEquals(RULE_TEAM, T.rule()[DRACONIC]);
        assertEquals(RULE_TEAM, T.rule()[CHAOTIC]);
    }

    @Test
    void display() {
        assertEquals(15, comparator(true, 0, 100));
        assertEquals(0, comparator(false, 0, 100));
        assertEquals(14, comparator(false, 100, 100));
        assertEquals(7, comparator(false, 50, 100));
        assertEquals("06:00", clock(0));
        assertEquals("12:00", clock(6000));
        assertEquals("00:00", clock(18_000));
        assertEquals("06:30", clock(24_000 + 500));
        assertEquals("9,999", num(9_999));
        assertEquals("3.8M", num(3_840_000));
    }

    @Test
    void cooldownIsSavedAndCountsFromTheStart() {
        // A run started at tick 1000 with a 60 s cooldown: 60 s left at once, 1 s left near the end, none after.
        assertEquals(60, cooldownLeft(60, 1000, 1000));
        assertEquals(1, cooldownLeft(60, 1000 + 1199, 1000));
        assertEquals(0, cooldownLeft(60, 1000 + 1200, 1000));
        assertEquals(0, cooldownLeft(0, 1000, 1000));
        // never run (the default) and a time from the future (copied world)
        assertEquals(0, cooldownLeft(60, 0, Long.MIN_VALUE / 2));
        assertEquals(60, cooldownLeft(60, 1000, 5000));
        // the saved array: shorter (old save) and longer arrays are both read safely
        long[] into = {-1, -1, -1, -1};
        loadLastRun(into, new long[] {5, 6});
        assertArrayEquals(new long[] {5, 6, -1, -1}, into);
        loadLastRun(into, new long[] {1, 2, 3, 4, 5});
        assertArrayEquals(new long[] {1, 2, 3, 4}, into);
        loadLastRun(into, null);
        assertArrayEquals(new long[] {1, 2, 3, 4}, into);
    }
}
