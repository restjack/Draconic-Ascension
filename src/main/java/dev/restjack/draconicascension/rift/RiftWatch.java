package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.monitor.CoreMonitorLogic;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Monitor watching a Rift channel (#107, the Rift Meter merged into the Monitor): the server side reads of a channel
 * for a block that is not a member. Rift internals stay in this package; the Monitor gets plain numbers
 * ({@link CoreMonitorLogic.Channel}) and member keys.
 */
public final class RiftWatch {
    private RiftWatch() {}

    /** The channel as {@code owner} (the Monitor's owner) sees it now. Not there or no channel: {@code NONE}-like. */
    public static CoreMonitorLogic.Channel read(UUID channel, UUID owner) {
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = channel == null ? null : eng.channel(channel);
        if (ch == null) return CoreMonitorLogic.Channel.NONE;
        if (!eng.role(ch, owner).view) return new CoreMonitorLogic.Channel(true, false, 0, 0, 0, 0, 0, 0, false);
        long[] st = eng.store(ch.id);
        return new CoreMonitorLogic.Channel(true, true, st[0], st[1], ch.flowIn, ch.flowOut, ch.members.size(),
                RiftDeviceTile.onlineCount(ch), ch.hadSource);
    }

    /** The channel's name ("" when it is gone). */
    public static String name(UUID channel) {
        RiftChannel ch = channel == null ? null : RiftEngine.INSTANCE.channel(channel);
        return ch == null ? "" : ch.name;
    }

    /** The channel's colour (0xRRGGBB), or grey when it is gone. */
    public static int colour(UUID channel) {
        RiftChannel ch = channel == null ? null : RiftEngine.INSTANCE.channel(channel);
        return ch == null ? 0x707080 : ch.colour & 0xFFFFFF;
    }

    /** Every member: its key to "owner name|kind word", in the channel's order (for "someone joined", #96). */
    public static Map<String, String> members(UUID channel) {
        Map<String, String> out = new LinkedHashMap<>();
        RiftChannel ch = channel == null ? null : RiftEngine.INSTANCE.channel(channel);
        if (ch == null) return out;
        ch.members.forEach((k, m) -> out.put(k, m.ownerName + "|" + RiftLogic.KIND_NAMES[Math.max(0, Math.min(RiftLogic.KIND_NAMES.length - 1, m.kind))]));
        return out;
    }

    /** May this player pick the channel for a Monitor (they may see it)? Admins may. */
    public static boolean mayWatch(UUID channel, ServerPlayer p) {
        RiftChannel ch = channel == null ? null : RiftEngine.INSTANCE.channel(channel);
        return ch != null && RiftEngine.INSTANCE.roleFor(ch, p).view;
    }

    /** The last 60 seconds of the channel's in minus out, oldest first (the wall screen's graph). */
    public static long[] netHistory(UUID channel) {
        RiftChannel ch = channel == null ? null : RiftEngine.INSTANCE.channel(channel);
        if (ch == null) return new long[0];
        long[] out = new long[ch.histIn.length];
        for (int i = 0; i < out.length; i++) out[i] = ch.histIn[i] - ch.histOut[i];
        return out;
    }
}
