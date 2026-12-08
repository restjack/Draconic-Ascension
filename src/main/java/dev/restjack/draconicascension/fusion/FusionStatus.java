package dev.restjack.draconicascension.fusion;

import dev.restjack.draconicascension.ui.StatusState;

/**
 * The Fusion Conductor's status box state (#101, #156). The conductor's tile picks it on the server from its status
 * text's lang key and syncs it under {@link StatusState#JSON} ("ss"), like the Rift Crystal; the screen paints the
 * status text in that state's colour.
 * <p>
 * Plain Java (no Minecraft classes): unit tested.
 */
public final class FusionStatus {
    private FusionStatus() {}

    /** Prefix of the conductor's own status keys ("fusion_conductor.draconicevolution.waiting"). */
    public static final String PREFIX = "fusion_conductor.draconicevolution.";

    /**
     * The state of a status text, by its lang key: a craft running = working; waiting for items, a signal or a pulse,
     * output full, batch done = waiting; anything that needs the player (no core, no recipe, a hand-placed item, paused,
     * redstone off, turned off) = stopped. A text that is not one of ours with no craft running is the core refusing to
     * start: stopped.
     */
    public static StatusState state(String key, boolean crafting) {
        if (crafting) return StatusState.WORKING;
        String k = key != null && key.startsWith(PREFIX) ? key.substring(PREFIX.length()) : "";
        return switch (k) {
            case "waiting", "rs_wait_high", "rs_wait_pulse", "output_full", "batch_done" -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }
}
