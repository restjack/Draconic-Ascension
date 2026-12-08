package dev.restjack.draconicascension.weave;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * #171: holding right-click repeats the use every 4 ticks, so a held Crystal Binder flipped a Weave link on, off, on.
 * This remembers each player's last binder click (block and tick). A click on the same block within {@link #WINDOW}
 * ticks of the last one is a repeat and does nothing; every repeat moves the window on, so a held click counts once.
 * Plain Java (no Minecraft types) so it can be unit-tested.
 */
public final class BinderClickGuard {
    /** Ticks after a click in which another click on the same block is a held-button repeat (vanilla repeats every 4). */
    public static final long WINDOW = 5;

    private final Map<UUID, long[]> last = new HashMap<>();

    /** True for a new click that should act; false for a held-button repeat. {@code pos} is a packed block pos. */
    public synchronized boolean firstClick(UUID player, long pos, long tick) {
        long[] prev = last.put(player, new long[]{pos, tick});
        return prev == null || prev[0] != pos || tick - prev[1] > WINDOW || tick < prev[1];
    }

    /** Forget a player (logout). */
    public synchronized void forget(UUID player) {
        last.remove(player);
    }
}
