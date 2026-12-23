package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.RedstoneOutput;
import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.monitor.CoreMonitorLogic.Word.*;
import static org.junit.jupiter.api.Assertions.*;

/** #15: the Monitor's reactor rules, read from a mock reactor (no Draconic classes). */
class ReactorWatchTest {
    /** A mock reactor: every number settable, records shutdowns. */
    static final class Mock implements ReactorSource {
        String state = "RUNNING";
        double temp = 5000, field = 50, maxField = 100, fuelLeft = 75, fuelConverted = 25, gen = 1000, fieldIn = 200;
        long sat = 40, maxSat = 100;
        int shutdowns;

        @Override public String state() { return state; }
        @Override public double temperature() { return temp; }
        @Override public double field() { return field; }
        @Override public double maxField() { return maxField; }
        @Override public long saturation() { return sat; }
        @Override public long maxSaturation() { return maxSat; }
        @Override public double fuelLeft() { return fuelLeft; }
        @Override public double fuelConverted() { return fuelConverted; }
        @Override public double generation() { return gen; }
        @Override public double fieldInput() { return fieldIn; }
        @Override public boolean canStop() { return state.equals("RUNNING") || state.equals("WARMING_UP"); }
        @Override public void shutDown() { if (canStop()) { shutdowns++; state = "STOPPING"; } }
    }

    private static ReactorReading read(Mock m) {
        return ReactorReading.of(m);
    }

    @Test
    void readingPercentsAndNet() {
        Mock m = new Mock();
        ReactorReading r = read(m);
        assertEquals(ReactorWatch.State.RUNNING, r.state());
        assertEquals(50, r.fieldPct(), 1e-9);
        assertEquals(40, r.saturationPct(), 1e-9);
        assertEquals(25, r.fuelPct(), 1e-9);
        assertEquals(800, r.net());
        m.maxField = 0;
        m.fuelLeft = 0;
        m.fuelConverted = 0;
        assertEquals(0, read(m).fieldPct(), "no field at all reads 0, not NaN");
        assertEquals(0, read(m).fuelPct());
        assertEquals(0, ReactorReading.NONE.fieldPct());
    }

    @Test
    void offScaleFlowReadsZero() {
        Mock m = new Mock();
        m.fieldIn = Double.POSITIVE_INFINITY;   // Draconic's field input with a full field
        assertEquals(0, read(m).fieldInput());
        assertEquals(Math.round(m.gen), read(m).net(), "not Long.MIN_VALUE");
        m.fieldIn = Double.NaN;
        assertEquals(0, read(m).fieldInput());
        m.fieldIn = 9.22e18;                     // a meltdown
        assertEquals(0, read(m).fieldInput());
        m.fieldIn = 2.08e6;
        assertEquals(2.08e6, read(m).fieldInput());
    }

    @Test
    void unknownStateIsNoStructure() {
        assertEquals(ReactorWatch.State.INVALID, ReactorWatch.State.of("SOMETHING_NEW"));
        assertEquals(ReactorWatch.State.INVALID, ReactorWatch.State.of(null));
        assertEquals(ReactorWatch.State.COOLING, ReactorWatch.State.of("cooling"));
    }

    @Test
    void fieldAlarmOnlyWhileTheFieldMatters() {
        Mock m = new Mock();
        m.field = 15;
        assertTrue(ReactorWatch.bad(ReactorWatch.Alarm.FIELD, read(m), 20, 0, 0));
        assertFalse(ReactorWatch.bad(ReactorWatch.Alarm.FIELD, read(m), 0, 0, 0), "0 switches it off");
        m.state = "COLD";
        assertFalse(ReactorWatch.bad(ReactorWatch.Alarm.FIELD, read(m), 20, 0, 0), "a cold reactor has no field to hold");
        m.state = "WARMING_UP";
        m.temp = 1500;
        assertFalse(ReactorWatch.bad(ReactorWatch.Alarm.FIELD, read(m), 20, 0, 0), "warming up below 2000 C: field still charging");
        m.temp = 2100;
        assertTrue(ReactorWatch.bad(ReactorWatch.Alarm.FIELD, read(m), 20, 0, 0));
        m.state = "STOPPING";
        assertTrue(ReactorWatch.bad(ReactorWatch.Alarm.FIELD, read(m), 20, 0, 0));
    }

