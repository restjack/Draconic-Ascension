package dev.restjack.draconicascension.deco;

import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Trophy pedestal: shows one item floating over its top plate. Use it with an item to put one in (one at a time),
 * with an empty hand (or with anything while it holds one) to take it back; sneak + use with an empty hand turns
 * spinning on / off. Since #127 only the owner (the placer), their team or an op may do these; anyone can look.
 */
public class TrophyPedestalBlock extends BaseEntityBlock {
    public static final MapCodec<TrophyPedestalBlock> CODEC = simpleCodec(TrophyPedestalBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(5, 3, 5, 11, 13, 11),
            Block.box(3, 13, 3, 13, 15, 13));

    public TrophyPedestalBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrophyPedestalTile(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** World use (#127), shown on the item tooltip. */
    public static final KeyHints USE_HINTS = KeyHints.of().rightClick("tooltip.draconicascension.trophy_pedestal.use")
            .sneakRightClick("tooltip.draconicascension.trophy_pedestal.use.sneak");

    static final String MSG = "msg.draconicascension.trophy_pedestal.";

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide() && by instanceof Player p && level.getBlockEntity(pos) instanceof TrophyPedestalTile tile) tile.placedBy(p);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrophyPedestalTile tile)
                || TrophyPedestalRules.of(!tile.item().isEmpty(), stack.isEmpty(), player.isSecondaryUseActive()) != TrophyPedestalRules.Action.PUT)
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer sp && tile.mayEdit(sp)) tile.setItem(stack.consumeAndReturn(1, player));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrophyPedestalTile tile)) return InteractionResult.PASS;
        // reached with an empty hand, or with an item while the pedestal already shows one (the item is not used)
        var action = TrophyPedestalRules.of(!tile.item().isEmpty(), player.getMainHandItem().isEmpty(), player.isSecondaryUseActive());
        if (action == TrophyPedestalRules.Action.NONE || action == TrophyPedestalRules.Action.PUT) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!tile.mayEdit(sp)) return InteractionResult.SUCCESS;
        if (action == TrophyPedestalRules.Action.TOGGLE_SPIN) {
            tile.setSpin(!tile.spins());
            sp.sendOverlayMessage(Component.translatable(MSG + (tile.spins() ? "spin_on" : "spin_off")).withStyle(ChatFormatting.GRAY));
        } else {
            ItemStack out = tile.item();
            tile.setItem(ItemStack.EMPTY);
            if (!player.getInventory().add(out)) player.drop(out, false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        return level.getBlockEntity(pos) instanceof TrophyPedestalTile tile && !tile.item().isEmpty() ? 15 : 0;
    }
}
