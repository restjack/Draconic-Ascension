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
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #224: the Decorative Crystal picker's packet: the client picked a value ({@link Set}) for one choice of the crystal in
 * a hand, or of the placed crystal at a position. The server checks the choice, the value, the item or block and the
 * reach before changing anything. Same pattern as the Crystal Light's {@link LightShapeNet}.
 */
public final class DecoCrystalNet {
    private DecoCrystalNet() {}

    /** The choices, in the picker's order; a {@link Set}'s {@code what} is the index. */
    public static final List<Property<?>> CHOICES = List.of(DecoCrystalBlock.STYLE, DecoCrystalBlock.TIER, DecoCrystalBlock.BASE,
            DecoCrystalBlock.TILTED, DecoCrystalBlock.LIGHT, DecoCrystalBlock.MOTION);
    public static final int STYLE = 0, TIER = 1, BASE = 2, TILTED = 3, LIGHT = 4, MOTION = 5;

    /** Opens the picker (set by the client; a no-op on a dedicated server). hand null = the placed crystal at pos. */
    public interface Opener {
        void open(@Nullable InteractionHand hand, @Nullable BlockPos pos, BlockState current);
    }

    public static Opener opener = (hand, pos, current) -> {};

    /** what: a {@link #CHOICES} index; value: the index in that property's values; hand: 0 main, 1 off, -1 the placed crystal at pos. */
    public record Set(int what, int value, int hand, BlockPos pos) implements CustomPacketPayload {
        public static final Type<Set> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "deco_crystal_set"));
        static final StreamCodec<RegistryFriendlyByteBuf, Set> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Set::what, ByteBufCodecs.VAR_INT, Set::value, ByteBufCodecs.VAR_INT, Set::hand,
                BlockPos.STREAM_CODEC, Set::pos, Set::new);
        @Override public Type<Set> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(Set.TYPE, Set.CODEC, (p, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, p);
        });
    }

    /** The server half; false when refused. */
    public static boolean apply(ServerPlayer player, Set p) {
        if (p.what() < 0 || p.what() >= CHOICES.size()) return false;
        Property<?> prop = CHOICES.get(p.what());
        if (p.value() < 0 || p.value() >= prop.getPossibleValues().size()) return false;
        if (p.hand() < 0) {
            if (!player.isWithinBlockInteractionRange(p.pos(), 1.0)) return false;
            // #541: not in someone else's claim or spawn protection, and not in adventure mode
            if (!player.mayBuild() || !player.level().mayInteract(player, p.pos())) return false;
            return set(player.level(), p.pos(), p.what(), p.value());
        }
        if (p.hand() > 1) return false;
        ItemStack stack = player.getItemInHand(p.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (!isCrystal(stack)) return false;
        set(stack, p.what(), p.value());
        return true;
    }

    public static boolean isCrystal(ItemStack stack) {
        return stack.getItem() instanceof BlockItem b && b.getBlock() instanceof DecoCrystalBlock;
    }

    /** The state the item will place (facing aside): the block's default with the item's picked choices. */
    public static BlockState stateOf(ItemStack stack) {
        BlockState state = Deco.CRYSTAL.get().defaultBlockState();
        return stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).apply(state);
    }

    /** Sets choice {@code what} to its {@code value}-th value on the item. */
    public static void set(ItemStack stack, int what, int value) {
        BlockState state = with(stateOf(stack), CHOICES.get(what), value);
        BlockItemStateProperties props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        stack.set(DataComponents.BLOCK_STATE, withValue(props, state, CHOICES.get(what)));
    }

    /** Sets choice {@code what} to its {@code value}-th value on the placed crystal; false when there is none. */
    public static boolean set(Level level, BlockPos pos, int what, int value) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DecoCrystalBlock)) return false;
        BlockState next = with(state, CHOICES.get(what), value);
        if (next == state) return true;
        level.setBlock(pos, next, Block.UPDATE_ALL); // #365: Animated gains its block entity, Still drops it (DecoCrystalBlock.onPlace)
        return true;
    }

    /** The state with choice {@code what} set to its {@code value}-th value. */
    public static BlockState with(BlockState state, int what, int value) {
        return with(state, CHOICES.get(what), value);
    }

    /**
     * The picker's next value index for choice {@code what}, {@code step} 1 (click) or -1 (right-click), wrapping. #361:
     * the look (motion) cycles only Still and Animated; an old bob counts as Animated.
     */
    public static int next(BlockState state, int what, int step) {
        if (what == MOTION)
            return Math.floorMod(DecoCrystalLook.look(index(state, what)) + step, DecoCrystalLook.LOOKS);
        return Math.floorMod(index(state, what) + step, CHOICES.get(what).getPossibleValues().size());
    }

    /** The index of the state's value for choice {@code what} (in the property's value order). */
    public static int index(BlockState state, int what) {
        return indexOf(state, CHOICES.get(what));
    }

    private static <T extends Comparable<T>> int indexOf(BlockState state, Property<T> prop) {
        return prop.getPossibleValues().indexOf(state.getValue(prop));
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> prop, int value) {
        return state.setValue(prop, prop.getPossibleValues().get(value));
    }

    private static <T extends Comparable<T>> BlockItemStateProperties withValue(BlockItemStateProperties props, BlockState state, Property<T> prop) {
        return props.with(prop, state.getValue(prop));
    }
}
