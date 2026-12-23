package dev.restjack.draconicascension.monitor;

import org.jetbrains.annotations.Nullable;

/**
 * #657 (split from {@link TileCoreMonitor}): the once-a-second read of one kind the Monitor watches (an Energy Core, a
 * Compact Energy Core, a Draconic Reactor or a Rift channel). It copies the numbers into the panel's synced fields, rings
 * and alerts, then sets the redstone output. Only the screen's origin panel polls; the poller keeps no state of its own.
 *
 * @param <T> what it reads
 */
interface MonitorPoller<T> {
    /** Reads {@code source} into {@code m} (null: the linked thing is not loaded or gone; the last values stay). */
    void poll(TileCoreMonitor m, @Nullable T source);
}
