package dev.restjack.draconicascension.shield;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Shield Gauntlet dome packet (#500), server to client: one player's shield mode, tier and radius, so every client near
 * them draws the dome ({@code ShieldDomes}). Sent only when one of the three changes (a few times a minute at most),
 * and to a player who starts seeing the wearer. The dome is only a look: the server does the blocking.
 */
public final class ShieldNet {
    private ShieldNet() {}

    /** Players further away than this don't get the dome. */
    static final double SEND_RANGE = 128;

    public record Dome(int entity, int tier, int mode, float radius) implements CustomPacketPayload {
        public static final Type<Dome> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shield_dome"));
        static final StreamCodec<RegistryFriendlyByteBuf, Dome> CODEC = StreamCodec.of((buf, d) -> {
            buf.writeVarInt(d.entity);
            buf.writeByte(d.tier);
            buf.writeByte(d.mode);
            buf.writeFloat(d.radius);
        }, buf -> new Dome(buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readFloat()));

        public ShieldMath.Mode modeEnum() {
            return ShieldMath.Mode.of(mode);
        }

        @Override
        public Type<Dome> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Dome.TYPE, Dome.CODEC); // client handler: ShieldClient
    }

    static Dome dome(Player wearer, ShieldService.State s) {
        return new Dome(wearer.getId(), Math.max(0, s.tier), s.mode.ordinal(), s.radius);
    }

    /** Sends the wearer's dome to every real player near them who has DA (the wearer too). */
    static void sendNear(Player wearer, ShieldService.State s) {
        if (!(wearer.level() instanceof ServerLevel level)) return;
        Dome dome = dome(wearer, s);
        double r2 = SEND_RANGE * SEND_RANGE;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(wearer) > r2) continue;
            sendTo(p, dome);
        }
    }

    static void sendTo(ServerPlayer p, Dome dome) {
        if (p instanceof FakePlayer || p.connection == null) return;
        if (p.connection.hasChannel(Dome.TYPE)) PacketDistributor.sendToPlayer(p, dome);
    }
}
