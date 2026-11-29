package dev.restjack.draconicascension.rift;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift screen traffic, one JSON object each way (same pattern as WardNet). Up: {x,y,z,a,...} for a block. Down: the
 * state; "say" a status line; "closed" when the screen should close.
 */
public final class RiftNet {
    private RiftNet() {}

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(1_000_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(20_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: RiftClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                handle(player, JsonParser.parseString(payload.json()).getAsJsonObject());
            } catch (Exception e) {
                DraconicAscension.LOG.warn("Rift action from {} failed: {}", player.getGameProfile().name(), payload.json(), e);
            }
        });
    }

    private static void handle(ServerPlayer player, JsonObject msg) {
        RiftNode n = RiftUi.nodeAt(player, new BlockPos(msg.get("x").getAsInt(), msg.get("y").getAsInt(), msg.get("z").getAsInt()));
        if (n == null) return;
        RiftUi.Reply r = RiftUi.action(player, n, msg);
        String page = msg.has("page") ? msg.get("page").getAsString() : msg.get("a").getAsString();
        JsonObject out = RiftUi.state(player, n, page);
        if (r != null) out.add("say", say(r));
        send(player, out);
    }

    private static JsonObject say(RiftUi.Reply r) {
        JsonObject s = new JsonObject();
        s.addProperty("k", r.key());
        JsonArray a = new JsonArray();
        for (String x : r.args()) a.add(x);
        s.add("n", a);
        return s;
    }

    private static void send(ServerPlayer p, JsonObject o) {
        if (p.connection.hasChannel(Down.TYPE)) PacketDistributor.sendToPlayer(p, new Down(o.toString()));
    }
}
