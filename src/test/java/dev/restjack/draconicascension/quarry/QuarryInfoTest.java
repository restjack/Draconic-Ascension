package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.quarry.QuarryInfo.Cause;
import static org.junit.jupiter.api.Assertions.*;

/** #511 part 5: the info features' plain part ({@link QuarryInfo}): the alert rules, the readout's numbers (its tag round trip is a GameTest: quarry_overlay_packet). */
class QuarryInfoTest {
    @Test
    void causesFromStates() {
        assertEquals(Cause.POWER, Cause.of(QuarryMath.State.NO_POWER));
        assertEquals(Cause.FULL, Cause.of(QuarryMath.State.OUTPUT_FULL));
        for (QuarryMath.State s : new QuarryMath.State[]{QuarryMath.State.PROTECTED, QuarryMath.State.BORDER, QuarryMath.State.FEATURE_OFF})
            assertEquals(Cause.BLOCKED, Cause.of(s), s.name());
        assertEquals(Cause.BLOCKS, Cause.of(QuarryMath.State.NO_BLOCKS), "#535: waiting for blocks is a problem");
        for (QuarryMath.State s : new QuarryMath.State[]{QuarryMath.State.RUNNING, QuarryMath.State.STOPPED, QuarryMath.State.IDLE,
                QuarryMath.State.OWNER_AWAY, QuarryMath.State.FORGOTTEN, QuarryMath.State.LOADING, QuarryMath.State.FINISHED, QuarryMath.State.FOUND})
            assertNull(Cause.of(s), s.name() + " is no stop worth an alert (finish is an event of its own)");
    }

    /** #535: the retired find pause keeps its number, so the states after it keep theirs (saved remote looks, synced state). */
    @Test
    void retiredFoundKeepsTheStateNumbers() {
        assertEquals(13, QuarryMath.State.FOUND.ordinal());
        assertEquals(14, QuarryMath.State.RESTORING.ordinal());
        assertEquals(16, QuarryMath.State.NO_BLOCKS.ordinal());
    }

    /** #535: Alerts, a 3-way choice: Off (a new quarry), Problems only, Problems + done; a part 5 save keeps what it had. */
    @Test
    void alertModes() {
        assertFalse(QuarryInfo.problems(QuarryInfo.ALERTS_OFF));
        assertFalse(QuarryInfo.doneAlerts(QuarryInfo.ALERTS_OFF));
        assertTrue(QuarryInfo.problems(QuarryInfo.ALERTS_PROBLEMS));
        assertFalse(QuarryInfo.doneAlerts(QuarryInfo.ALERTS_PROBLEMS));
        assertTrue(QuarryInfo.problems(QuarryInfo.ALERTS_ALL));
        assertTrue(QuarryInfo.doneAlerts(QuarryInfo.ALERTS_ALL));
        assertEquals(QuarryInfo.ALERTS_OFF, QuarryInfo.alertMode(7), "anything else is Off");
        assertEquals(QuarryInfo.ALERTS_OFF, QuarryInfo.loadAlertMode(-1, false, false), "a new quarry: Off");
        assertEquals(QuarryInfo.ALERTS_ALL, QuarryInfo.loadAlertMode(-1, true, false), "a part 5 save with alerts on keeps them all");
        assertEquals(QuarryInfo.ALERTS_OFF, QuarryInfo.loadAlertMode(-1, true, true), "a part 5 save, muted: Off");
        assertEquals(QuarryInfo.ALERTS_PROBLEMS, QuarryInfo.loadAlertMode(QuarryInfo.ALERTS_PROBLEMS, true, false), "its own choice");
    }

    @Test
    void firstCheckAfterALoadOnlyLearns() {
        QuarryInfo.Tracker t = new QuarryInfo.Tracker(0, 100);
        assertNull(t.feed(Cause.POWER, 0, false), "loaded while out of power: no alert");
        assertNull(t.feed(Cause.POWER, 50, false), "not again while it stays");
        assertNull(t.feed(null, 60, false));
        assertEquals(Cause.POWER, t.feed(Cause.POWER, 70, false), "a new stop after the load alerts");
        assertNull(t.feed(null, 80, false));
        assertNull(t.feed(Cause.POWER, 90, false), "back within the repeat time");
        assertEquals(Cause.POWER, t.feed(Cause.POWER, 200, false), "after the repeat time, still out of power: one alert");
    }

    @Test
    void holdBeforeAlerting() {
        QuarryInfo.Tracker t = new QuarryInfo.Tracker(100, 6000);
        t.feed(null, 0, false);
        assertNull(t.feed(Cause.FULL, 10, false));
        assertNull(t.feed(Cause.FULL, 109, false), "not yet held long enough");
        assertEquals(Cause.FULL, t.feed(Cause.FULL, 110, false));
        assertNull(t.feed(Cause.FULL, 500, false), "one per cause while it lasts");
    }

