package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import dev.restjack.draconicascension.JsonNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * 3D sides view (#182): which neighbours of a block can take part in what it moves. The client asks for a block and a
 * {@link Flow}; the server answers with one bit per world side (bit {@code d} set: the block on side {@code d} has the
 * matching storage on the face toward ours). The client can't judge this itself (modded storages may exist on the server
 * only), and it is only a hint: the warning in the view, not the block's own logic.
 */
public final class SidesNet {
    private SidesNet() {}

    /** The view is open on a screen near the block, or on a remote screen: answer within this reach only. */
    private static final double REACH_SQ = 64 * 64;

    /** What a block moves through its sides. */
    public enum Flow {
        ITEMS, ENERGY,
        /** The block's own faces (#69 / #182 step 6, a Weave card's target): bit d = it has item / fluid storage on face d. */
        ITEM_FACES, FLUID_FACES,
        /** Neighbours with fluid storage on the touching face (the Rift Tank, #11). After the first four, so old ids keep their place. */
        FLUIDS,
        /** Weave I/O and Tap sides (#185): bit d = there is a block on side d to read or power (air warns). Last, for the same reason. */
        REDSTONE,
        /** #81: the block's own faces with energy storage (a Weave Tap's energy face). Last, for the same reason. */
        ENERGY_FACES;

        static Flow of(int i) {
            return values()[Math.clamp(i, 0, values().length - 1)];
        }

        /** About the block's own faces, not its neighbours. */
        public boolean self() {
            return this == ITEM_FACES || this == FLUID_FACES || this == ENERGY_FACES;
        }
    }

    public record Ask(BlockPos pos, int flow) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "sides_ask"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Ask::pos, ByteBufCodecs.VAR_INT, Ask::flow, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    public record Answer(BlockPos pos, int flow, int bits) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "sides_answer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Answer::pos, ByteBufCodecs.VAR_INT, Answer::flow, ByteBufCodecs.VAR_INT, Answer::bits, Answer::new);

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Answer.TYPE, Answer.CODEC); // client handler: SidesScene (DAClient)
        registrar.playToServer(Ask.TYPE, Ask.CODEC, (ask, context) -> {
            if (!(context.player() instanceof ServerPlayer p)) return;
            BlockPos pos = ask.pos();
            if (!(p.level() instanceof ServerLevel level) || !level.isLoaded(pos) || p.distanceToSqr(pos.getCenter()) > REACH_SQ) return;
            if (!JsonNet.getAllowed(p, "sides_ask", pos)) return; // one answer per block every few ticks (audit L7)
            JsonNet.send(p, new Answer(pos, ask.flow(), bits(level, pos, Flow.of(ask.flow()))));
        });
    }

    /** One bit per world side: the neighbour there has the {@code flow}'s storage on the face toward {@code pos}. */
    public static int bits(ServerLevel level, BlockPos pos, Flow flow) {
        int bits = 0;
        for (Direction d : Direction.values()) {
            if (flow.self()) {
                boolean has = flow == Flow.ITEM_FACES ? level.getCapability(Capabilities.Item.BLOCK, pos, d) != null
                        : flow == Flow.ENERGY_FACES ? level.getBlockEntity(pos) != null && EnergyUtils.getStorage(level.getBlockEntity(pos), d) != null
                        : level.getCapability(Capabilities.Fluid.BLOCK, pos, d) != null;
                if (has) bits |= 1 << d.get3DDataValue();
                continue;
            }
            BlockPos at = pos.relative(d);
            if (!level.isLoaded(at)) continue;
            boolean has = switch (flow) {
                case ITEMS -> level.getCapability(Capabilities.Item.BLOCK, at, d.getOpposite()) != null;
                case FLUIDS -> level.getCapability(Capabilities.Fluid.BLOCK, at, d.getOpposite()) != null;
                case ITEM_FACES, FLUID_FACES, ENERGY_FACES -> false;
                case REDSTONE -> !level.getBlockState(at).isAir();
                case ENERGY -> {
                    var be = level.getBlockEntity(at);
                    yield be != null && EnergyUtils.getStorage(be, d.getOpposite()) != null;
                }
            };
            if (has) bits |= 1 << d.get3DDataValue();
        }
        return bits;
    }
}
