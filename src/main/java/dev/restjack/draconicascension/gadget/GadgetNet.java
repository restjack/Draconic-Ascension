package dev.restjack.draconicascension.gadget;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.NetRate;
import net.minecraft.core.BlockPos;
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
 * Screen traffic for the Compact Energy Core and the Rift Magnet: one small JSON object each way (the Field Crystal's
 * pattern). Up: {x,y,z,a,...} a screen action or "get". Down: the block's screen state for that player.
 */
public final class GadgetNet {
    private GadgetNet() {}

    private static final double REACH_SQ = 16 * 16;

    /** A block entity with a gadget screen. Values from the client are validated in {@link #action}; it is never trusted. */
    public interface Screen {
        JsonObject screenState(ServerPlayer viewer);

        void action(ServerPlayer player, JsonObject msg);
    }

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "gadget_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(200_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "gadget_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(4_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: GadgetClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
                BlockPos pos = new BlockPos(msg.get("x").getAsInt(), msg.get("y").getAsInt(), msg.get("z").getAsInt());
                var level = player.level();
                if (!level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > REACH_SQ) return;
                if (!(level.getBlockEntity(pos) instanceof Screen tile)) return;
                if ("get".equals(msg.get("a").getAsString())
                        && !NetRate.SERVER.allow(player.getUUID(), "gadget_get@" + pos.asLong(), level.getServer().getTickCount(), NetRate.GET)) return; // audit L7
                tile.action(player, msg);
                send(player, tile);
            } catch (Exception e) {
                dev.restjack.draconicascension.NetLog.bad("Gadget screen action", player, payload.json(), e);
            }
        });
    }

    public static void send(ServerPlayer player, Screen tile) {
        if (player.connection.hasChannel(Down.TYPE)) PacketDistributor.sendToPlayer(player, new Down(tile.screenState(player).toString()));
    }
}
