package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.JsonNet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Catalyst traffic, one JSON object each way (same pattern as FieldNet). Up: {x,y,z,a}: "get" (screen poll or world
 * overlay, about once a second) or "red" with "d" (+1 / -1). Down: the network snapshot plus the Catalyst's settings.
 */
public final class CatalystNet {
    private CatalystNet() {}

    /** Screen actions: the player must be near, like a container. */
    private static final double REACH_SQ = 16 * 16;
    /** Overlay reads: the overlay is drawn by the block's renderer, which is visible this far. */
    static final double VIEW_SQ = 160 * 160;

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "catalyst_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC =
                ByteBufCodecs.stringUtf8(1_000_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "catalyst_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC =
                ByteBufCodecs.stringUtf8(2_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: CatalystClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer p)) return;
            JsonNet.up(p, payload.json(), "Crystal Network Monitor request", VIEW_SQ, (player, msg, pos, a) -> {
                if (!a.equals("get") && player.distanceToSqr(pos.getCenter()) > REACH_SQ) return; // overlay reads reach further
                if (!(player.level().getBlockEntity(pos) instanceof CatalystTile tile)) return;
                var step = JsonNet.step(player, "catalyst", pos, a, a.equals("red"), tile.mayEdit(player));
                if (step == dev.restjack.draconicascension.NetRate.Step.DROP) return;
                if (step == dev.restjack.draconicascension.NetRate.Step.ACT && a.equals("red") && tile.edit(player))
                    tile.cycleRedstone(msg.has("d") ? Integer.signum(msg.get("d").getAsInt()) : 1);
                // owner, their team or an op see the whole network; anyone else status and counts only (audit L6)
                boolean all = tile.seesAll(player);
                JsonObject st = all ? tile.screenState() : CatalystLogic.limited(tile.screenState());
                st.addProperty("edit", all);
                st.addProperty("owner", all ? tile.ownerName() : "");
                JsonNet.send(player, new Down(st.toString()));
            });
        });
    }
}
