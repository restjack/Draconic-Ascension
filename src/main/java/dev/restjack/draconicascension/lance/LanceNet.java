package dev.restjack.draconicascension.lance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Chaos Lance shot packet (#374), server to client: where one beam ran and its tier, so every player near it draws the
 * beam ({@code LanceClient}). The beam is only a look: the server has already done the hits.
 */
public final class LanceNet {
    private LanceNet() {}

    /** Players further away than this don't get the beam. */
    static final double SEND_RANGE = 128;

    public record Shot(double fx, double fy, double fz, double tx, double ty, double tz, int tier) implements CustomPacketPayload {
        public static final Type<Shot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "lance_shot"));
        static final StreamCodec<RegistryFriendlyByteBuf, Shot> CODEC = StreamCodec.of((buf, s) -> {
            buf.writeDouble(s.fx).writeDouble(s.fy).writeDouble(s.fz);
            buf.writeDouble(s.tx).writeDouble(s.ty).writeDouble(s.tz);
            buf.writeByte(s.tier);
        }, buf -> new Shot(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readByte()));

        Shot(Vec3 from, Vec3 to, int tier) {
            this(from.x, from.y, from.z, to.x, to.y, to.z, tier);
        }

        @Override
        public Type<Shot> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Shot.TYPE, Shot.CODEC); // client handler: LanceClient
    }

    /** Sends the beam to every real player near it who has DA (the shooter too). */
    static void send(ServerLevel level, Vec3 from, Vec3 to, int tier) {
        Shot shot = new Shot(from, to, tier);
        double r2 = SEND_RANGE * SEND_RANGE;
        for (ServerPlayer p : level.players()) {
            if (p instanceof FakePlayer || p.distanceToSqr(from) > r2 && p.distanceToSqr(to) > r2) continue;
            if (p.connection != null && p.connection.hasChannel(Shot.TYPE)) PacketDistributor.sendToPlayer(p, shot);
        }
    }
}
