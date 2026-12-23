package dev.restjack.draconicascension.monitor;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.rift.RiftWatch;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.ChannelRows;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.monitor.TileCoreMonitor.*;

/**
 * #657 (split from {@link TileCoreMonitor}): the settings screen's packets. The ids ({@code MSG_*}) and what each one
 * holds stay on the tile. Requests (pylons, stats, channels) need no rights; every change needs the owner, their team
 * or an operator, and goes to every panel of the screen that player may change (#648). #648: a change to the core or
 * reactor itself (on/off, limits, pylons, the shutdown safety) also needs access to it ({@link MonitorAccess}).
 */
final class MonitorPackets {
    private MonitorPackets() {}

    /** A packet from the settings screen (after Brandon's Core's own handling). */
    static void fromClient(TileCoreMonitor t, MCDataInput data, ServerPlayer player, int id) {
        if (id == MSG_PYLONS) {
            sendPylons(t, player);
            return;
        }
        if (id == MSG_STATS) {
            sendStats(t, player);
            return;
        }
        if (id == MSG_CHANNELS) {
            sendChannels(t, player);
            return;
        }
        boolean coreOnly = id == MSG_TOGGLE_CORE || id == MSG_LIMITS || id == MSG_PYLON_FLIP;
        if (coreOnly && !DEConfig.extra("coreMonitor")) return;
        if (!t.canControl(player)) {
            Feedback.bar(player, TeamAccess.blocked(t.ownerName.get())); // issue #14
            return;
        }
        // #648: what changes the core or reactor itself also needs access to it, checked now (not only when it was linked)
        if (coreOnly && !MonitorAccess.mayChangeTarget(t, player)) {
            Feedback.bar(player, msg("target_refused", Feedback.Kind.FAIL));
            return;
        }
        // #541: below the control check, so a stranger can't test the owner's alerts (the Team line names its recipients)
        if (id == MSG_ALERT_TEST) {
            if (t.isLinked()) t.alerting.sendTest(player, data.readByte());
            return;
        }
        if (id == MSG_PYLON_LOCATE) {
            locatePylon(t, player, data.readPos());
            return;
        }
        Level level = t.getLevel();
        BlockPos here = t.getBlockPos();
        switch (id) {
            case MSG_LOOK -> {
                String n = data.readString();
                byte u = data.readByte(), w = data.readByte(), a = data.readByte(), tg = data.readByte(), bg = data.readByte();
                for (TileCoreMonitor p : panels(t, player)) {
                    p.name.set(n.length() > 32 ? n.substring(0, 32) : n);
                    p.unit.set((byte) Math.max(0, Math.min(UNITS.length - 1, u)));
                    p.warnAt.set((byte) Math.max(0, Math.min(100, w)));
                    p.alarmAt.set((byte) Math.max(0, Math.min(100, a)));
                    p.target.set((byte) Math.max(0, Math.min(100, tg)));
                    p.bgAlpha.set((byte) Math.max(0, Math.min(2, bg)));
                }
                Feedback.bar(player, msg("look_saved", Feedback.Kind.DONE));
            }
            case MSG_ALERTS -> {
                int al = Alerts.load(data.readInt());
                byte rm = (byte) RedstoneOutput.MONITOR.load(data.readByte());
                for (TileCoreMonitor p : panels(t, player)) {
                    p.alerts.set(al);
                    p.redstoneMode.set(rm);
                }
            }
            case MSG_SCREEN_RANGE -> {
                byte r = (byte) Math.max(0, Math.min(2, data.readByte()));
                for (TileCoreMonitor p : panels(t, player)) p.screenRange.set(r);
            }
            case MSG_SHOW -> {
                int v = data.readInt() & SHOW_ALL;
                for (TileCoreMonitor p : panels(t, player)) p.show.set(v);
            }
            case MSG_TOGGLE_CORE -> {
                TileEnergyCore core = t.findCore();
                if (core == null) { Feedback.bar(player, msg("not_loaded", Feedback.Kind.FAIL)); return; }
                boolean was = core.active.get();
                core.toggleActivation();
                Feedback.bar(player, core.active.get() != was ? msg(core.active.get() ? "activated" : "deactivated", Feedback.Kind.DONE)
                        : msg("cant_activate", Feedback.Kind.FAIL));
                t.tick = 0;
            }
            case MSG_PYLON_FLIP -> {
                BlockPos pos = data.readPos();
                TileEnergyCore core = t.findCore();
                if (core != null) t.pylons.fill(core, false); // #652
                if (core != null && core.pylons.contains(pos) && LoadedLookup.blockEntity(core.getLevel(), pos) instanceof TileEnergyPylon pylon && pylon.getCore() == core) {
                    pylon.toggleMode();
                    Feedback.bar(player, TileEnergyPylon.modeText(pylon.ioMode.get()));
                }
                sendPylons(t, player);
            }
            case MSG_RIFT_PICK -> pickChannel(t, player, data.readString());
            case MSG_ALARMS -> {
                long fb = Math.max(0, data.readLong());
                int flags = data.readByte(), rs = RedstoneControl.STANDARD.load(data.readByte()), cmp = Math.max(0, Math.min(2, data.readByte()));
                for (TileCoreMonitor p : panels(t, player)) {
                    p.flowBelow.set(fb);
                    p.onOffline.set((flags & AL_OFFLINE) != 0);
                    p.onSource.set((flags & AL_SOURCE) != 0);
                    p.onJoin.set((flags & AL_JOIN) != 0);
                    p.bell.set((flags & AL_BELL) != 0);
                    p.alarmRedstone.set((byte) rs);
                    p.comparatorMode.set((byte) cmp);
                    p.tick = 0;
                }
            }
            case MSG_REACTOR -> {
                int ta = Math.max(0, Math.min(ReactorWatch.MAX_TEMP, data.readInt()));
                byte fa = (byte) Math.max(0, Math.min(100, data.readByte()));
                boolean safety = data.readBoolean();
                if (safety && !MonitorAccess.mayChangeTarget(t, player)) { // #648: the safety shuts the reactor down
                    Feedback.bar(player, msg("target_refused", Feedback.Kind.FAIL));
                    return;
                }
                for (TileCoreMonitor p : panels(t, player)) {
                    p.tempAbove.set(ta);
                    p.fuelAbove.set(fa);
                    p.reactorSafety.set(safety);
                }
            }
            case MSG_LIMITS -> {
                long in = Math.max(0, data.readLong()), out = Math.max(0, data.readLong());
                byte res = (byte) Math.max(0, Math.min(100, data.readByte()));
                TileEnergyCore core = t.findCore();
                if (core == null) { Feedback.bar(player, msg("not_loaded", Feedback.Kind.FAIL)); return; }
                core.limitIn.set(in);
                core.limitOut.set(out);
                core.reserve.set(res);
                // #649: this screen holds them now; they go when it does
                var at = t.linkedCore();
                for (TileCoreMonitor p : panels(t, player)) if (at != null && at.equals(p.linkedCore())) p.limitsSet.set(in > 0 || out > 0 || res > 0);
                Feedback.bar(player, msg("limits_saved", Feedback.Kind.DONE));
                t.tick = 0;
            }
        }
    }

