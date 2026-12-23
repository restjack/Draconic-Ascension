package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ManagedBytes;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import org.jetbrains.annotations.Nullable;

/** #107 / #657: a Compact Energy Core: stored, capacity, in and out; no pylons, limits or history. */
final class CompactPoller implements MonitorPoller<CompactCoreTile> {
    @Override
    public void poll(TileCoreMonitor m, @Nullable CompactCoreTile cc) {
        if (cc == null) return; // the Monitor polls a Compact Core only once it is found
        if (m.watch() != CoreMonitorLogic.WATCH_COMPACT) ManagedBytes.set(m.watchKind, (byte) CoreMonitorLogic.WATCH_COMPACT);
        m.loaded.set(true);
        m.chunkLoaded.set(true);
        m.lastSeen.set(m.getLevel().getGameTime());
        ManagedBytes.set(m.tier, (byte) cc.tier());
        m.creativeCore.set(cc.creative());
        m.coreActive.set(true);
        m.stabilizersOk.set(true);
        m.unlimited.set(false);
        m.stored.set(cc.energy.getOPStored());
        m.capacity.set(cc.energy.getMaxOPStored());
        var io = cc.energy.getIOInfo();
        m.input.set(io == null ? 0 : io.currentInput());
        m.output.set(io == null ? 0 : io.currentOutput());
        ManagedBytes.set(m.pylonCount, (byte) 0);
        m.ringing.set(!m.paused.get() && CoreMonitorLogic.coreRinging(true, true, true, m.fillPercent(), m.alarmAt.get()));
        if (m.isOriginPanel()) m.alerting.checkCore(true, true);
        m.afterCheck();
    }
}
