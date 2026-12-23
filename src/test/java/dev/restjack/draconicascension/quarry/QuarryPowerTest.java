package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.quarry.QuarryMath.State;
import dev.restjack.draconicascension.quarry.QuarryPower.Fit;
import dev.restjack.draconicascension.quarry.QuarryPower.Level;
import dev.restjack.draconicascension.quarry.QuarryPower.Status;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #520 option 4: the power level (OK / Low / None) the Job page, Jade and the Quarry Remote share, how long the store
 * lasts and its sync; option 7: a job's OP against the store and the input; option 3: the Modules page's OP/t is the
 * quarry's own draw.
 */
class QuarryPowerTest {
    private static final long CAP = 2_000_000;

    // ------------------------------------------------------------------ option 4: the level

    @Test
    void noneWhenWaitingForPowerOrNothingThere() {
        assertEquals(Level.NONE, QuarryPower.level(State.NO_POWER, new Status(0, 5_000, 1_000, CAP, false)), "waiting for power: None");
        assertEquals(Level.NONE, QuarryPower.level(State.IDLE, new Status(0, 0, 0, CAP, false)), "empty store, nothing in");
        assertEquals(Level.NONE, QuarryPower.level(State.RUNNING, new Status(3_000, 0, 0, CAP, true)), "empty and running dry");
    }

    @Test
    void lowWithTheFlagOrADrainingStore() {
        assertEquals(Level.LOW, QuarryPower.level(State.RUNNING, new Status(3_100, 3_100, 10_000, CAP, true)), "the low-power flag");
        assertEquals(Level.LOW, QuarryPower.level(State.RUNNING, new Status(3_100, 2_000, 1_500_000, CAP, false)), "less in than it uses");
        assertEquals(Level.LOW, QuarryPower.level(State.RUNNING, new Status(3_100, 0, 1_500_000, CAP, false)), "on the store alone");
    }

    @Test
    void okOtherwise() {
        assertEquals(Level.OK, QuarryPower.level(State.RUNNING, new Status(3_100, 3_100, 1_500_000, CAP, false)), "the input keeps up");
        assertEquals(Level.OK, QuarryPower.level(State.RUNNING, new Status(3_100, 3_060, 1_500_000, CAP, false)),
                "within the margin: one-second averages wobble");
        assertEquals(Level.OK, QuarryPower.level(State.RUNNING, new Status(3_100, 0, CAP, CAP, false)), "a full store is no drain");
        assertEquals(Level.OK, QuarryPower.level(State.IDLE, new Status(0, 0, 1_000, CAP, false)), "idle with power stored");
        assertEquals(Level.OK, QuarryPower.level(State.IDLE, new Status(0, 500, 0, CAP, false)), "idle, filling up");
    }

    @Test
    void levelKeysAndColours() {
        assertEquals(List.of("ok", "low", "none"), List.of(Level.OK.key, Level.LOW.key, Level.NONE.key));
        assertEquals(List.of(0, 1, 2), List.of(Level.OK.colour, Level.LOW.colour, Level.NONE.colour), "green, amber, red");
    }

    @Test
    void storeLasts() {
        // 2.6M at 3,100 used and 1,100 in: 2,000 OP a tick net, 40,000 a second: 65 s
        assertEquals(65, QuarryPower.lastsSeconds(2_600_000, 4_000_000, 1_100, 3_100));
        assertEquals(65, new Status(3_100, 1_100, 2_600_000, 4_000_000, false).lasts());
        assertEquals(130, QuarryPower.lastsSeconds(5_200_000, 8_000_000, 0, 2_000), "nothing in: 40,000 OP a second");
        assertEquals(0, QuarryPower.lastsSeconds(10_000, CAP, 0, 3_100), "under a second: 0");
        assertEquals(-1, QuarryPower.lastsSeconds(1_000_000, CAP, 3_100, 3_100), "steady");
        assertEquals(-1, QuarryPower.lastsSeconds(1_000_000, CAP, 9_000, 3_100), "filling");
        assertEquals(-1, QuarryPower.lastsSeconds(1_000_000, CAP, 0, 0), "not working");
        assertEquals(-1, QuarryPower.lastsSeconds(CAP, CAP, 0, 3_100), "full: topped up this tick");
    }

    @Test
    void statusKeepsItsNumbersSane() {
        Status s = new Status(-5, -1, 9_000_000, CAP, false);
        assertEquals(0, s.use());
        assertEquals(0, s.in());
        assertEquals(CAP, s.stored(), "never more than the store holds");
        assertFalse(Status.NONE.known(), "Creative and strangers: nothing to tell");
        assertTrue(s.known());
    }

    @Test
    void readoutCarriesThePower() {
        Status p = new Status(3_100, 2_000, 1_500_000, CAP, false);
        QuarryInfo.Readout r = new QuarryInfo.Readout(State.RUNNING.ordinal(), 41, 3_600, 3_100, 75, 0, 2, 3, true, 0, p);
        assertEquals(Level.LOW, r.powerLevel(), "draining");
        assertEquals(p, r.aged(30).power(), "an old reading keeps it");
        assertEquals(p, r.withState(State.STOPPED.ordinal()).power());
        assertEquals(Status.NONE, r.limited().power(), "a stranger sees no power");
        QuarryInfo.Readout old = new QuarryInfo.Readout(State.RUNNING.ordinal(), 41, 3_600, 3_100, 75, 0, 2, 3, true, 0);
        assertEquals(Status.NONE, old.power(), "the old constructor: none (the sync tag is checked in GameTest quarry_power_status)");
    }

    // ------------------------------------------------------------------ option 7: a job against the power

