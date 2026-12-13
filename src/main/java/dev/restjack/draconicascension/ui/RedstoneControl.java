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
 * A block may add its <b>own modes</b> next to the shared ones ({@link Extra}, #122): the Celestial Manipulator's
 * Off / Pulse / Strength / Night ({@link #withOwn}). Its own modes keep its own words and saved ints; the cycle, the
 * load check, the tooltip and the Jade line stay shared. {@link #runs} is false for them: the block acts on them itself.
 * <p>
 * #482: the shared <b>Control</b> side tab. A left click opens the Control panel ({@code ControlPanel}: the modes as list
 * rows, the state, the signal), a right click still steps the mode. {@link #state} is the panel's state line, {@link #red}
 * turns the tab red (only while it waits for redstone: Always off is the player's choice, not a stop), {@link #tabIcon} is
 * the tab's icon, {@link #byKey} the 1-9 keys and {@link #delta} the steps from one mode to a picked one (each block's
 * own step message carries it, so the saved ints and the server checks stay as they were).
 * <p>
 * Plain Java (no Minecraft classes), like {@link KeyHints}: blocks, the server and unit tests use it.
 */
public final class RedstoneControl {
    /** One entry on a block's redstone button: a shared {@link Mode} or the block's own {@link Extra} (#122). */
    public sealed interface Choice permits Mode, Extra {
        /** Short id ("with_signal", "strength"). */
        String id();

        /** The shown word's lang key. */
        String key();

        /** The 16 px icon under {@code textures/gui/}, or null when there is none (a block's own mode shows its word). */
        String sprite();
    }

    /**
     * A block's own mode (#122): its id, the lang key of its word and of its grey info line (null for none). It has no
     * shared icon, so the block's button shows the word.
     */
    public record Extra(String id, String key, String info) implements Choice {
        @Override
        public String sprite() {
            return null;
        }
    }

    /** The modes, in the order the cycle button shows them. */
    public enum Mode implements Choice {
        /** Ignores redstone (was Ignore, Ignored, Ignore redstone). */
        ALWAYS_ON("always_on", UiIcons.CONTROL_ON),
        /** Runs only with a signal (was Signal, Run when / while powered, On with a signal). */
        WITH_SIGNAL("with_signal", UiIcons.CONTROL_WITH),
        /** Runs only without a signal (was No signal, Stop when powered, Run while not powered, On without a signal). */
        WITHOUT_SIGNAL("without_signal", UiIcons.CONTROL_WITHOUT),
        /** Never runs. */
        ALWAYS_OFF("always_off", UiIcons.CONTROL_OFF),
        /** One job per pulse (a signal turning on); only blocks that run one job at a time. */
        PULSE("pulse", UiIcons.REDSTONE_PULSE);

        /** Short id, as the lang keys and the Jade data use it. */
        public final String id;
        private final UiIcons sprite;

        Mode(String id, UiIcons sprite) {
            this.id = id;
            this.sprite = sprite;
        }

        @Override
        public String id() {
            return id;
        }

        /** The shown word's lang key: "Always on", "With signal", ... */
        @Override
        public String key() {
            return WORD_PREFIX + id;
        }

        /**
         * The 16 px icon, a path under {@code textures/gui/} (the shared sheet, {@link UiIcons}). #488: the Control set
         * (power sign, lit torch, unlit torch, crossed power sign; Pulse keeps its own), the same on the Control tab,
         * the panel's rows and every other place a mode shows its icon.
         */
        @Override
        public String sprite() {
            return sprite.sprite();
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

    private final Choice[] byCode;
    private final List<Choice> shown;

    /** {@code byCode[i]} is the mode the saved int {@code i} means. Code 0 must be Always on (the default). */
    public RedstoneControl(Mode... byCode) {
        this((Choice[]) byCode);
    }

    private RedstoneControl(Choice[] byCode) {
        if (byCode.length == 0) throw new IllegalArgumentException("no modes");
        if (Arrays.stream(byCode).map(Choice::id).distinct().count() != byCode.length) throw new IllegalArgumentException("a mode listed twice");
        if (byCode[0] instanceof Mode m && m != Mode.ALWAYS_ON) throw new IllegalArgumentException("code 0 must be Always on or the block's own default");
        this.byCode = byCode.clone();
        // shown order: the default (code 0), then the shared modes in the shared order, then the block's own in code order
        List<Choice> s = new ArrayList<>();
        s.add(byCode[0]);
        List<Mode> shared = new ArrayList<>();
        for (int i = 1; i < byCode.length; i++) if (byCode[i] instanceof Mode m) shared.add(m);
        shared.sort(null);
        s.addAll(shared);
        for (int i = 1; i < byCode.length; i++) if (byCode[i] instanceof Extra) s.add(byCode[i]);
        this.shown = List.copyOf(s);
    }

    /**
     * A block with its own modes (#122). {@code byCode[i]} is what the saved int {@code i} means: shared modes and the
     * block's {@link Extra}s mixed. Code 0 is the default: Always on, or the block's own "redstone does nothing" mode.
     */
    public static RedstoneControl withOwn(Choice... byCode) {
        return new RedstoneControl(byCode);
    }

    /** How many modes this block offers. */
    public int size() {
        return byCode.length;
    }

    /** The shared modes this block offers, in the shown order (its own modes: {@link #choices}). */
    public List<Mode> modes() {
        List<Mode> out = new ArrayList<>();
        for (Choice c : shown) if (c instanceof Mode m) out.add(m);
        return out;
    }

    /** Every mode, shared and the block's own, in the shown order. */
    public List<Choice> choices() {
        return shown;
    }

    public boolean has(Choice m) {
        return shown.contains(m);
    }

    /** A saved int, made safe: kept when valid, anything else (a broken save) loads as the default (0). */
    public int load(int saved) {
        return Migrations.setting(saved, byCode.length, 0);
    }

    /** The shared mode a saved int means (broken values read as code 0); null when it is the block's own mode. */
    public Mode mode(int code) {
        return byCode[load(code)] instanceof Mode m ? m : null;
    }

    /** What a saved int means, shared or the block's own (broken values read as code 0). */
    public Choice choice(int code) {
        return byCode[load(code)];
    }

    /** True for code 0 (and broken values): the default, which Jade does not mention. */
    public boolean isDefault(int code) {
        return load(code) == 0;
    }

    /** The int to save for a mode; -1 when this block does not offer it. */
    public int code(Choice m) {
        for (int i = 0; i < byCode.length; i++) if (byCode[i].equals(m)) return i;
        return -1;
    }

    /** The code {@code steps} places on in the shown order: 1 = next (click), -1 = back (right-click). Wraps around. */
    public int step(int code, int steps) {
        int at = shown.indexOf(choice(code));
        return code(shown.get(Math.floorMod(at + steps, shown.size())));
    }

    // ------------------------------------------------------------------ #482: the Control panel and tab

    /** What the control does to the block now: the Control panel's state line and the tab's colour (#482). */
    public enum State {
        /** The control lets it run (the block may still idle for its own reason: its status line says so). */
        RUNNING("running", StatusState.WORKING),
        /** With signal / Without signal and the signal is the wrong way: the control stops it, the tab turns red. */
        WAITING("waiting", StatusState.WAITING),
        /** Always off: the player stopped it on purpose (not red). */
        OFF("off", StatusState.STOPPED),
        /** Pulse or a block's own mode: the block acts on redstone itself. */
        OWN("own", StatusState.WORKING);

        /** Short id, as the lang keys use it. */
        public final String id;
        /** The status colour and icon (tick, hourglass, cross). */
        public final StatusState status;

        State(String id, StatusState status) {
            this.id = id;
            this.status = status;
        }

        /** The state word: "Running", "Waiting for redstone", "Off", "Own redstone mode". */
        public String key() {
            return CONTROL + ".state." + id;
        }
    }

    /** "Control": the side tab's and the panel's name. */
    public static final String CONTROL = "ui.draconicascension.control";

    /** The control's state for a saved int and the signal strength the block gets now (0-15). */
    public State state(int code, int signal) {
        Choice c = choice(code);
        if (!(c instanceof Mode m) || m == Mode.PULSE) return State.OWN;
        if (m == Mode.ALWAYS_OFF) return State.OFF;
        return runs(m, signal > 0) ? State.RUNNING : State.WAITING;
    }

    /** True when the Control tab turns red: only while the control is what stops the block (waiting for redstone). */
    public boolean red(int code, int signal) {
        return state(code, signal) == State.WAITING;
    }

    /**
     * #488: true when the control stops the block now (Off or Waiting for redstone). A screen's status line asks this
     * first, with the same mode and signal as the Control tab and panel, so the three never disagree.
     */
    public boolean stops(int code, int signal) {
        State s = state(code, signal);
        return s == State.OFF || s == State.WAITING;
    }

    /**
     * The reason under the state ("Needs a signal", "Set to Always off"); for Pulse and a block's own mode, its info
     * line (or its word when it has none).
     */
    public String reasonKey(int code, int signal) {
        Choice c = choice(code);
        if (c instanceof Extra e) return e.info() != null ? e.info() : e.key();
        boolean sig = signal > 0;
        return CONTROL + ".why." + switch ((Mode) c) {
            case ALWAYS_ON -> "always_on";
            case WITH_SIGNAL -> sig ? "has_signal" : "needs_signal";
            case WITHOUT_SIGNAL -> sig ? "needs_no_signal" : "no_signal";
            case ALWAYS_OFF -> "always_off";
            case PULSE -> "pulse";
        };
    }

    /**
     * The block's status line while the control stops it ("Off (Always off)", "Waiting for redstone (needs a signal)");
     * null while it may run.
     */
    public String idleKey(int code, int signal) {
        return switch (state(code, signal)) {
            case OFF -> CONTROL + ".idle.off";
            case WAITING -> CONTROL + ".idle." + (mode(code) == Mode.WITH_SIGNAL ? "needs_signal" : "needs_no_signal");
            default -> null;
        };
    }

    /**
     * #487: the status line words for a block whose server says the control stops it now ("redstone" in its status),
     * from the mode alone: "Off (Always off)", "Waiting for redstone (needs a signal)" or "(needs no signal)". The
     * screen, Jade and the HUD then say what the Control panel says, even when the client's signal lags a tick. Always
     * on, Pulse and a block's own modes never stop it this way: they read as waiting for a signal.
     */
    public String stopKey(int code) {
        Choice c = choice(code);
        if (c == Mode.ALWAYS_OFF) return CONTROL + ".idle.off";
        return CONTROL + ".idle." + (c == Mode.WITHOUT_SIGNAL ? "needs_no_signal" : "needs_signal");
    }

    /** #487: the colour of {@link #stopKey}: red (stopped) for Always off, amber (waiting) for the rest. */
    public StatusState stopState(int code) {
        return choice(code) == Mode.ALWAYS_OFF ? StatusState.STOPPED : StatusState.WAITING;
    }

    /** #487: {@link #stopKey} with its colour, as a status box line. */
    public StatusLine stopLine(int code) {
        return StatusLine.of(stopState(code), stopKey(code));
    }

    /** The Control tab's icon (a path under {@code textures/gui/}): the mode's own icon; a block's own mode: the redstone icon. */
    public static String tabIcon(Choice c) {
        // #488: the tab and the panel's rows show the same icon (the mode's own, Mode#sprite)
        return c instanceof Mode m ? m.sprite() : UiIcons.REDSTONE.sprite();
    }

    /** The code of the panel's row {@code n} (1 = the top row: the 1-9 keys); -1 when there is no such row. */
    public int byKey(int n) {
        return n >= 1 && n <= shown.size() ? code(shown.get(n - 1)) : -1;
    }

    /**
     * How many {@link #step steps} lead from the code {@code from} to the code {@code to} in the shown order (0 when
     * it is the same mode): a pick in the panel is sent as one step message of this size.
     */
    public int delta(int from, int to) {
        return shown.indexOf(choice(to)) - shown.indexOf(choice(from));
    }

    /** True when a block with this code may run now. Pulse and a block's own modes: false, the block acts itself. */
    public boolean runs(int code, boolean signal) {
        return choice(code) instanceof Mode m && runs(m, signal);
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