    @Test
    void tempFuelAndCritical() {
        Mock m = new Mock();
        m.temp = 8001;
        assertTrue(ReactorWatch.bad(ReactorWatch.Alarm.TEMP, read(m), 20, 8000, 0));
        assertFalse(ReactorWatch.bad(ReactorWatch.Alarm.TEMP, read(m), 20, 0, 0));
        m.temp = 8000;
        assertFalse(ReactorWatch.bad(ReactorWatch.Alarm.TEMP, read(m), 20, 8000, 0), "above, not at");
        m.fuelConverted = 90;
        m.fuelLeft = 10;
        assertTrue(ReactorWatch.bad(ReactorWatch.Alarm.FUEL, read(m), 20, 8000, 90));
        assertFalse(ReactorWatch.bad(ReactorWatch.Alarm.FUEL, read(m), 20, 8000, 0));
        assertFalse(ReactorWatch.ringing(read(m), 20, 8000, 0));
        m.state = "BEYOND_HOPE";
        assertTrue(ReactorWatch.ringing(read(m), 0, 0, 0), "about to explode always rings");
    }

    @Test
    void wordsWorstFirst() {
        Mock m = new Mock();
        assertEquals(NOT_LOADED, ReactorWatch.word(false, read(m), 20, 8000, 0, false));
        assertEquals(R_RUNNING, ReactorWatch.word(true, read(m), 20, 8000, 0, false));
        m.temp = 9000;
        assertEquals(R_HOT, ReactorWatch.word(true, read(m), 20, 8000, 0, false));
        m.field = 10;
        assertEquals(R_FIELD_LOW, ReactorWatch.word(true, read(m), 20, 8000, 0, false));
        assertEquals(PAUSED, ReactorWatch.word(true, read(m), 20, 8000, 0, true));
        m.state = "BEYOND_HOPE";
        assertEquals(R_CRITICAL, ReactorWatch.word(true, read(m), 20, 8000, 0, true), "paused never hides critical");
        Mock q = new Mock();
        String[] states = {"INVALID", "COLD", "WARMING_UP", "STOPPING", "COOLING"};
        CoreMonitorLogic.Word[] words = {R_NO_STRUCTURE, R_OFFLINE, CHARGING, R_STOPPING, R_COOLING};
        for (int i = 0; i < states.length; i++) {
            q.state = states[i];
            assertEquals(words[i], ReactorWatch.word(true, read(q), 20, 8000, 0, false), states[i]);
        }
        assertFalse(R_RUNNING.attention());
        assertTrue(R_FIELD_LOW.attention());
    }

