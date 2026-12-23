package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ManagedBytes;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * #15 / #657: a Draconic Reactor (null: its chunk is not loaded or the core is gone; the last values stay). Reads it,
 * rings and alerts on the reactor alarms, and with "Shut down on alarm" on presses Draconic's own Shutdown once when the
 * alarm turns on. Never touches the field or the energy going in or out.
 */
final class ReactorPoller implements MonitorPoller<ReactorSource> {
    @Override
    public void poll(TileCoreMonitor m, @Nullable ReactorSource src) {
        MonitorAlerts al = m.alerting;
        if (!m.watchesReactor()) { // a far reactor linked while unloaded counted as an Energy Core until seen
            ManagedBytes.set(m.alarmAt, (byte) ReactorWatch.fieldLevelOnLink(m.alarmAt.get(), false));
            ManagedBytes.set(m.watchKind, (byte) CoreMonitorLogic.WATCH_REACTOR);
        }
        ManagedBytes.set(m.tier, (byte) 0);
        m.creativeCore.set(false);
        m.coreActive.set(true);
        m.stabilizersOk.set(true);
        m.unlimited.set(false);
        ManagedBytes.set(m.pylonCount, (byte) 0);
        if (src == null) {
            m.loaded.set(false);
            m.ringing.set(false);
            al.safetyWas = false;
            m.updateRedstone();
            return;
        }
        ReactorReading r = ReactorReading.of(src);
        m.loaded.set(true);
        m.lastSeen.set(m.getLevel().getGameTime());
        ManagedBytes.set(m.reactorState, (byte) r.state().ordinal());
        m.reactorTemp.set(r.temperature());
        m.reactorField.set(r.fieldPct());
        m.reactorFuel.set(r.fuelPct());
        m.stored.set(r.saturation());
        m.capacity.set(r.maxSaturation());
        m.input.set(Math.round(r.generation()));
        m.output.set(Math.round(r.fieldInput()));
        boolean run = !m.paused.get();
        int fb = m.alarmAt.get(), ta = m.tempAbove.get(), fa = m.fuelAbove.get();
        boolean ring = ReactorWatch.ringing(r, fb, ta, fa);
        m.ringing.set(run && ring);
        if (m.isOriginPanel()) {
            long now = m.getLevel().getGameTime();
            if (al.fieldEdge.check(run && ReactorWatch.bad(ReactorWatch.Alarm.FIELD, r, fb, ta, fa), ReactorWatch.clear(ReactorWatch.Alarm.FIELD, r, fb, ta, fa), now))
                al.alert(Component.translatable("msg.draconicascension.core_monitor.alert.r_field", fb, MonitorAlerts.pct(r.fieldPct())));
            if (al.tempEdge.check(run && ReactorWatch.bad(ReactorWatch.Alarm.TEMP, r, fb, ta, fa), ReactorWatch.clear(ReactorWatch.Alarm.TEMP, r, fb, ta, fa), now))
                al.alert(Component.translatable("msg.draconicascension.core_monitor.alert.r_temp", ReactorWatch.temp(ta), ReactorWatch.temp(r.temperature())));
            if (al.fuelEdge.check(run && ReactorWatch.bad(ReactorWatch.Alarm.FUEL, r, fb, ta, fa), ReactorWatch.clear(ReactorWatch.Alarm.FUEL, r, fb, ta, fa), now))
                al.alert(Component.translatable("msg.draconicascension.core_monitor.alert.r_fuel", fa, MonitorAlerts.pct(r.fuelPct())));
            if (al.critEdge.check(ReactorWatch.bad(ReactorWatch.Alarm.CRITICAL, r, fb, ta, fa), now))
                al.alert(Component.translatable("msg.draconicascension.core_monitor.alert.r_critical"));
            // the safety acts on the alarm turning on, also on the first check after a load (unlike the chat alerts)
            boolean started = ring && !al.safetyWas;
            al.safetyWas = ring;
            if (ReactorWatch.shouldShutDown(m.reactorSafety.get(), started, !run, src.canStop())) {
                // #648: only while the Monitor's owner still has access to the reactor (its claim)
                if (MonitorAccess.ownerMayChangeTarget(m)) {
                    src.shutDown();
                    al.alert(Component.translatable("msg.draconicascension.core_monitor.alert.r_shutdown"));
                } else {
                    al.alert(Component.translatable("msg.draconicascension.core_monitor.alert.r_shutdown_refused"));
                }
            }
        }
        m.afterCheck();
    }
}