    @Test
    void storePaysForTheJob() {
        QuarryPower.Versus v = QuarryPower.versus(1_000_000, 300, 1_500_000, CAP, 0);
        assertEquals(Fit.STORE_COVERS, v.fit());
        assertEquals(300, v.seconds(), "full speed");
        assertEquals(0.5, v.times(), 1e-9, "half the store");
        assertEquals(100, v.covered());
    }

    @Test
    void inputKeepsUp() {
        // 41M over 540 s at full speed is about 3,800 OP a tick; 2M stored and 5,000 in: (41M - 2M) / 100k a second = 390 s
        QuarryPower.Versus v = QuarryPower.versus(41_000_000, 540, CAP, 16_000_000, 5_000);
        assertEquals(Fit.KEEPS_UP, v.fit());
        assertEquals(540, v.seconds());
        assertEquals(2.5625, v.times(), 1e-9, "41M is 2.6x a 16M store");
    }

    @Test
    void inputHoldsItBack() {
        // 41M at full speed in 540 s, 2M stored, 1,000 OP a tick in: (41M - 2M) / 20k a second = 1,950 s
        QuarryPower.Versus v = QuarryPower.versus(41_000_000, 540, CAP, CAP, 1_000);
        assertEquals(Fit.LIMITED, v.fit());
        assertEquals(1_950, v.seconds(), "power-limited");
        assertEquals(20.5, v.times(), 1e-9);
        assertEquals(4, v.covered(), "the store pays for 4%");
    }

    @Test
    void nothingComingIn() {
        QuarryPower.Versus v = QuarryPower.versus(4_000_000, 100, 1_000_000, CAP, 0);
        assertEquals(Fit.SHORT, v.fit());
        assertEquals(25, v.covered(), "the store pays for a quarter");
        assertEquals(-1, v.seconds(), "it would stop");
        assertEquals(Fit.UNKNOWN, QuarryPower.versus(4_000_000, 100, CAP, CAP, 0).fit(),
                "a full store takes nothing in, so the input is not known");
        assertNull(QuarryPower.versus(0, 100, CAP, CAP, 0), "a free job");
    }

    // ------------------------------------------------------------------ option 3: the Modules page is the quarry's draw

    @Test
    void modulesPageTotalIsTheDraw() {
        QuarryMath.Tuning u = QuarryMath.Tuning.DEFAULT;
        QuarryModules.Costs c = QuarryModules.Costs.DEFAULT;
        QuarryModules.Effects e = QuarryModules.Effects.DEFAULT;
        for (int tier = QuarryMath.DRAKE; tier <= QuarryMath.CHAOTIC; tier++) {
            for (int distance : new int[]{0, 1, 3}) {
                for (int chrono : new int[]{1, 4}) {
                    QuarryModules.Active a = active(QuarryModules.Kind.SPEED, QuarryModules.Kind.SPEED, QuarryModules.Kind.SILK);
                    int heads = 1;
                    double speed = QuarryModuleGuide.headSpeed(u, tier, e, a, heads, 50, chrono);
                    long block = QuarryMath.cost(u, tier, distance);
                    int pct = QuarryModules.percent(c, a);
                    long[] bt = QuarryModuleGuide.baseAndTotal(block, pct, speed, heads);
                    // the quarry's own draw (QuarryScreenData.readout): the cost a block with the modules at its speed
                    double tileSpeed = QuarryMath.perHead(QuarryMath.speed(u, tier) * QuarryModules.speedFactor(e, a), heads, 50) * chrono;
                    long draw = QuarryInfo.opPerTick(QuarryModules.withPercent(block, pct), tileSpeed, heads);
                    assertEquals(draw, bt[1], "tier " + tier + ", " + distance + " chunks away, Chrono " + chrono);
                    // the rows (Speed, Speed, Silk Touch) add up to what the modules add, within a rounding a row
                    long rows = 2 * QuarryModuleGuide.rowOpt(block, c.speed(), 1, speed, heads) + QuarryModuleGuide.rowOpt(block, c.silk(), 1, speed, heads);
                    long slack = 3 * (1 + (long) Math.ceil(speed * heads / 20.0)); // each row rounds its OP a block, then its OP a tick
                    assertTrue(Math.abs(rows - (bt[1] - bt[0])) <= slack, "rows " + rows + " vs modules " + (bt[1] - bt[0]));
                }
            }
        }
    }

    @Test
    void efficiencyRowIsNegative() {
        QuarryModules.Active a = active(QuarryModules.Kind.EFFICIENCY);
        double speed = QuarryModuleGuide.headSpeed(QuarryMath.Tuning.DEFAULT, QuarryMath.WYVERN, QuarryModules.Effects.DEFAULT, a, 1, 50, 1);
        long block = QuarryMath.cost(QuarryMath.Tuning.DEFAULT, QuarryMath.WYVERN, 0);
        long row = QuarryModuleGuide.rowOpt(block, QuarryModules.Costs.DEFAULT.efficiency(), 1, speed, 1);
        long[] bt = QuarryModuleGuide.baseAndTotal(block, QuarryModules.percent(QuarryModules.Costs.DEFAULT, a), speed, 1);
        assertTrue(row < 0, "Efficiency takes power off: " + row);
        assertEquals(bt[1] - bt[0], row, "its row is what it takes off");
    }

    private static QuarryModules.Active active(QuarryModules.Kind... kinds) {
        List<QuarryModules.Fit> fits = new java.util.ArrayList<>();
        for (QuarryModules.Kind k : kinds) fits.add(new QuarryModules.Fit(k, 1));
        return QuarryModules.active(fits, java.util.Set.of(), QuarryMath.CHAOTIC);
    }
}