    /** A reply from the server (client side); false when the id is not one of these (Brandon's Core handles it). */
    static boolean fromServer(TileCoreMonitor t, MCDataInput data, int id) {
        if (id == MSG_PYLON_LIST) {
            List<PylonRow> rows = new ArrayList<>();
            int n = data.readVarInt();
            for (int i = 0; i < n; i++) rows.add(new PylonRow(data.readPos(), data.readBoolean(), data.readLong()));
            t.clientPylons = rows;
        } else if (id == MSG_CHANNEL_LIST) {
            try {
                t.channelRows = JsonParser.parseString(data.readString()).getAsJsonArray();
            } catch (RuntimeException e) {
                t.channelRows = new JsonArray();
            }
        } else if (id == MSG_STATS_DATA) {
            t.statAvg = data.readLong(); t.statPeakIn = data.readLong(); t.statPeakOut = data.readLong();
            t.statLow = data.readFloat(); t.statMinutes = data.readVarInt();
            for (int s = 0; s < 3; s++) {
                long[] a = new long[data.readVarInt()];
                for (int i = 0; i < a.length; i++) a[i] = data.readLong();
                t.statSeries[s] = a;
            }
        } else {
            return false;
        }
        return true;
    }

    /**
     * #648: the panels of {@code t}'s screen that {@code player} may change. A stranger's panel placed against the screen
     * (facing the same way) joins it, but keeps its own settings, link and owner.
     */
    static java.util.Set<TileCoreMonitor> panels(TileCoreMonitor t, ServerPlayer player) {
        var all = connectedPanels(t.getLevel(), t.getBlockPos());
        all.removeIf(p -> p != t && !p.canControl(player));
        return all;
    }

