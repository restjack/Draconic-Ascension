package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.Migrations;

import java.util.Arrays;
import java.util.List;

/**
 * Redstone output (#98, built in #123): what the block gives out, a separate picker from {@link RedstoneControl}.
 * Words: STYLE-GUIDE section 3, "Redstone output".
 * <ul>
 *     <li>The first option is always <b>Off</b> (saved int 0, the default).</li>
 *     <li>A 0-15 strength is "<i>thing</i> level" ({@link #FILL_LEVEL}); on / off options are "On while <i>state</i>"
 *     or "On below <i>limit</i>" ({@link #ON_WHILE_FULL}, {@link #ON_BELOW_ALARM}, ...).</li>
 *     <li>One instance is one block's table: which option each <b>saved int</b> means. A saved int never changes
 *     meaning (owner rule 7); read saved ints through {@link #load}, so a broken value loads as Off.</li>
 * </ul>
 * The model is the Core Monitor's list ({@link #MONITOR}): Off / Fill level / On below alarm / On while full / On while
 * draining, the same ints it saved before #123. The Monitor family (#107, the Rift Meter joining it) adds its options
 * here as more {@link Option}s. A block with its own option makes one with {@link #own}. Tables since #148:
 * {@code CatalystLogic.OUTPUT} (Crystal Network Monitor), {@code RiftLogic.ALARM_OUTPUT} (Rift Meter alarm, saved as its
 * old boolean) and {@code PedestalLogic.OUTPUT} (Portal Pedestal, nothing to set).
 * <p>
 * Plain Java (no Minecraft classes): blocks, the server and unit tests use it. Screens show the words with
 * {@code Component.translatable(option.key())} and the info line under it.
 */
public final class RedstoneOutput {
    /**
     * One choice: short id, the lang key of its word ("Fill level"), the lang key of its grey info line (what the
     * signal means), and whether it is a 0-15 level (true) or on / off (false).
     */
    public record Option(String id, String key, String info, boolean level) {}

    /** "Redstone output": the picker's title and tooltip title. */
    public static final String LABEL = "ui.draconicascension.redstone_output";
    /** "Redstone output: %s": status line and chat after a pick. */
    public static final String LINE = "ui.draconicascension.redstone_output.line";
    /** "Signal now: %s": the strength the block gives out right now. */
    public static final String NOW = "ui.draconicascension.redstone_output.now";

    /** No signal (always the first option). */
    public static final Option OFF = new Option("off", "ui.draconicascension.redstone_output.off",
            "ui.draconicascension.redstone_output.off.info", false);
    /** 0 when empty to 15 when full. */
    public static final Option FILL_LEVEL = new Option("fill_level", "ui.draconicascension.redstone_output.fill_level",
            "ui.draconicascension.redstone_output.fill_level.info", true);
    /** 15 while the fill is below the alarm level. */
    public static final Option ON_BELOW_ALARM = new Option("on_below_alarm", "ui.draconicascension.redstone_output.on_below_alarm",
            "ui.draconicascension.redstone_output.on_below_alarm.info", false);
    /** 15 while full. */
    public static final Option ON_WHILE_FULL = new Option("on_while_full", "ui.draconicascension.redstone_output.on_while_full",
            "ui.draconicascension.redstone_output.on_while_full.info", false);
    /** 15 while more goes out than comes in. */
    public static final Option ON_WHILE_DRAINING = new Option("on_while_draining", "ui.draconicascension.redstone_output.on_while_draining",
            "ui.draconicascension.redstone_output.on_while_draining.info", false);
    /** 15 while any of the block's alarms rings (#107: the Rift Meter's alarm output, now the Monitor's). */
    public static final Option ON_WHILE_ALARM = new Option("on_while_alarm", "ui.draconicascension.redstone_output.on_while_alarm",
            "ui.draconicascension.redstone_output.on_while_alarm.info", false);

    /**
     * The Monitor's table (Core Monitor before #107): saved 0 Off, 1 Fill level, 2 On below alarm, 3 On while full,
     * 4 On while draining, and since #107 5 On while the alarm rings (the old Rift Meter's alarm output). The same
     * table for every kind it watches.
     */
    public static final RedstoneOutput MONITOR = new RedstoneOutput(OFF, FILL_LEVEL, ON_BELOW_ALARM, ON_WHILE_FULL, ON_WHILE_DRAINING, ON_WHILE_ALARM);

    /** Strongest signal. */
    public static final int MAX = 15;

    private final Option[] byCode;

    /** {@code byCode[i]} is the option the saved int {@code i} means. Code 0 must be {@link #OFF}. */
    public RedstoneOutput(Option... byCode) {
        if (byCode.length == 0 || !byCode[0].equals(OFF)) throw new IllegalArgumentException("code 0 must be Off");
        if (Arrays.stream(byCode).map(Option::id).distinct().count() != byCode.length) throw new IllegalArgumentException("an option listed twice");
        this.byCode = byCode.clone();
    }

    /** A block's own option (its own word and info line). */
    public static Option own(String id, String key, String info, boolean level) {
        return new Option(id, key, info, level);
    }

    /** How many options this block offers. */
    public int size() {
        return byCode.length;
    }

    /** Every option, in saved-int order (the order the picker lists them). */
    public List<Option> options() {
        return List.of(byCode);
    }

    /** A saved int, made safe: kept when valid, anything else (a broken save) loads as Off (0). */
    public int load(int saved) {
        return Migrations.setting(saved, byCode.length, 0);
    }

    /** What a saved int means (broken values read as Off). */
    public Option option(int code) {
        return byCode[load(code)];
    }

    /** The int to save for an option; -1 when this block does not offer it. */
    public int code(Option o) {
        for (int i = 0; i < byCode.length; i++) if (byCode[i].equals(o)) return i;
        return -1;
    }

    /** True for Off (and broken values). */
    public boolean isOff(int code) {
        return load(code) == 0;
    }

    /** The code {@code steps} places on: 1 = next (click), -1 = back (right-click). Wraps around. */
    public int step(int code, int steps) {
        return Math.floorMod(load(code) + steps, byCode.length);
    }

    /** A 0-15 level for a fraction (0 = empty, 1 = full), rounded to the nearest step; out of range is clamped. */
    public static int level(double fraction) {
        if (Double.isNaN(fraction)) return 0;
        return (int) Math.round(Math.max(0, Math.min(1, fraction)) * MAX);
    }

    /** 15 when {@code on}, else 0. */
    public static int on(boolean on) {
        return on ? MAX : 0;
    }
}
