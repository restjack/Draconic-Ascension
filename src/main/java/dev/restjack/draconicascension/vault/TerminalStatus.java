package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

/**
 * The Vault Terminal's status line on its list screen (#119, #101): its power draw while it works, no power, and the
 * 8-block limit. The server closes a screen the terminal opened, and ignores the list's clicks, once the player is more
 * than {@link #REACH} blocks from it; from {@link #NEAR} blocks the line warns first.
 * <p>
 * Plain Java (no Minecraft classes), so unit tests can check it.
 */
public final class TerminalStatus {
    private TerminalStatus() {}

    /** How far (blocks, to the block's centre) a player may be from the terminal to use it. */
    public static final double REACH = 8;
    public static final double REACH_SQ = REACH * REACH;
    /** From here on the line warns that the limit is near. */
    public static final double NEAR = 6.5;

    private static final String K = "screen.draconicascension.rift_list.status.";

    /**
     * The line for a terminal with {@code stored} OP, {@code use} OP/t per open screen, and the player {@code distSq}
     * (squared blocks) from its centre. No power wins over the distance (walking back does not help then).
     */
    public static StatusLine of(long stored, long use, double distSq) {
        if (stored < Math.max(1, use)) return StatusLine.of(StatusState.STOPPED, K + "no_power");
        StatusLine far = distance(distSq);
        if (far != null) return far;
        return StatusLine.of(StatusState.WORKING, K + "ready", NumberFormat.shortNum(Math.max(0, use)));
    }

    /**
     * The 8-block part alone: "too far" past {@link #REACH}, "near the limit" past {@link #NEAR}, else null. The vault
     * screen a terminal opened shows it too (#176), since the server closes that screen at the limit as well.
     */
    public static StatusLine distance(double distSq) {
        if (distSq > REACH_SQ) return StatusLine.of(StatusState.STOPPED, K + "too_far", (long) REACH);
        if (distSq > NEAR * NEAR) return StatusLine.of(StatusState.WAITING, K + "near", (long) REACH);
        return null;
    }
}
