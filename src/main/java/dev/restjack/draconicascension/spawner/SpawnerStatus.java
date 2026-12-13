package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.ui.StatusState;

/**
 * Soul Spawner states and the reasons it waits (#227): the screen's status box and Jade read them. Each has a fixed
 * code (the tile syncs the code, Jade sends it), so new reasons only go at the end (#313 upgrades, #314 mob cap).
 * Words: {@code screen.draconicascension.soul_spawner.state.<id>}; #498: {@link #OFF} has no lang key, its line says the
 * Control panel's words ({@link SpawnerLogic#lineKey}). Plain Java, for the unit tests.
 */
public enum SpawnerStatus {
    NO_SOUL(0, "no_soul", StatusState.WAITING, false),
    RUNNING(1, "running", StatusState.WORKING, false),
    NO_POWER(2, "no_power", StatusState.STOPPED, true),
    /** Redstone control says off. */
    OFF(3, "off", StatusState.STOPPED, false),
    /** Turned off in the server config. */
    DISABLED(4, "disabled", StatusState.STOPPED, false),
    /** Cap reached: too many of its mob (the player's cap, #314), or of any mob, nearby. */
    CAPPED(5, "capped", StatusState.WAITING, true),
    /** The soul's mob is not allowed (DE's list, the boss rule, {@code blockedMobs}). */
    BLOCKED(6, "blocked", StatusState.STOPPED, false),
    /** No player in range (#313): the server set a {@code playerRange} and no player is that close (the No Player card skips it). */
    NO_PLAYER(7, "no_player", StatusState.WAITING, true),
    /** Spawn rules on and too bright for the mob. */
    LIGHT(8, "light", StatusState.WAITING, true),
    /** Every try found no room (full, or a Ward Crystal or claim refused it). */
    NO_ROOM(9, "no_room", StatusState.WAITING, true);

    private static final SpawnerStatus[] BY_CODE = new SpawnerStatus[values().length];

    static {
        for (SpawnerStatus s : values()) {
            if (BY_CODE[s.code] != null) throw new IllegalStateException("code used twice: " + s.code);
            BY_CODE[s.code] = s;
        }
    }

    /** The synced code. Never change one. */
    public final int code;
    /** The lang word. */
    public final String id;
    public final StatusState state;
    /** A spawn-time reason: kept on show while the spawner waits to try again. */
    public final boolean retry;

    SpawnerStatus(int code, String id, StatusState state, boolean retry) {
        this.code = code;
        this.id = id;
        this.state = state;
        this.retry = retry;
    }

    /** The status of a code; an unknown code reads as no soul. */
    public static SpawnerStatus of(int code) {
        return code >= 0 && code < BY_CODE.length ? BY_CODE[code] : NO_SOUL;
    }

    /** The lang key of its words (none for {@link #OFF}, #498: use {@link SpawnerLogic#lineKey}). */
    public String key() {
        return "screen.draconicascension.soul_spawner.state." + id;
    }
}
