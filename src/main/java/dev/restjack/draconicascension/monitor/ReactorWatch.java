package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneOutput;

/**
 * #15: the Monitor's reactor rules (watch 3), plain Java so unit tests cover them: the state, the alarms, the screen
 * word, the redstone output, the comparator and when "Shut down on alarm" may act. See docs/plans/reactor-support.md.
 */
public final class ReactorWatch {
    private ReactorWatch() {}

    /** Draconic's reactor states, in Draconic's order. */
    public enum State {
        INVALID, COLD, WARMING_UP, RUNNING, STOPPING, COOLING, BEYOND_HOPE;

        /** Draconic's state name; anything unknown reads as INVALID (no structure). */
        public static State of(String name) {
            if (name != null) for (State s : values()) if (s.name().equalsIgnoreCase(name)) return s;
            return INVALID;
        }

        /** The field must hold now: running, stopping, or warming up past 2000 C (Draconic's explosion line). */
        public boolean fieldMatters(double temperature) {
            return this == RUNNING || this == STOPPING || (this == WARMING_UP && temperature >= HOT_LINE);
        }
    }

    /** Draconic's highest temperature, and the line above which an empty field explodes. */
    public static final int MAX_TEMP = 10000, HOT_LINE = 2000;
    /** Defaults: field alarm 20% (set on the first reactor link while the shared level is still at 10%), heat 8000 C. */
    public static final int FIELD_DEFAULT = 20, OLD_ALARM_DEFAULT = 10, TEMP_DEFAULT = 8000;

    /** The reactor alarm conditions. CRITICAL (Draconic's "beyond hope") always counts. */
    public enum Alarm {
        FIELD, TEMP, FUEL, CRITICAL
    }

    /** True while {@code a} is bad. {@code fieldBelow} and {@code fuelAbove} in percent, {@code tempAbove} in C; 0 = off. */
    public static boolean bad(Alarm a, ReactorReading r, int fieldBelow, int tempAbove, int fuelAbove) {
        return switch (a) {
            case FIELD -> fieldBelow > 0 && r.state().fieldMatters(r.temperature()) && r.fieldPct() < fieldBelow;
            case TEMP -> tempAbove > 0 && r.temperature() > tempAbove;
            case FUEL -> fuelAbove > 0 && r.fuelLeft() + r.fuelConverted() > 0 && r.fuelPct() >= fuelAbove;
            case CRITICAL -> r.state() == State.BEYOND_HOPE;
        };
    }

    /**
     * #650: is {@code a} clear of its level by the margin, so its alert may go out again: the field 2 points above its
     * level (or not mattering), the temperature 2% of the scale (200 C) below its level, the fuel 2 points below. An
     * alarm that is off is clear.
     */
    public static boolean clear(Alarm a, ReactorReading r, int fieldBelow, int tempAbove, int fuelAbove) {
        int m = dev.restjack.draconicascension.ui.Alerts.MARGIN_PCT;
        return switch (a) {
            case FIELD -> fieldBelow <= 0 || !r.state().fieldMatters(r.temperature())
                    || dev.restjack.draconicascension.ui.Alerts.clearAbove(r.fieldPct(), fieldBelow, m);
            case TEMP -> tempAbove <= 0 || dev.restjack.draconicascension.ui.Alerts.clearBelow(r.temperature(), tempAbove, MAX_TEMP * m / 100D);
            case FUEL -> fuelAbove <= 0 || r.fuelLeft() + r.fuelConverted() <= 0 || dev.restjack.draconicascension.ui.Alerts.clearBelow(r.fuelPct(), fuelAbove, m);
            case CRITICAL -> !bad(a, r, fieldBelow, tempAbove, fuelAbove);
        };
    }

    /** Any condition bad: the alarm rings. */
    public static boolean ringing(ReactorReading r, int fieldBelow, int tempAbove, int fuelAbove) {
        for (Alarm a : Alarm.values()) if (bad(a, r, fieldBelow, tempAbove, fuelAbove)) return true;
        return false;
    }

