package dev.restjack.draconicascension.elevator;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Elevator Crystal key packet (#358): the client saw the jump ({@code up}) or sneak key go down while its player stood
 * on an Elevator Crystal ({@code ElevatorClient}). One boolean; the server trusts nothing else and checks the block
 * under the player, the target, the energy and the cooldown itself ({@link ElevatorBlock#use}).
 */
public final class ElevatorNet {
    private ElevatorNet() {}

    public record Use(boolean up) implements CustomPacketPayload {
        public static final Type<Use> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "elevator_use"));
        static final StreamCodec<RegistryFriendlyByteBuf, Use> CODEC = ByteBufCodecs.BOOL.map(Use::new, Use::up).cast();

        @Override
        public Type<Use> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(Use.TYPE, Use.CODEC, (use, context) -> {
            if (context.player() instanceof ServerPlayer p) ElevatorBlock.use(p, use.up());
        });
    }
}
