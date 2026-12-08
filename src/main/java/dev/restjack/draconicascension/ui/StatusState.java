package dev.restjack.draconicascension.ui;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Status box state (#101): what a block is doing, in one of three colours. <b>Green = working, amber = waiting, red =
 * stopped</b> (STYLE-GUIDE section 1, "Status box"). The status line says the state first and the reason in brackets:
 * "Buffer empty (nothing feeds it)". The client part that draws it is {@link StatusBox}.
 * <p>
 * Where the reason lives on the server, the server picks the state too and sends it next to the reason under
 * {@link #JSON} ({@link #id}); the screen reads it with {@link #of(String, StatusState)}.
 * <p>
 * Never colour alone (#102): wherever a state colour shows, its {@link #icon} (or its {@link #key word}) shows with it, so a
 * player who can't tell the colours apart still reads the state. {@code StatusBox.paint} and {@code StatusBox.prefixed}
 * put the icon in front of the line; {@code StatusColourTest} checks no screen uses the colour without them.
 * <p>
 * Plain Java (no Minecraft classes): the server, blocks and unit tests use it.
 */
public enum StatusState {
    /** Doing its job (moving power, open, running). */
    WORKING("working", 0x55FF55, 0x00AA00),
    /** Can run but has nothing to do yet, or waits on something outside (no input, buffer full, loading). */
    WAITING("waiting", 0xFFAA00, 0xB06000),
    /** Can't run until the player changes something (switched off, no access, redstone, no power). */
    STOPPED("stopped", 0xFF5555, 0xAA0000);

    /** The key a server message uses for the state ("ss": "working"). */
    public static final String JSON = "ss";
    /** Prefix of each state's word ("Working", "Waiting", "Stopped"); for tooltips and #102. */
    public static final String WORD_PREFIX = "ui.draconicascension.status.";

    /** Short id, as the JSON and the lang keys use it. */
    public final String id;
    private final int dark, light;

    StatusState(String id, int dark, int light) {
        this.id = id;
        this.dark = dark;
        this.light = light;
    }

    /** Text colour (0xRRGGBB) that stays readable on the status box: dark theme GREEN / GOLD / RED, light DARK_GREEN / amber / DARK_RED. */
    public int colour(boolean darkTheme) {
        return darkTheme ? dark : light;
    }

    /** The state's word lang key. */
    public String key() {
        return WORD_PREFIX + id;
    }

    /**
     * The lang key of the state's icon (#102): one text sign that differs in shape, not only colour: a tick (working),
     * an hourglass (waiting), a cross (stopped). The status line starts with it.
     */
    public String icon() {
        return WORD_PREFIX + "icon." + id;
    }

    /** Working when on, stopped when off: for blocks that are either running or switched off. */
    public static StatusState on(boolean on) {
        return on ? WORKING : STOPPED;
    }

    /** The more serious of two states (stopped over waiting over working). */
    public StatusState worst(StatusState other) {
        return other.ordinal() > ordinal() ? other : this;
    }

    /** The state with this id; {@code fallback} for null or an unknown id (older data, a screen export). */
    public static StatusState of(@Nullable String id, StatusState fallback) {
        if (id == null) return fallback;
        for (StatusState s : values()) if (s.id.equals(id.toLowerCase(Locale.ROOT))) return s;
        return fallback;
    }
}