    @Test
    void redstoneUsesTheMonitorCodes() {
        Mock m = new Mock();
        int fill = RedstoneOutput.MONITOR.code(RedstoneOutput.FILL_LEVEL), below = RedstoneOutput.MONITOR.code(RedstoneOutput.ON_BELOW_ALARM),
                full = RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_FULL), drain = RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_DRAINING),
                alarm = RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_ALARM);
        assertEquals(1, fill);
        assertEquals(5, alarm);
        assertEquals(8, ReactorWatch.signal(fill, read(m), 20, true, false), "field 50% -> 7.5 rounds to 8");
        assertEquals(8, ReactorWatch.signal(fill, read(m), 20, false, false), "fill level keeps its last value when not loaded");
        assertEquals(0, ReactorWatch.signal(below, read(m), 20, true, false));
        m.field = 10;
        assertEquals(15, ReactorWatch.signal(below, read(m), 20, true, false));
        assertEquals(0, ReactorWatch.signal(below, read(m), 20, false, false), "not loaded: on / off options give 0");
        assertEquals(0, ReactorWatch.signal(full, read(m), 20, true, false));
        m.sat = 100;
        assertEquals(15, ReactorWatch.signal(full, read(m), 20, true, false));
        assertEquals(0, ReactorWatch.signal(drain, read(m), 20, true, false));
        m.fieldIn = 5000;
        assertEquals(15, ReactorWatch.signal(drain, read(m), 20, true, false));
        assertEquals(15, ReactorWatch.signal(alarm, read(m), 20, true, true));
        assertEquals(0, ReactorWatch.signal(0, read(m), 20, true, true), "Off");
        assertEquals(0, ReactorWatch.signal(99, read(m), 20, true, true), "a broken code is Off");
    }

    @Test
    void comparatorReadsTemperature() {
        Mock m = new Mock();
        m.temp = 20;
        assertEquals(0, ReactorWatch.comparator(read(m)));
        m.temp = 10000;
        assertEquals(15, ReactorWatch.comparator(read(m)));
        m.temp = 5010;
        assertEquals(8, ReactorWatch.comparator(read(m)));
        m.temp = 20000;
        assertEquals(15, ReactorWatch.comparator(read(m)));
    }

    @Test
    void shutDownOnlyOnceWhenOnAndAllowed() {
        assertTrue(ReactorWatch.shouldShutDown(true, true, false, true));
        assertFalse(ReactorWatch.shouldShutDown(false, true, false, true), "off by default");
        assertFalse(ReactorWatch.shouldShutDown(true, false, false, true), "only when the alarm turns on");
        assertFalse(ReactorWatch.shouldShutDown(true, true, true, true), "paused alarms do nothing");
        assertFalse(ReactorWatch.shouldShutDown(true, true, false, false), "Draconic would not stop it now");
        Mock m = new Mock();
        m.shutDown();
        m.shutDown();
        assertEquals(1, m.shutdowns);
    }

    @Test
    void fieldLevelOnFirstLink() {
        assertEquals(20, ReactorWatch.fieldLevelOnLink(10, false));
        assertEquals(10, ReactorWatch.fieldLevelOnLink(10, true), "already a reactor: kept");
        assertEquals(35, ReactorWatch.fieldLevelOnLink(35, false), "a level the player set is kept");
        assertEquals("6,512 C", ReactorWatch.temp(6512.4));
    }

    @Test
    void clearNeedsTheMargin() {
        // #650: field alarm 20%, heat 8000 C, fuel 80%; the margin is 2 points (200 C for the heat)
        Mock m = new Mock(); // running, field 50%, fuel 25%
        m.field = 21;
        m.maxField = 100;
        assertFalse(ReactorWatch.clear(ReactorWatch.Alarm.FIELD, read(m), 20, 8000, 80), "21% is not 2 points above 20%");
        m.field = 22;
        assertTrue(ReactorWatch.clear(ReactorWatch.Alarm.FIELD, read(m), 20, 8000, 80));
        m.temp = 7900;
        assertFalse(ReactorWatch.clear(ReactorWatch.Alarm.TEMP, read(m), 20, 8000, 80), "100 C under is not enough");
        m.temp = 7800;
        assertTrue(ReactorWatch.clear(ReactorWatch.Alarm.TEMP, read(m), 20, 8000, 80));
        assertTrue(ReactorWatch.clear(ReactorWatch.Alarm.FUEL, read(m), 20, 8000, 80), "25% is far below 80%");
        assertTrue(ReactorWatch.clear(ReactorWatch.Alarm.FUEL, read(m), 20, 8000, 0), "off is clear");
        assertTrue(ReactorWatch.clear(ReactorWatch.Alarm.CRITICAL, read(m), 20, 8000, 80));
    }
}
