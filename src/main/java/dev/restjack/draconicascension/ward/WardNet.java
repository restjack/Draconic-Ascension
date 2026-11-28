package dev.restjack.draconicascension.ward;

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

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Ward Crystal screen traffic, one JSON object each way (same pattern as FieldNet).
 * Up: {x,y,z,a,...}. Down: the screen state; "map" adds the chunk map; "err" carries a refusal key for the status box.
 */
public final class WardNet {
    private WardNet() {}

    private static final double REACH_SQ = 16 * 16;

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "ward_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(400_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "ward_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(20_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: WardClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
                BlockPos pos = new BlockPos(msg.get("x").getAsInt(), msg.get("y").getAsInt(), msg.get("z").getAsInt());
                var level = player.level();
                if (!level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > REACH_SQ) return;
                if (!(level.getBlockEntity(pos) instanceof WardCrystalTile tile)) return;
                String err = tile.action(player, msg);
                if (!player.connection.hasChannel(Down.TYPE)) return;
                String a = msg.get("a").getAsString();
                JsonObject out = a.equals("map") ? tile.mapState(player) : tile.screenState(player);
                if (a.equals("wards")) out.add("wl", tile.wardList(player));
                if (err != null) out.addProperty("err", err);
                JsonObject reply = tile.takeReply();
                if (reply != null) out.add("say", reply);
                PacketDistributor.sendToPlayer(player, new Down(out.toString()));
            } catch (Exception e) {
                DraconicAscension.LOG.warn("Ward Crystal action from {} failed: {}", player.getGameProfile().name(), payload.json(), e);
            }
        });
    }
}
