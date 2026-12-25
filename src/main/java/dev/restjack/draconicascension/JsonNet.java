package dev.restjack.draconicascension;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The server half of the JSON screen traffic shared by FieldNet, CatalystNet and GadgetNet (audit L35): one small
 * JSON object each way. {@link #up} reads a screen's request; {@link #send} answers it. The client half is
 * {@code client.JsonNetClient}.
 */
public final class JsonNet {
    private JsonNet() {}

    /** A screen request for the block at {@code pos} (loaded, in the player's level). */
    public interface Handler {
        void handle(ServerPlayer player, JsonObject msg, BlockPos pos, String action);
    }

    /**
     * Parses an Up payload ({x,y,z,a,...}), checks the block is loaded and within {@code reachSq} of the player, and
     * hands it over. Anything malformed is logged once per player per 10 s ({@link NetLog}) and dropped.
     */
    public static void up(ServerPlayer player, String json, String what, double reachSq, Handler h) {
        try {
            JsonObject msg = JsonParser.parseString(json).getAsJsonObject();
            BlockPos pos = new BlockPos(msg.get("x").getAsInt(), msg.get("y").getAsInt(), msg.get("z").getAsInt());
            if (!player.level().isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > reachSq) return;
            h.handle(player, msg, pos, msg.get("a").getAsString());
        } catch (Exception e) {
            NetLog.bad(what, player, json, e);
        }
    }

    /** Audit L7: may this player's "get" for {@code key} at {@code pos} be answered now? */
    public static boolean getAllowed(ServerPlayer player, String key, BlockPos pos) {
        return NetRate.SERVER.allow(player.getUUID(), key + "@" + pos.asLong(), player.level().getServer().getTickCount(), NetRate.GET);
    }

    /** May this player's real edit for {@code key} at {@code pos} be handled now ({@link NetRate#EDITS} a second)? */
    public static boolean editAllowed(ServerPlayer player, String key, BlockPos pos) {
        return NetRate.SERVER.allowCount(player.getUUID(), key + "@" + pos.asLong(), player.level().getServer().getTickCount(), NetRate.EDIT_WINDOW, NetRate.EDITS);
    }

    /**
     * How to treat screen request {@code a} at {@code pos} ({@link NetRate#step}): reads use {@code key + "_get"} (the
     * "get" limit), real edits {@code key + "_edit"}.
     */
    public static NetRate.Step step(ServerPlayer player, String key, BlockPos pos, String a, boolean known, boolean mayChange) {
        return NetRate.step(a.equals("get"), known, mayChange, () -> getAllowed(player, key + "_get", pos), () -> editAllowed(player, key + "_edit", pos));
    }

    /** Sends a Down payload to a player whose client has the channel (an older client without it is skipped). */
    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload);
    }
}