    /** The word on the screens, worst first. {@code found}: the reactor's chunk is loaded and the core is there. */
    public static CoreMonitorLogic.Word word(boolean found, ReactorReading r, int fieldBelow, int tempAbove, int fuelAbove, boolean paused) {
        if (!found) return CoreMonitorLogic.Word.NOT_LOADED;
        if (r.state() == State.BEYOND_HOPE) return CoreMonitorLogic.Word.R_CRITICAL;
        if (!paused) {
            if (bad(Alarm.FIELD, r, fieldBelow, tempAbove, fuelAbove)) return CoreMonitorLogic.Word.R_FIELD_LOW;
            if (bad(Alarm.TEMP, r, fieldBelow, tempAbove, fuelAbove)) return CoreMonitorLogic.Word.R_HOT;
            if (bad(Alarm.FUEL, r, fieldBelow, tempAbove, fuelAbove)) return CoreMonitorLogic.Word.ALARM;
        } else if (ringing(r, fieldBelow, tempAbove, fuelAbove)) {
            return CoreMonitorLogic.Word.PAUSED;
        }
        return switch (r.state()) {
            case INVALID -> CoreMonitorLogic.Word.R_NO_STRUCTURE;
            case COLD -> CoreMonitorLogic.Word.R_OFFLINE;
            case WARMING_UP -> CoreMonitorLogic.Word.CHARGING;
            case RUNNING -> CoreMonitorLogic.Word.R_RUNNING;
            case STOPPING -> CoreMonitorLogic.Word.R_STOPPING;
            case COOLING -> CoreMonitorLogic.Word.R_COOLING;
            case BEYOND_HOPE -> CoreMonitorLogic.Word.R_CRITICAL;
        };
    }

    /**
     * The redstone output on a reactor, same saved codes as every Monitor ({@link RedstoneOutput#MONITOR}): Fill level =
     * field strength, On below alarm = field below the alarm level (while the field matters), On while full = saturation
     * full, On while draining = net below 0, On while the alarm rings = any reactor alarm. Not loaded: Fill level keeps
     * its last value, the rest give 0.
     */
    public static int signal(int code, ReactorReading r, int fieldBelow, boolean loaded, boolean ringing) {
        RedstoneOutput.Option o = RedstoneOutput.MONITOR.option(code);
        if (o == RedstoneOutput.FILL_LEVEL) return RedstoneOutput.level(r.fieldPct() / 100D);
        if (!loaded) return 0;
        if (o == RedstoneOutput.ON_BELOW_ALARM) return RedstoneOutput.on(bad(Alarm.FIELD, r, fieldBelow, 0, 0));
        if (o == RedstoneOutput.ON_WHILE_FULL) return RedstoneOutput.on(r.maxSaturation() > 0 && r.saturation() >= r.maxSaturation());
        if (o == RedstoneOutput.ON_WHILE_DRAINING) return RedstoneOutput.on(r.net() < 0);
        if (o == RedstoneOutput.ON_WHILE_ALARM) return RedstoneOutput.on(ringing);
        return 0;
    }

    /** The comparator on a reactor: temperature, 0 cold (20 C or less) to 15 at 10000 C. */
    public static int comparator(ReactorReading r) {
        return RedstoneOutput.level((r.temperature() - 20) / (MAX_TEMP - 20D));
    }

    /**
     * "Shut down on alarm": act once when the alarm turns on ({@code alarmStarted}), only when switched on, the alarms
     * are not paused and Draconic's own Shutdown would do something ({@code canStop}).
     */
    public static boolean shouldShutDown(boolean safetyOn, boolean alarmStarted, boolean paused, boolean canStop) {
        return safetyOn && alarmStarted && !paused && canStop;
    }

    /** The field alarm level a screen gets when it first links a reactor: 20% if the shared level is still at 10%. */
    public static int fieldLevelOnLink(int alarmAt, boolean wasReactor) {
        return !wasReactor && alarmAt == OLD_ALARM_DEFAULT ? FIELD_DEFAULT : alarmAt;
    }

    /** "6,512 C" style temperature for screens and alerts. */
    public static String temp(double c) {
        return NumberFormat.full(Math.round(c)) + " C";
    }
}
