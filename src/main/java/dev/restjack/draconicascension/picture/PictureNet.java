package dev.restjack.draconicascension.picture;

import com.google.gson.JsonObject;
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
 * Job 08: the only packet pictures need. After a pedestal or tablet trip to a saved point the server tells that
 * player's client where they arrived (owner and point UUIDs, the point's dimension and block, the landing), so the
 * client can take the point's picture there. Pictures themselves never travel: they stay on the player's computer.
 */
public final class PictureNet {
    private PictureNet() {}

    public record Arrived(String json) implements CustomPacketPayload {
        public static final Type<Arrived> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "picture_arrived"));
        static final StreamCodec<RegistryFriendlyByteBuf, Arrived> CODEC = ByteBufCodecs.stringUtf8(1_000).map(Arrived::new, Arrived::json).cast();
        @Override public Type<Arrived> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Arrived.TYPE, Arrived.CODEC); // client handler: PictureClient
    }

    /**
     * {@code sp} has just landed after a trip to point {@code point} of the pedestal or tablet {@code owner}; the point
     * itself is at {@code x y z} in {@code dim}.
     */
    public static void arrived(ServerPlayer sp, UUID owner, UUID point, String dim, double x, double y, double z) {
        if (owner == null || point == null || !sp.connection.hasChannel(Arrived.TYPE)) return;
        JsonObject o = new JsonObject();
        o.addProperty("o", owner.toString());
        o.addProperty("p", point.toString());
        o.addProperty("d", dim);
        o.addProperty("px", (int) Math.floor(x));
        o.addProperty("py", (int) Math.floor(y + 1e-6));
        o.addProperty("pz", (int) Math.floor(z));
        o.addProperty("lx", sp.getX());
        o.addProperty("ly", sp.getY());
        o.addProperty("lz", sp.getZ());
        PacketDistributor.sendToPlayer(sp, new Arrived(o.toString()));
    }
}
