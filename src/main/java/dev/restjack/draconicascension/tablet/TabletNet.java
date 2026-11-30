package dev.restjack.draconicascension.tablet;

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
 * The tablet's screen, wheel and hotkey traffic (job 07): one JSON object each way, like the gadget screens' packets
 * but tied to an item, not a block. Up: {@code {tid, a, ...}}, where {@code tid} is the tablet's UUID, or "worn" for
 * the hotkeys (the first tablet held or worn). Down: the tablet's state for that player. Values from the client are
 * checked in {@link TabletService}.
 */
public final class TabletNet {
    private TabletNet() {}

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "tablet_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(200_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "tablet_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(4_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: TabletClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
                JsonObject reply = TabletService.handle(player, msg);
                if (reply != null) send(player, reply);
            } catch (Exception e) {
                dev.restjack.draconicascension.NetLog.bad("Tablet action", player, payload.json(), e);
            }
        });
    }

    public static void send(ServerPlayer player, JsonObject state) {
        if (player.connection.hasChannel(Down.TYPE)) PacketDistributor.sendToPlayer(player, new Down(state.toString()));
    }
}
