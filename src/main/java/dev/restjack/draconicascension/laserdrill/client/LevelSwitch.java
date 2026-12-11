package dev.restjack.draconicascension.laserdrill.client;

/**
 * Notices when the client's level changes, including to and from no level (the title screen, between worlds).
 * Kept free of client classes so a unit test can run it (#383).
 *
 * @param <L> the level type
 */
final class LevelSwitch<L> {
    private L level;

    /**
     * Call once per client tick.
     *
     * @param now      the current level, or null when no world is loaded
     * @param onChange runs first when the level differs from the last tick's
     * @return {@code now}; null means there is nothing to draw this tick
     */
    L tick(L now, Runnable onChange) {
        if (now != level) {
            onChange.run();
            level = now;
        }
        return now;
    }

    /** Forgets the level, so the next tick with a level counts as a change. */
    void reset() {
        level = null;
    }
}