    @Test
    void flickerDoesNotRing() {
        QuarryInfo.Tracker t = new QuarryInfo.Tracker(100, 6000);
        t.feed(null, 0, false);
        for (int tick = 1; tick < 1000; tick++)
            assertNull(t.feed(tick % 20 < 10 ? Cause.POWER : null, tick, false), "power comes and goes every 10 ticks: no alert");
    }

    @Test
    void oneAlertPerCauseUntilItChanges() {
        QuarryInfo.Tracker t = new QuarryInfo.Tracker(0, 6000);
        t.feed(null, 0, false);
        assertEquals(Cause.POWER, t.feed(Cause.POWER, 1, false));
        assertEquals(Cause.FULL, t.feed(Cause.FULL, 2, false), "another cause: its own alert");
        assertNull(t.feed(Cause.POWER, 3, false), "power again within the repeat time");
        assertNull(t.feed(null, 4, false));
        assertEquals(Cause.BLOCKS, t.feed(Cause.BLOCKS, 5, false), "#535: out of blocks, its own alert");
    }

    @Test
    void mutedSendsNothingAndBringsNothingBack() {
        QuarryInfo.Tracker t = new QuarryInfo.Tracker(0, 6000);
        t.feed(null, 0, true);
        assertNull(t.feed(Cause.POWER, 1, true), "muted");
        assertNull(t.feed(Cause.POWER, 2, false), "un-muted while it stays: the old one does not come back");
        assertFalse(t.event(Cause.FINISHED, 3, true), "muted finish");
        assertTrue(t.event(Cause.FINISHED, 4, false));
    }

    @Test
    void numbers() {
        assertEquals(0, QuarryInfo.percent(0, 0, 4));
        assertEquals(62, QuarryInfo.percent(2, 0.5, 4));
        assertEquals(99, QuarryInfo.percent(4, 0, 4), "99 at most until it finishes");
        assertEquals(0, QuarryInfo.percent(1, 0, 0));
        assertEquals(256, QuarryInfo.secondsLeft(512, 2));
        assertEquals(1, QuarryInfo.secondsLeft(1, 64));
        assertEquals(0, QuarryInfo.secondsLeft(0, 2));
        assertEquals(-1, QuarryInfo.secondsLeft(10, 0), "no speed: not known");
        assertEquals(500, QuarryInfo.opPerTick(5_000, 2, 1), "Drake: 5,000 OP x 2 a second / 20");
        assertEquals(16_000, QuarryInfo.opPerTick(2_500, 64, 2), "Chaotic, two heads");
        assertEquals(0, QuarryInfo.opPerTick(0, 128, 3), "Creative is free");
        assertEquals(33, QuarryInfo.fill(9, 27));
        assertEquals(-1, QuarryInfo.fill(0, 0), "no storage");
        assertEquals(100, QuarryInfo.fill(30, 27));
    }

    @Test
    void readoutLimitedAndAged() {
        QuarryInfo.Readout r = new QuarryInfo.Readout(QuarryMath.State.NO_POWER.ordinal(), 41, 3_600, 640, 75, 12, -14, 21, "spawner",
                "block.minecraft.spawner", true, 0);
        QuarryInfo.Readout lim = r.limited();
        assertFalse(lim.full());
        assertEquals(-1, lim.percent());
        assertEquals(r.state(), lim.state(), "the state stays");
        assertEquals(90, r.aged(90).age());
        assertEquals(0, r.aged(-5).age());
        assertFalse(QuarryInfo.Readout.NONE.job());
    }

    /** #519: the quarry writes its energy in OP whatever the client's RF / OP choice is. */
    @Test
    void quarryEnergyIsAlwaysOp() {
        dev.restjack.draconicascension.ui.EnergyUnit before = dev.restjack.draconicascension.ui.NumberFormat.unit();
        try {
            dev.restjack.draconicascension.ui.NumberFormat.setUnit(dev.restjack.draconicascension.ui.EnergyUnit.RF);
            assertEquals("1.2M OP", QuarryOp.op(1_200_000));
            assertEquals("4.1k OP/t", QuarryOp.opt(4_100));
            assertEquals("4,100 OP", QuarryOp.fullOp(4_100));
            assertEquals("0 OP/t", QuarryOp.fullOpt(0));
        } finally {
            dev.restjack.draconicascension.ui.NumberFormat.setUnit(before);
        }
    }
}
