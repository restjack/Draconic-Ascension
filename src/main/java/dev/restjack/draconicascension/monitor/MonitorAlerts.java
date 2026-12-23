package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.AlertSender;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Set;

/**
 * #657 (split from {@link TileCoreMonitor}): one panel's alert state and alert lines. Each condition alerts once when it
 * turns bad, never on the first check after a load (the shared alert model, #123). Not saved: a load starts fresh.
 */
final class MonitorAlerts {
    private final TileCoreMonitor tile;
    /** The fill level (cores, Compact Cores, Rift channels), a core's stabilizers and its being off. */
    final Alerts.Edge lowEdge = new Alerts.Edge(), stabEdge = new Alerts.Edge(), offEdge = new Alerts.Edge();
    /** Rift alarms; new ones for a new channel ({@link #resetRift}). */
    Alerts.Edge flowEdge = new Alerts.Edge(), offlineEdge = new Alerts.Edge(), sourceEdge = new Alerts.Edge();
    /**
     * #15: reactor alarm edges (field, temperature, fuel, about to explode) and the safety's own edge. #650: reactor
     * edges keep the margin but have no 30 second cool-down, so a reactor turning bad again always alerts at once.
     */
    final Alerts.Edge fieldEdge = Alerts.Edge.reactor(), tempEdge = Alerts.Edge.reactor(), fuelEdge = Alerts.Edge.reactor(),
            critEdge = Alerts.Edge.reactor();
    boolean safetyWas;
    /** Member keys at the last check (null: none yet since a load or a new channel, so nobody "joined"). */
    Set<String> lastMembers;

    MonitorAlerts(TileCoreMonitor tile) {
        this.tile = tile;
    }

    /**
     * The shared alert model (#123): each condition alerts once when it turns bad, never on the first check after a load,
     * and (#650) again only after it was clear by a margin and 30 seconds went by.
     * #107: while redstone pauses the alarms nothing is bad. A Compact Core passes active and stabilizers as fine.
     */
    void checkCore(boolean active, boolean stabilizersOk) {
        double pct = tile.fillPercent();
        boolean run = !tile.paused.get();
        long now = tile.getLevel().getGameTime();
        // #650: the fill must come back above the level by the margin before "low" can alert again
        boolean low = lowEdge.check(run && pct >= 0 && pct < tile.alarmAt.get(), pct < 0 || Alerts.clearAbove(pct, tile.alarmAt.get(), Alerts.MARGIN_PCT), now);
        boolean stab = stabEdge.check(run && !stabilizersOk, now);
        boolean off = offEdge.check(run && !active, now);
        if (low) alert(lowText(pct));
        if (stab) alert(Component.translatable("msg.draconicascension.core_monitor.alert.stabilizer"));
        if (off) alert(Component.translatable("msg.draconicascension.core_monitor.alert.inactive"));
    }

    /** A new channel: nobody "joined" yet and every condition starts fresh (no alert for what was already bad). */
    void resetRift() {
        lastMembers = null;
        flowEdge = new Alerts.Edge();
        offlineEdge = new Alerts.Edge();
        sourceEdge = new Alerts.Edge();
    }

    static String pct(double p) {
        return String.format(Locale.ROOT, "%.1f%%", p);
    }

    private Component lowText(double pct) {
        return Component.translatable("msg.draconicascension.core_monitor.alert.low", tile.alarmAt.get(), String.format(Locale.ROOT, "%.1f%%", pct));
    }

    /** #107: what happened on a Rift channel, for the alert line. */
    Component riftText(CoreMonitorLogic.RiftAlarm a, CoreMonitorLogic.Channel c) {
        String k = "msg.draconicascension.core_monitor.alert." + "rift_" + a.name().toLowerCase(Locale.ROOT);
        return switch (a) {
            case LOW -> Component.translatable(k, tile.alarmAt.get(), String.format(Locale.ROOT, "%.1f%%", c.capacity() <= 0 ? 0D : c.stored() * 100D / c.capacity()));
            case FLOW -> Component.translatable(k, NumberFormat.shortNum(tile.flowBelow.get()),
                    NumberFormat.shortNum(c.flowOut()));
            case OFFLINE -> Component.translatable(k, c.online(), c.members());
            case SOURCE -> Component.translatable(k);
        };
    }

    /** #96: "someone joined" from a member entry ("owner name|kind word"). */
    static Component joinText(String entry) {
        String who = entry == null ? "" : entry.substring(0, Math.max(0, entry.indexOf('|')));
        String kind = entry == null ? "crystal" : entry.substring(entry.indexOf('|') + 1);
        return Component.translatable("msg.draconicascension.core_monitor.alert.rift_joined", who.isEmpty() ? "?" : who,
                Component.translatable("screen.draconicascension.rift.kind." + kind));
    }

    /** What the alerts name: the monitor's name, else "Core at x y z" or the channel's name (#107). */
    private Component label() {
        if (!tile.name.get().isEmpty()) return Component.literal(tile.name.get());
        if (tile.watchesRift()) return Component.translatable("msg.draconicascension.core_monitor.channel", tile.riftName.get());
        BlockPos p = tile.linkPos.get();
        if (p == null) return Component.translatable("block.draconicascension.core_monitor");
        return Component.translatable(tile.watch() == CoreMonitorLogic.WATCH_COMPACT ? "msg.draconicascension.core_monitor.compact_at"
                : tile.watchesReactor() ? "msg.draconicascension.core_monitor.reactor_at"
                : "msg.draconicascension.core_monitor.core_at", p.getX(), p.getY(), p.getZ());
    }

    private static Component blockName() {
        return Component.translatable("block.draconicascension.core_monitor");
    }

    void alert(Component what) {
        if (!(tile.getLevel() instanceof ServerLevel sl) || tile.owner.isNull()) return;
        AlertSender.send(sl.getServer(), tile.owner.get(), Alerts.load(tile.alerts.get()), blockName(), label(), what);
    }

    /** A TEST through one way, to this player only (#123, shared alert model). */
    void sendTest(ServerPlayer p, int channel) {
        for (Alerts.Channel c : Alerts.Channel.values()) {
            if (c.bit == channel) AlertSender.test(p, c, tile.owner.get(), blockName(), label(), tile.watchesRift()
                    ? Component.translatable("msg.draconicascension.core_monitor.alert.rift_example", tile.alarmAt.get())
                    : tile.watchesReactor() ? Component.translatable("msg.draconicascension.core_monitor.alert.r_example", tile.alarmAt.get())
                    : Component.translatable("msg.draconicascension.core_monitor.alert.example", tile.alarmAt.get()));
        }
    }
}