    private static Component msg(String key, Feedback.Kind kind) {
        return Feedback.line(kind, "msg.draconicascension.core_monitor." + key);
    }

    static void sendStats(TileCoreMonitor t, ServerPlayer player) {
        MonitorStats s = MonitorStats.of(t);
        if (s != null) t.sendPacketToClient(player, s::write, MSG_STATS_DATA);
    }

    /** #107: the channels this player may see, as the shared channel list's rows (#93). */
    private static void sendChannels(TileCoreMonitor t, ServerPlayer player) {
        JsonArray rows = new JsonArray();
        for (var v : RiftApi.channels().visibleTo(player)) rows.add(ChannelRows.row(v));
        String json = rows.toString();
        t.sendPacketToClient(player, out -> out.writeString(json), MSG_CHANNEL_LIST);
    }

    /**
     * #107: watch a Rift channel (an empty id: no channel). Every panel of the screen follows; the core link goes. The
     * player must be able to see the channel; the owner stays (a relink keeps it, #123).
     */
    private static void pickChannel(TileCoreMonitor t, ServerPlayer player, String raw) {
        UUID id;
        try {
            id = raw == null || raw.isEmpty() ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return;
        }
        if (id != null && !RiftWatch.mayWatch(id, player)) {
            Feedback.bar(player, msg("rift.refused", Feedback.Kind.FAIL));
            return;
        }
        UUID keep = CoreMonitorLogic.ownerAfterLink(t.owner.get(), player.getUUID());
        String keepName = keep.equals(t.owner.get()) ? t.ownerName.get() : player.getName().getString();
        String name = RiftWatch.name(id);
        TileCoreMonitor.releaseLimits(panels(t, player), null); // #649
        for (TileCoreMonitor p : panels(t, player)) {
            p.watchKind.set((byte) CoreMonitorLogic.WATCH_RIFT);
            p.riftChannel.set(id == null ? "" : id.toString());
            p.riftName.set(name);
            p.linkDim.set("");
            p.linkPos.set((BlockPos) null);
            p.loaded.set(false);
            p.chunkLoaded.set(false);
            p.owner.set(keep);
            p.ownerName.set(keepName);
            p.alerting.resetRift();
            p.tick = 0;
        }
        Feedback.bar(player, id == null ? msg("rift.none", Feedback.Kind.DONE)
                : Feedback.line(Feedback.Kind.DONE, "msg.draconicascension.core_monitor.rift.watching", name));
        sendChannels(t, player);
    }

    private static void sendPylons(TileCoreMonitor t, ServerPlayer player) {
        TileEnergyCore core = t.findCore();
        List<PylonRow> rows = new ArrayList<>();
        if (core != null) {
            Level cl = core.getLevel();
            MonitorPylons.prune(core);
            t.pylons.fill(core, !core.active.get()); // #652
            for (BlockPos pos : core.pylons) {
                if (LoadedLookup.blockEntity(cl, pos) instanceof TileEnergyPylon p) {
                    rows.add(new PylonRow(pos, p.ioMode.get().canReceive(), p.lastTickRate()));
                }
            }
            rows.sort((a, b) -> a.pos().compareTo(b.pos()));
        }
        t.sendPacketToClient(player, out -> {
            out.writeVarInt(rows.size());
            for (PylonRow r : rows) { out.writePos(r.pos()); out.writeBoolean(r.input()); out.writeLong(r.rate()); }
        }, MSG_PYLON_LIST);
    }

    /** A column of particles at the pylon. The box and the chat waypoint are the screen's shared Locate (#91). */
    private static void locatePylon(TileCoreMonitor t, ServerPlayer player, BlockPos pos) {
        TileEnergyCore core = t.findCore();
        if (core == null || !core.pylons.contains(pos)) return;
        if (core.getLevel() instanceof ServerLevel sl) {
            for (int i = 0; i < 12; i++) {
                sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1 + i * 0.6, pos.getZ() + 0.5, 4, 0.15, 0.15, 0.15, 0.01);
            }
        }
    }
}
