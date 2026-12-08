package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Sides picker (#87): what one side of a block does. Off / In / Out / Both are the same four states on every block,
 * with the same words, colours and arrows (STYLE-GUIDE section 3, "Sides"). In = things go into the block on this side,
 * Out = the block gives things out on this side.
 * <p>
 * One instance is one block's table: which state each <b>saved int</b> means. A saved int never changes meaning (owner
 * rule 7): the Rift Crystal keeps 0 off / 1 push / 2 pull, the Compact Core 0 in / 1 out / 2 off, and so on. The
 * picker always cycles in the same order (Off, In, Out, Both, skipping states a block does not offer), so right-click
 * goes back the same way everywhere.
 * <p>
 * Plain Java (no Minecraft classes), like {@link RedstoneControl}. The client part is {@code SidesPicker}.
 */
public final class SideControl {
    /** The states, in the order the picker cycles through them. */
    public enum Mode {
        /** Nothing goes in or out. */
        OFF("off", UiIcons.SIDE_OFF, 0xFF8A8A8A),
        /** Things go into the block (was Pull, Input, Insert). */
        IN("in", UiIcons.SIDE_IN, 0xFF3F8FE6),
        /** The block gives things out (was Push, Output, Extract, Sends power). */
        OUT("out", UiIcons.SIDE_OUT, 0xFFE6952F),
        /** Both ways. */
        BOTH("both", UiIcons.SIDE_BOTH, 0xFF46B35A);

        /** Short id, as the lang keys use it. */
        public final String id;
        private final UiIcons sprite;
        /** Arrow, legend and list colour (ARGB), the Rift Vault's: grey, blue, orange, green. */
        public final int colour;

        Mode(String id, UiIcons sprite, int colour) {
            this.id = id;
            this.sprite = sprite;
            this.colour = colour;
        }

        /** The shown word's lang key: "Off", "In", "Out", "Both". */
        public String key() {
            return WORD_PREFIX + id;
        }

        /** The plain meaning's lang key ("Takes in from this side"), for blocks with no line of their own. */
        public String infoKey() {
            return WORD_PREFIX + id + ".info";
        }

        /** The 16 px icon, a path under {@code textures/gui/} (STYLE-GUIDE section 2, {@code ui/side_*}). */
        public String sprite() {
            return sprite.sprite();
        }

        /** Things may go in on this side. */
        public boolean in() {
            return this == IN || this == BOTH;
        }

        /** Things may go out on this side. */
        public boolean out() {
            return this == OUT || this == BOTH;
        }
    }

    /** "Sides": tooltip title, the open-picker button. */
    public static final String LABEL = "ui.draconicascension.sides";
    /** Prefix of each state's word. */
    public static final String WORD_PREFIX = "ui.draconicascension.side.";

    /** Rift Vault: 0 off, 1 insert, 2 extract, 3 both. */
    public static final SideControl VAULT = new SideControl(Mode.OFF, Mode.IN, Mode.OUT, Mode.BOTH);
    /** Rift Crystal (and the Creative and Void crystals): 0 off, 1 push (Out), 2 pull (In). */
    public static final SideControl RIFT = new SideControl(Mode.OFF, Mode.OUT, Mode.IN);
    /** Compact Energy Core: 0 in (the default), 1 out, 2 off. */
    public static final SideControl CORE = new SideControl(Mode.IN, Mode.OUT, Mode.OFF);
    /** One switch per side, off or out (0 / 1, or a set bit): Rift Magnet push faces, Solar Crystal output faces. */
    public static final SideControl OUT_ONLY = new SideControl(Mode.OFF, Mode.OUT);

    private final Mode[] byCode;
    private final List<Mode> shown;

    /** {@code byCode[i]} is the state the saved int {@code i} means. Code 0 is what a broken value loads as. */
    public SideControl(Mode... byCode) {
        if (byCode.length < 2) throw new IllegalArgumentException("a side needs at least two states");
        if (Arrays.stream(byCode).distinct().count() != byCode.length) throw new IllegalArgumentException("a state listed twice");
        this.byCode = byCode.clone();
        List<Mode> s = new ArrayList<>();
        for (Mode m : Mode.values()) if (offers(m)) s.add(m);
        this.shown = List.copyOf(s);
    }

    /** The states this block offers, in cycle order (Off, In, Out, Both). */
    public List<Mode> modes() {
        return shown;
    }

    public boolean offers(Mode m) {
        for (Mode b : byCode) if (b == m) return true;
        return false;
    }

    /** A saved int read back: itself when valid, else 0. */
    public int load(int saved) {
        return saved >= 0 && saved < byCode.length ? saved : 0;
    }

    /** The state a saved int means (a broken one: code 0's). */
    public Mode mode(int code) {
        return byCode[load(code)];
    }

    /** The saved int of a state; -1 if this block does not offer it. */
    public int code(Mode m) {
        for (int i = 0; i < byCode.length; i++) if (byCode[i] == m) return i;
        return -1;
    }

    /** Click (next) or right-click ({@code back}): the code of the next state in the cycle. */
    public int next(int code, boolean back) {
        int i = shown.indexOf(mode(code));
        return code(shown.get(Math.floorMod(i + (back ? -1 : 1), shown.size())));
    }

    /** How many sides of {@code codes} are in each state, by {@code Mode.ordinal()}. */
    public int[] count(int[] codes) {
        int[] n = new int[Mode.values().length];
        if (codes != null) for (int c : codes) n[mode(c).ordinal()]++;
        return n;
    }
}
