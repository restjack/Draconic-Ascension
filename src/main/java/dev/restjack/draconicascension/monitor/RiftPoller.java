package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ManagedBytes;
import dev.restjack.draconicascension.rift.RiftWatch;
import dev.restjack.draconicascension.ui.Alerts;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.UUID;

/** #107 / #657 (the Rift Meter's job): a Rift channel's store and flow, its alarms and who joined. Origin panel only. */
final class RiftPoller implements MonitorPoller<UUID> {
    @Override
    public void poll(TileCoreMonitor m, @Nullable UUID id) {
        MonitorAlerts al = m.alerting;
        CoreMonitorLogic.Channel c = RiftWatch.read(id, m.owner.get());
        m.riftName.set(RiftWatch.name(id));
        m.riftColour.set(RiftWatch.colour(id));
        m.riftAccess.set(!c.found() || c.access());
        m.loaded.set(c.seen());
        ManagedBytes.set(m.tier, (byte) 0);
        m.creativeCore.set(false);
        m.coreActive.set(true);
        m.stabilizersOk.set(true);
        m.unlimited.set(false);
        if (c.seen()) {
            m.lastSeen.set(m.getLevel().getGameTime());
            m.stored.set(c.stored());
            m.capacity.set(c.capacity());
            m.input.set(c.flowIn());
            m.output.set(c.flowOut());
            m.members.set(c.members());
            m.online.set(c.online());
        }
        boolean run = !m.paused.get();
        m.ringing.set(run && CoreMonitorLogic.riftRinging(c, m.alarmAt.get(), m.flowBelow.get(), m.onOffline.get(), m.onSource.get()));
        CoreMonitorLogic.RiftAlarm[] all = CoreMonitorLogic.RiftAlarm.values();
        Alerts.Edge[] edges = {al.lowEdge, al.flowEdge, al.offlineEdge, al.sourceEdge};
        for (int i = 0; i < all.length; i++) {
            boolean bad = run && CoreMonitorLogic.riftBad(all[i], c, m.alarmAt.get(), m.flowBelow.get(), m.onOffline.get(), m.onSource.get());
            boolean clear = CoreMonitorLogic.riftClear(all[i], c, m.alarmAt.get(), m.flowBelow.get(), m.onOffline.get(), m.onSource.get());
            if (edges[i].check(bad, clear, m.getLevel().getGameTime())) al.alert(al.riftText(all[i], c));
        }
        // #96: someone joined (one alert per new member; never on the first check after a load or a new channel)
        if (c.seen()) {
            var now = RiftWatch.members(id);
            if (run && m.onJoin.get()) for (String k : CoreMonitorLogic.joined(al.lastMembers, now.keySet())) al.alert(MonitorAlerts.joinText(now.get(k)));
            al.lastMembers = new HashSet<>(now.keySet());
        } else {
            al.lastMembers = null;
        }
        m.afterCheck();
    }
}
