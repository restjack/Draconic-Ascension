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

    /** Prefix of the conductor's own status keys ("screen.draconicascension.fusion_conductor.status.waiting"). */
    public static final String PREFIX = "screen.draconicascension.fusion_conductor.status.";
    /** The prefix before #114 moved the keys out of DE's namespace; a status saved in an old world still has it. */
    public static final String OLD_PREFIX = "fusion_conductor.draconicevolution.";

    /** A status key saved before #114 in today's namespace; any other key unchanged (null stays null). */
    public static String newKey(String key) {
        return key != null && key.startsWith(OLD_PREFIX) ? PREFIX + key.substring(OLD_PREFIX.length()) : key;
    }

    /**
     * The state of a status text, by its lang key: a craft running = working; waiting for items, a signal or a pulse,
     * output full, batch done = waiting; anything that needs the player (no core, no recipe, a hand-placed item, paused,
     * redstone off, turned off) = stopped. #157: "output_full" waits (the next result has no room; pipes or Push output
     * free it); "return_full" is stopped (a craft could not finish and the core's items have nowhere to go: the player
     * empties the output), and the two are worded apart. A key saved before #114 counts as its new key. A text that is not one of ours with no craft running is the core refusing to
     * start: stopped.
     */
    public static StatusState state(String key, boolean crafting) {
        if (crafting) return StatusState.WORKING;
        key = newKey(key);
        String k = key != null && key.startsWith(PREFIX) ? key.substring(PREFIX.length()) : "";
        return switch (k) {
            case "waiting", "rs_wait_high", "rs_wait_low", "rs_wait_pulse", "output_full", "batch_done" -> StatusState.WAITING; // #482: rs_wait_low waits for redstone too
            default -> StatusState.STOPPED;
        };
    }
}
