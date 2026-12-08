package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Rift lamp (#129): a Redstone Lamp with a redstone mode. {@link #LIT} still means "gets a signal" (vanilla's rule,
 * so old saves read the same); {@link LightMode#MODE} says whether that lights it: With signal by default, Without
 * signal for the old inverted lamp (a hidden block of this class). Sneak + use with an empty hand: next mode.
 */
public class RiftLampBlock extends RedstoneLampBlock {
    /** {@code mode}: the redstone mode it places in (and an old save without the property loads in). */
    public RiftLampBlock(BlockBehaviour.Properties props, LightMode mode) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(LightMode.MODE, mode));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return LightMode.placeAs(this, super.getStateForPlacement(context)); // an old inverted lamp places the plain one
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level.isClientSide()) LightMode.cycle(level, pos, state, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LightMode.MODE);
    }
}
