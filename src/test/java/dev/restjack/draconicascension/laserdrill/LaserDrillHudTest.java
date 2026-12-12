package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.restjack.draconicascension.laserdrill.LaserDrillHud.Step;
import org.junit.jupiter.api.Test;

/** #402 part 3: when the short summary line shows; the game's own timer fades it. */
class LaserDrillHudTest {
    @Test
    void newInHandWhenNoHeldTickLastTick() {
        assertTrue(LaserDrillHud.newlyHeld(100, Long.MIN_VALUE), "first time");
        assertFalse(LaserDrillHud.newlyHeld(100, 99), "held on from last tick");
        assertFalse(LaserDrillHud.newlyHeld(100, 100), "same tick (main and off hand)");
        assertTrue(LaserDrillHud.newlyHeld(100, 98), "picked again after a tick away");
        assertTrue(LaserDrillHud.newlyHeld(100, 5000), "the time went back");
    }

    @Test
    void checkedWhenNewWaitingOrOnTheGap() {
        assertTrue(LaserDrillHud.check(101, true, false));
        assertTrue(LaserDrillHud.check(101, false, true));
        assertFalse(LaserDrillHud.check(101, false, false));
        assertTrue(LaserDrillHud.check(100, false, false), "every " + LaserDrillHud.CHECK_GAP + " ticks for a change");
        assertTrue(LaserDrillHud.check(-5, false, false), "negative time too");
    }

    @Test
    void showsOnceWhenPickedOrChangedNotWhileFiring() {
        assertEquals(Step.SHOW, LaserDrillHud.summary(true, false, false, false));
        assertEquals(Step.NONE, LaserDrillHud.summary(false, false, false, false), "nothing new: the last one fades");
        assertEquals(Step.NONE, LaserDrillHud.summary(true, false, true, false), "firing: the dig line has the bar");
        assertEquals(Step.NONE, LaserDrillHud.summary(false, true, true, false), "a waiting one is dropped once firing");
        assertEquals(Step.WAIT, LaserDrillHud.summary(true, false, false, true), "a refusal or warning goes first");
        assertEquals(Step.SHOW, LaserDrillHud.summary(false, true, false, false), "then the waiting one shows");
    }

    /** A held drill over 200 ticks: picked at 10, a setting changed at 50, fired 80 to 120, put away at 150, picked at 170. */
    @Test
    void aHeldDrillShowsTheSummaryThreeTimes() {
        long lastHeld = Long.MIN_VALUE;
        boolean pending = false;
        String last = null;
        int shown = 0;
        for (long now = 0; now < 200; now++) {
            boolean held = now >= 10 && now < 150 || now >= 170;
            if (!held) continue;
            boolean fresh = LaserDrillHud.newlyHeld(now, lastHeld);
            lastHeld = now;
            if (!LaserDrillHud.check(now, fresh, pending)) continue;
            String line = now >= 52 ? "3x3" : "1x1"; // the change is seen at the next check
            boolean changed = !line.equals(last);
            last = line;
            Step s = LaserDrillHud.summary(fresh || changed, pending, now >= 80 && now < 120, false);
            pending = s == Step.WAIT;
            if (s == Step.SHOW) shown++;
        }
        assertEquals(3, shown, "picked, changed, picked again; never while firing or every tick");
        assertTrue(LaserDrillHud.SHOW_TICKS >= 40, "a few seconds");
    }
}
