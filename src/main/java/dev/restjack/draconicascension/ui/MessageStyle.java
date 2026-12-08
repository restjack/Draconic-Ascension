package dev.restjack.draconicascension.ui;

/**
 * Where a screen shows what a click did (#130, with the status box of #101): short pop-up hints, a fixed status line,
 * or both. One choice per player for every DA screen, kept in the client file ({@code [screens] messages}). One of the
 * two always shows: turning one off turns the other on (the owner, 2026-12-05: a click always answers somewhere).
 * <p>
 * Screens with a pop-up (the Rift Vault today) follow it. Screens with a status box always keep the box, because it
 * also shows the block's state; their click message stays on its top line.
 * <p>
 * Plain Java (no Minecraft classes), unit tested.
 */
public enum MessageStyle {
    /** Pop-up hints only (the default, the Vault's old default). */
    POPUP(false, true),
    /** The status line only. */
    LINE(true, false),
    /** Both. */
    BOTH(true, true);

    private final boolean line, popup;

    MessageStyle(boolean line, boolean popup) {
        this.line = line;
        this.popup = popup;
    }

    public static final MessageStyle DEFAULT = POPUP;

    /** Does the status line show. */
    public boolean line() {
        return line;
    }

    /** Do pop-up hints show. */
    public boolean popup() {
        return popup;
    }

    /** The style for two switches; both off reads as pop-ups (one always shows). */
    public static MessageStyle of(boolean line, boolean popup) {
        if (line && popup) return BOTH;
        return line ? LINE : POPUP;
    }

    /** The status line switched on or off; off turns the pop-ups on. */
    public MessageStyle withLine(boolean on) {
        return on ? of(true, popup) : POPUP;
    }

    /** The pop-ups switched on or off; off turns the status line on. */
    public MessageStyle withPopup(boolean on) {
        return on ? of(line, true) : LINE;
    }
}
