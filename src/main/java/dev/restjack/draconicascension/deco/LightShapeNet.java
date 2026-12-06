package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The crystal light shape picker's one packet: the client picked {@code shape} for the light in a hand, or for the
 * placed light at a position. The server checks the shape, the item or block, and the reach before changing anything.
 */
public final class LightShapeNet {
    private LightShapeNet() {}

    /** Opens the picker (set by the client; a no-op on a dedicated server). hand null = the placed light at pos. */
    public interface Opener {
        void open(@Nullable InteractionHand hand, @Nullable BlockPos pos, int current);
    }

    public static Opener opener = (hand, pos, current) -> {};

    /** hand: 0 main, 1 off, -1 the placed light at pos. */
    public record Pick(int shape, int hand, BlockPos pos) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "light_shape"));
        static final StreamCodec<RegistryFriendlyByteBuf, Pick> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pick::shape, ByteBufCodecs.VAR_INT, Pick::hand, BlockPos.STREAM_CODEC, Pick::pos, Pick::new);
        @Override public Type<Pick> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(Pick.TYPE, Pick.CODEC, (p, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, p);
        });
    }

    /** The server half; false when the pick was refused. */
    public static boolean apply(ServerPlayer player, Pick p) {
        if (p.shape() < 0 || p.shape() >= LightShapes.COUNT) return false;
        if (p.hand() < 0) {
            if (!player.isWithinBlockInteractionRange(p.pos(), 1.0)) return false;
            return setShape(player.level(), p.pos(), p.shape());
        }
        if (p.hand() > 1) return false;
        ItemStack stack = player.getItemInHand(p.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (!isLight(stack)) return false;
        setShape(stack, p.shape());
        return true;
    }

    public static boolean isLight(ItemStack stack) {
        return stack.getItem() instanceof BlockItem b && b.getBlock() instanceof CrystalLightBlock;
    }

    /** The shape an item will place (cube when it has none). */
    public static int shapeOf(ItemStack stack) {
        Integer s = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(CrystalLightBlock.SHAPE);
        return s == null ? LightShapes.DEFAULT : s;
    }

    public static void setShape(ItemStack stack, int shape) {
        stack.set(DataComponents.BLOCK_STATE, stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .with(CrystalLightBlock.SHAPE, shape));
    }

    public static boolean setShape(Level level, BlockPos pos, int shape) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CrystalLightBlock)) return false;
        level.setBlock(pos, state.setValue(CrystalLightBlock.SHAPE, shape), Block.UPDATE_ALL);
        return true;
    }
}
