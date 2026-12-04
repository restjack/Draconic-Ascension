package dev.restjack.draconicascension.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The client half of the JSON screen traffic (audit L35, with L30): one {@link #send} for every screen's request, and
 * one {@link #down} that reads the server's answer and never throws on a bad one.
 */
public final class JsonNetClient {
    private JsonNetClient() {}

    private static final long QUIET_MS = 10_000;
    private static long lastWarn;

    /** Adds the block's position to {@code msg} and sends it as {@code make}'s Up payload, if the server has the channel. */
    public static void send(BlockPos pos, JsonObject msg, CustomPacketPayload.Type<?> type, Function<String, ? extends CustomPacketPayload> make) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(type)) return; // no server (dev screen export) or an old one
        msg.addProperty("x", pos.getX());
        msg.addProperty("y", pos.getY());
        msg.addProperty("z", pos.getZ());
        ClientPacketDistributor.sendToServer(make.apply(msg.toString()));
    }

    /** Audit L30: parses a Down payload and hands it over; a bad one is logged (once per 10 s) and dropped. */
    public static void down(String json, String what, Consumer<JsonObject> handler) {
        try {
            handler.accept(JsonParser.parseString(json).getAsJsonObject());
        } catch (Exception e) {
            long now = System.currentTimeMillis();
            if (now - lastWarn < QUIET_MS) return;
            lastWarn = now;
            DraconicAscension.LOG.warn("{} from the server could not be used ({} chars): {}", what, json.length(), String.valueOf(e));
        }
    }
}
