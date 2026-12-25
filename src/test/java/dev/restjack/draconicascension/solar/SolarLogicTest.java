package dev.restjack.draconicascension.solar;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.solar.SolarLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class SolarLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    @Test
    void overFullBufferKeepsItsOp() {
        // #680: a smaller buffer keeps the OP above it, the capacity stays at the stored amount
        assertEquals(1000, capacity(1000, 400));
        assertEquals(64_000, capacity(1000, 64_000));
        // no OP made while at or above the real buffer; below it, only up to it
        assertEquals(0, generated(500, 64_000, 1000));
        assertEquals(0, generated(500, 1000, 1000));
        assertEquals(500, generated(500, 100, 1000));
        assertEquals(100, generated(500, 900, 1000));
        assertEquals(0, generated(0, 100, 1000));
    }

    @Test
    void sunCurve() {
        assertEquals(0, sun(0), 1e-9);
        assertEquals(1, sun(6000), 1e-9);
        assertEquals(0, sun(18000), 1e-9);
        assertEquals(1, sun(24000 + 6000), 1e-9); // later days
        assertTrue(isDay(11999));
        assertFalse(isDay(12000));
        assertEquals(6000, ticksLeft(6000));
        assertEquals(6000, ticksLeft(18000));
        assertEquals("06:00", clock(0));
        assertEquals("12:00", clock(6000));
    }

    @Test
    void tierRules() {
        // Draconic at noon, clear, Overworld: full
        assertEquals(new Result(1, RUN), frac(T, 2, 1, DIM_OVERWORLD, true, CLEAR, false));
        // Draconic at night keeps 25 %; Wyvern makes nothing
        assertEquals(new Result(0.25, NIGHT), frac(T, 2, 0, DIM_OVERWORLD, true, CLEAR, false));
        assertEquals(new Result(0, IDLE), frac(T, 1, 0, DIM_OVERWORLD, true, CLEAR, false));
        // Drake only in the Overworld; Wyvern in any skylit dimension
        assertEquals(WRONG_DIM, frac(T, 0, 1, DIM_SKYLIT, true, CLEAR, false).status());
        assertEquals(RUN, frac(T, 1, 1, DIM_SKYLIT, true, CLEAR, false).status());
        // Nether / End: Draconic and Chaotic at a flat 50 %
        assertEquals(WRONG_DIM, frac(T, 1, 1, DIM_DARK, false, CLEAR, false).status());
        assertEquals(new Result(0.5, DARK), frac(T, 2, 0, DIM_DARK, false, CLEAR, false));
        // No sky: only Chaotic carries on
        assertEquals(NO_SKY, frac(T, 2, 1, DIM_OVERWORLD, false, CLEAR, false).status());
        assertEquals(new Result(0.5, DARK), frac(T, 3, 1, DIM_OVERWORLD, false, CLEAR, false));
        // Fixed-time skylit dimension counts as noon
        assertEquals(1, frac(T, 1, 0, DIM_FIXED, true, CLEAR, false).frac(), 1e-9);
        // Redstone stop wins
        assertEquals(new Result(0, REDSTONE), frac(T, 3, 1, DIM_OVERWORLD, true, CLEAR, true));
    }

    @Test
    void weatherSameForAllTiers() {
        for (int tier = 0; tier < 4; tier++) {
            assertEquals(0.5, frac(T, tier, 1, DIM_OVERWORLD, true, RAIN, false).frac(), 1e-9);
            assertEquals(0.25, frac(T, tier, 1, DIM_OVERWORLD, true, THUNDER, false).frac(), 1e-9);
        }
    }

    @Test
    void bufferAndCapacitor() {
        assertEquals(4096L * 20 * 60, buffer(T, 2, 0));
        assertEquals(4096L * 20 * 60 * 16, buffer(T, 2, 2));
        assertEquals(16384L * 20 * 60 * 64, buffer(T, 3, 3)); // ~1.26B
        assertEquals(1, links(0));
        assertEquals(4, links(3));
    }

    @Test
    void shareAddsUp() {
        for (long amount : new long[]{0, 1, 7, 4096, 16383})
            for (int n = 1; n <= 4; n++) {
                long sum = 0;
                for (int i = 0; i < n; i++) sum += share(amount, n, i);
                assertEquals(amount, sum);
            }
    }

    @Test
    void restOfDay() {
        // Wyvern, sunrise, clear: integral of 512 * sin over the day = 512 * 12000 * 2 / pi = 3.91M
        assertEquals(3.911e6, rest(T, 1, 0, DIM_OVERWORLD, true, CLEAR), 0.01e6);
        // Draconic: the 25 % floor also lifts dawn and dusk: 4096 * 12000 / pi * (2 cos a + 0.5 a), a = asin 0.25 -> 32.27M
        assertEquals(32.27e6, rest(T, 2, 0, DIM_OVERWORLD, true, CLEAR), 0.05e6);
        // night: 25 % floor for 12000 ticks
        assertEquals(4096L / 4 * 12000, rest(T, 2, 12000, DIM_OVERWORLD, true, CLEAR));
        assertEquals(0, rest(T, 1, 12000, DIM_OVERWORLD, true, CLEAR));
    }

    @Test
    void statusStates() { // #101
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WORKING, statusState(RUN));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WORKING, statusState(NIGHT));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WORKING, statusState(DARK));
        assertEquals(dev.restjack.draconicascension.ui.StatusState.WAITING, statusState(IDLE));
        for (int st : new int[]{NO_SKY, WRONG_DIM, REDSTONE}) assertEquals(dev.restjack.draconicascension.ui.StatusState.STOPPED, statusState(st));
    }

    @Test
    void nightsLastingIsBufferOverANightsDraw() { // #112
        // Draconic, no capacitor: 4096 * 1200 OP; sending 1024 OP/t for 12000 ticks -> 0.4 nights
        long cap = buffer(T, 2, 0);
        assertEquals(0.4, nightsLasting(cap, 1024, 4096), 1e-9);
        // sending nothing: a quarter of noon output is the draw
        assertEquals(0.4, nightsLasting(cap, 0, 4096), 1e-9);
        // a Chaotic capacitor (x64) lasts 64 times as long
        assertEquals(25.6, nightsLasting(buffer(T, 2, 3), 1024, 4096), 1e-9);
        assertEquals("0.4", nightsText(0.4));
        assertEquals("25.6", nightsText(25.6));
        assertTrue(nightsLasting(1, 0, 0) > 0); // no divide by zero
    }

    /** #462: the world view's output moves in 1% steps of the peak, and straight to 0 and the peak. */
    @Test
    void shownOutputSteps() {
        assertEquals(5000, shownOutput(5000, 5100, 16384), "under 1% (163): kept");
        assertEquals(5200, shownOutput(5000, 5200, 16384), "a 1% step: sent");
        assertEquals(4800, shownOutput(5000, 4800, 16384), "down too");
        assertEquals(0, shownOutput(5000, 0, 16384), "to 0 at once");
        assertEquals(30, shownOutput(0, 30, 16384), "from 0 at once");
        assertEquals(16384, shownOutput(16300, 16384, 16384), "to the peak at once");
        assertEquals(33, shownOutput(32, 33, 64), "small tiers: every 1 OP/t");
    }
}
