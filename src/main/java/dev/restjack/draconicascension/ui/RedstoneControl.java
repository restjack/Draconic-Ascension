package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.Migrations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Redstone control (#98): what an incoming signal does. Always on / With signal / Without signal / Always off, plus
 * Pulse on blocks that run one job at a time. A cycle button: click = next, right-click = back, the icon shows the
 * mode. Words: STYLE-GUIDE section 3, "Redstone control". The client button is {@code RedstoneButton}.
 * <p>
 * One instance is one block's table: which mode each <b>saved int</b> means. A saved int never changes meaning (owner
 * rule 7, {@code docs/ui/MIGRATIONS.md}): blocks that had Ignore / Signal / No signal (0, 1, 2) keep them and get
 * Always off as the new 3 ({@link #STANDARD}); the Fusion Conductor keeps Pulse at 3 and gets Always off as 4
 * ({@link #CONDUCTOR}). Read saved ints through {@link #load}, so a broken value loads as Always on.
 * <p>
 * Plain Java (no Minecraft classes), like {@link KeyHints}: blocks, the server and unit tests use it.
 */
public final class RedstoneControl {
    /** The modes, in the order the cycle button shows them. */
    public enum Mode {
        /** Ignores redstone (was Ignore, Ignored, Ignore redstone). */
        ALWAYS_ON("always_on", "redstone_always"),
        /** Runs only with a signal (was Signal, Run when / while powered, On with a signal). */
        WITH_SIGNAL("with_signal", "redstone_high"),
        /** Runs only without a signal (was No signal, Stop when powered, Run while not powered, On without a signal). */
        WITHOUT_SIGNAL("without_signal", "redstone_low"),
        /** Never runs. */
        ALWAYS_OFF("always_off", "redstone_never"),
        /** One job per pulse (a signal turning on); only blocks that run one job at a time. */
        PULSE("pulse", "redstone_pulse");

        /** Short id, as the lang keys and the Jade data use it. */
        public final String id;
        private final String sprite;

        Mode(String id, String sprite) {
            this.id = id;
            this.sprite = sprite;
        }

        /** The shown word's lang key: "Always on", "With signal", ... */
        public String key() {
            return WORD_PREFIX + id;
        }

        /** The 16 px icon, a path under {@code textures/gui/} (STYLE-GUIDE section 2). */
        public String sprite() {
            return "ui/" + sprite;
        }
    }

    /** "Redstone": the tooltip title. */
    public static final String LABEL = "ui.draconicascension.redstone";
    /** "Redstone: %s": status line, Jade, chat. */
    public static final String LINE = "ui.draconicascension.redstone.line";
    /** Prefix of each mode's word. */
    public static final String WORD_PREFIX = "ui.draconicascension.redstone.";
    /** "One job per pulse": the info line under Pulse. */
    public static final String PULSE_INFO = "ui.draconicascension.redstone.pulse.info";

    /** Field, Ward, Solar, Rift Crystal, Rift devices, Compact Core, Rift Magnet, Compact Generator, Mob Grinder. */
    public static final RedstoneControl STANDARD = new RedstoneControl(Mode.ALWAYS_ON, Mode.WITH_SIGNAL, Mode.WITHOUT_SIGNAL, Mode.ALWAYS_OFF);
    /**
     * Decorative lights (#129): Crystal Light, Rift Lamp, Crystal Lantern. "Runs" means "is lit". No Always off: a dark
     * decoration is one you break. The block state keeps the mode by name ({@code mode=with_signal}), not by int.
     */
    public static final RedstoneControl LIGHT = new RedstoneControl(Mode.ALWAYS_ON, Mode.WITH_SIGNAL, Mode.WITHOUT_SIGNAL);
    /** Fusion Conductor: its saved 3 was "One craft per pulse" before #98, so Always off is the new 4. */
    public static final RedstoneControl CONDUCTOR = new RedstoneControl(Mode.ALWAYS_ON, Mode.WITH_SIGNAL, Mode.WITHOUT_SIGNAL, Mode.PULSE, Mode.ALWAYS_OFF);

    private final Mode[] byCode;
    private final List<Mode> shown;

    /** {@code byCode[i]} is the mode the saved int {@code i} means. Code 0 must be Always on (the default). */
    public RedstoneControl(Mode... byCode) {
        if (byCode.length == 0 || byCode[0] != Mode.ALWAYS_ON) throw new IllegalArgumentException("code 0 must be Always on");
        if (Arrays.stream(byCode).distinct().count() != byCode.length) throw new IllegalArgumentException("a mode listed twice");
        this.byCode = byCode.clone();
        List<Mode> s = new ArrayList<>(Arrays.asList(byCode));
        s.sort(null);
        this.shown = List.copyOf(s);
    }

    /** How many modes this block offers. */
    public int size() {
        return byCode.length;
    }

    /** The modes in the shown order. */
    public List<Mode> modes() {
        return shown;
    }

    public boolean has(Mode m) {
        return shown.contains(m);
    }

    /** A saved int, made safe: kept when valid, anything else (a broken save) loads as Always on (0). */
    public int load(int saved) {
        return Migrations.setting(saved, byCode.length, 0);
    }

    /** The mode a saved int means (broken values read as Always on). */
    public Mode mode(int code) {
        return byCode[load(code)];
    }

    /** The int to save for a mode; -1 when this block does not offer it. */
    public int code(Mode m) {
        for (int i = 0; i < byCode.length; i++) if (byCode[i] == m) return i;
        return -1;
    }

    /** The code {@code steps} places on in the shown order: 1 = next (click), -1 = back (right-click). Wraps around. */
    public int step(int code, int steps) {
        int at = shown.indexOf(mode(code));
        return code(shown.get(Math.floorMod(at + steps, shown.size())));
    }

    /** True when a block with this code may run now. Pulse: false, the block counts pulses itself. */
    public boolean runs(int code, boolean signal) {
        return runs(mode(code), signal);
    }

    /** True when a block in this mode may run now. Pulse: false, the block counts pulses itself. */
    public static boolean runs(Mode m, boolean signal) {
        return switch (m) {
            case ALWAYS_ON -> true;
            case WITH_SIGNAL -> signal;
            case WITHOUT_SIGNAL -> !signal;
            case ALWAYS_OFF, PULSE -> false;
        };
    }
}
