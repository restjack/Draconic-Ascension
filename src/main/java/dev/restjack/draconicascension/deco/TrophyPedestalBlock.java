package dev.restjack.draconicascension.deco;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
 * with an empty hand (or with anything while it holds one) to take it back. No function beyond that.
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

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrophyPedestalTile tile) || stack.isEmpty() || !tile.item().isEmpty())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) tile.setItem(stack.consumeAndReturn(1, player));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrophyPedestalTile tile) || tile.item().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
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
