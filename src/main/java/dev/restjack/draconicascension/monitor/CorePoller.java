package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import dev.restjack.draconicascension.ManagedBytes;
import org.jetbrains.annotations.Nullable;

/** #657: an Energy Core: its numbers, limits and pylons (the core's chunk not loaded: "not loaded" or "not built", #175). */
final class CorePoller implements MonitorPoller<TileEnergyCore> {
    @Override
    public void poll(TileCoreMonitor m, @Nullable TileEnergyCore core) {
        if (core == null) {
            m.loaded.set(false);
            m.chunkLoaded.set(m.targetChunkLoaded()); // #175: loaded but no core there = "not built", else "not loaded"
            m.ringing.set(false);
            m.updateRedstone();
            return;
        }
        if (m.watch() != CoreMonitorLogic.WATCH_CORE) ManagedBytes.set(m.watchKind, (byte) CoreMonitorLogic.WATCH_CORE);
        m.loaded.set(true);
        m.chunkLoaded.set(true);
        m.lastSeen.set(m.getLevel().getGameTime());
        ManagedBytes.set(m.tier, core.tier.get());
        m.creativeCore.set(false);
        m.coreActive.set(core.active.get());
        m.stabilizersOk.set(core.stabilizersValid.get());
        m.unlimited.set(core.energy.isUnlimited());
        m.stored.set(core.energy.getOPStored());
        m.capacity.set(core.energy.getMaxOPStored());
        var io = core.energy.getIOInfo();
        m.input.set(io == null ? 0 : io.currentInput());
        m.output.set(io == null ? 0 : io.currentOutput());
        if (!m.limitsChecked.get()) { // #649: a Monitor from before: limits already on its core count as its own
            m.limitsChecked.set(true);
            if (CoreLimits.any(core)) m.limitsSet.set(true);
        }
        m.limIn.set(core.limitIn.get());
        m.limOut.set(core.limitOut.get());
        ManagedBytes.set(m.limReserve, core.reserve.get());
        MonitorPylons.prune(core);
        m.pylons.fill(core, false);
        ManagedBytes.set(m.pylonCount, (byte) Math.min(127, core.pylons.size()));
        m.ringing.set(!m.paused.get() && CoreMonitorLogic.coreRinging(true, core.active.get(), core.stabilizersValid.get(), m.fillPercent(), m.alarmAt.get()));
        if (m.isOriginPanel()) m.alerting.checkCore(core.active.get(), core.stabilizersValid.get());
        m.afterCheck();
    }
}
