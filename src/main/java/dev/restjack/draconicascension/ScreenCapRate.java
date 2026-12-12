package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.blocks.TileBCore;

/**
 * #462: a block whose open screen gets its capabilities (the energy store: stored, capacity, in and out) every
 * {@link #EVERY} ticks instead of every tick. Its other screen values still go every tick they change. A player with
 * the screen open sees the energy move 5 times a second instead of 20 (was about 1 KB a second per open screen).
 */
public interface ScreenCapRate {
    /** Ticks between two capability sends to an open screen. */
    int EVERY = 4;

    /** Is this a tick the screen's capabilities go out? Same for every block, so the perf bench can follow it. */
    static boolean due(TileBCore t) {
        return t.getLevel() == null || t.getLevel().getGameTime() % EVERY == 0;
    }

    /**
     * Call from {@code detectAndSendChanges}: on a tick that is not {@link #due}, sends only the changed screen values
     * and returns true (the capabilities wait, still marked changed); otherwise returns false (send as usual).
     */
    static boolean holdCaps(TileBCore t, boolean containerListeners) {
        if (!containerListeners || t.getLevel() == null || t.getLevel().isClientSide() || due(t)) return false;
        t.getDataManager().detectAndSendChangesToListeners(t.getAccessingPlayers());
        return true;
    }
}
