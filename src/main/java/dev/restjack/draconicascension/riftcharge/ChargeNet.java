package dev.restjack.draconicascension.riftcharge;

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
 * Rift charging screen traffic, one JSON object each way (same pattern as WardNet). Up: {"s":"charger",x,y,z,a,...}
 * for the charger screen or {"s":"page",a,...} for the player's charging page. Down: that screen's state, with "err"
 * carrying a refusal key for the status box.
 */
public final class ChargeNet {
    private ChargeNet() {}

    private static final double REACH_SQ = 16 * 16;

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_charge_down"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(400_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_charge_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(20_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    /**
     * Rift Crystal slots (#53): "open" opens the slot screen (owner, team, channel managers, operators: same rule as the
     * crystal's settings); "get" answers with the slot state for that screen and the Extras page box.
     */
    private static void rslots(ServerPlayer player, JsonObject msg) {
        BlockPos pos = new BlockPos(msg.get("x").getAsInt(), msg.get("y").getAsInt(), msg.get("z").getAsInt());
        var level = player.level();
        if (!level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > REACH_SQ) return;
        if (!(level.getBlockEntity(pos) instanceof dev.restjack.draconicascension.rift.RiftCrystalTile tile)) return;
        boolean edit = dev.restjack.draconicascension.rift.RiftUi.canEdit(tile, player);
        if (msg.get("a").getAsString().equals("open")) {
            if (edit) player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) -> new RiftSlotsMenu(id, inv, tile),
                    tile.getBlockState().getBlock().getName()), pos);
            else player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("msg.draconicascension.rift.no_edit")
                    .withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        JsonObject out = tile.slotState();
        out.addProperty("s", "rslots");
        out.addProperty("x", pos.getX());
        out.addProperty("y", pos.getY());
        out.addProperty("z", pos.getZ());
        out.addProperty("edit", edit);
        if (player.connection.hasChannel(Down.TYPE)) PacketDistributor.sendToPlayer(player, new Down(out.toString()));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Down.TYPE, Down.CODEC); // client handler: ChargeClient
        registrar.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            try {
                JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
                JsonObject out;
                String err;
                if (msg.get("s").getAsString().equals("rslots")) {
                    rslots(player, msg);
                    return;
                }
                if (msg.get("s").getAsString().equals("page")) {
                    err = ChargeService.pageAction(player, msg);
                    out = ChargeService.pageState(player);
                    out.addProperty("s", "page");
                } else {
                    BlockPos pos = new BlockPos(msg.get("x").getAsInt(), msg.get("y").getAsInt(), msg.get("z").getAsInt());
                    var level = player.level();
                    if (!level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > REACH_SQ) return;
                    if (!(level.getBlockEntity(pos) instanceof ChargerTile tile)) return;
                    err = tile.action(player, msg);
                    out = tile.screenState(player);
                    out.addProperty("s", "charger");
                }
                if (err != null) out.addProperty("err", err);
                if (player.connection.hasChannel(Down.TYPE)) PacketDistributor.sendToPlayer(player, new Down(out.toString()));
            } catch (Exception e) {
                DraconicAscension.LOG.warn("Rift charging action from {} failed: {}", player.getGameProfile().name(), payload.json(), e);
            }
        });
    }
}
