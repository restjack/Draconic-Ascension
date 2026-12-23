package dev.restjack.draconicascension.companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #671: the Crystal Companion screen's traffic, one small JSON object each way like the gadget screens' packets, but
 * tied to an entity, not a block. Up: {@code {e, a, ...}} (the companion's entity id and an action). Down: its state
 * for the owner, with {@code open} when the screen should open. Every Up is checked in {@link CompanionScreen#handle}.
 */
public final class CompanionNet {
    private CompanionNet() {}

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "companion_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(20_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "companion_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(4_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: CompanionScreens
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
                JsonObject reply = CompanionScreen.handle(player, msg);
                if (reply != null) send(player, reply);
            } catch (Exception e) {
                dev.restjack.draconicascension.NetLog.bad("Crystal Companion screen action", player, payload.json(), e);
            }
        });
        CompanionScreen.sender = CompanionNet::send;
    }

    public static void send(ServerPlayer player, JsonObject state) {
        if (player.connection != null && player.connection.hasChannel(Down.TYPE)) PacketDistributor.sendToPlayer(player, new Down(state.toString()));
    }
}
