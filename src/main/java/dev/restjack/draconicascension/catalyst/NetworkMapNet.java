package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.JsonNet;
import dev.restjack.draconicascension.NetLog;
import dev.restjack.draconicascension.NetRate;
import dev.restjack.draconicascension.tablet.TabletService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Network Map's traffic (#10 slice 3), one JSON object each way like {@link CatalystNet}. Up: {@code {a: "get",
 * sel: {d, p: [x, y, z]}}} (the picked Monitor; none = the first row), sent every 2 s while the map is open and at once
 * on a new pick. Down: {@link NetworkMapService#summary(ServerPlayer, String, int, int, int)}, or {@code {err}}:
 * "no_tablet" when the player carries no Portal Tablet (in hand, worn or in the inventory). Answered at most once per
 * {@link #RATE} ticks per player (audit L7).
 */
public final class NetworkMapNet {
    private NetworkMapNet() {}

    /** Server ticks between answers to one player. The screen polls every {@link #POLL} ticks. */
    public static final int RATE = 10, POLL = 40;

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "network_map_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(1_000_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "network_map_up"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(1_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: CatalystClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                JsonObject reply = answer(player, JsonParser.parseString(payload.json()).getAsJsonObject());
                if (reply != null) JsonNet.send(player, new Down(reply.toString()));
            } catch (Exception e) {
                NetLog.bad("Network Map request", player, payload.json(), e);
            }
        });
    }

    /** The answer to one request, or null when it is dropped (rate limit, unknown action). */
    static JsonObject answer(ServerPlayer player, JsonObject msg) {
        if (!"get".equals(msg.has("a") ? msg.get("a").getAsString() : "")) return null;
        if (!NetRate.SERVER.allow(player.getUUID(), "network_map", player.level().getServer().getTickCount(), RATE)) return null;
        if (TabletService.firstCarried(player).isEmpty()) {
            JsonObject o = new JsonObject();
            o.addProperty("err", "no_tablet");
            return o;
        }
        String dim = null;
        int x = 0, y = 0, z = 0;
        if (msg.has("sel") && msg.get("sel").isJsonObject()) {
            JsonObject sel = msg.getAsJsonObject("sel");
            JsonArray p = sel.has("p") ? sel.getAsJsonArray("p") : null;
            if (sel.has("d") && p != null && p.size() == 3) {
                dim = sel.get("d").getAsString();
                x = p.get(0).getAsInt();
                y = p.get(1).getAsInt();
                z = p.get(2).getAsInt();
            }
        }
        return NetworkMapService.summary(player, dim, x, y, z);
    }
}
