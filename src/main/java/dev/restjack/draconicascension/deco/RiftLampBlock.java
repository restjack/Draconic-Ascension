package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Rift lamp (#129): a Redstone Lamp with a redstone mode. {@link #LIT} still means "gets a signal" (vanilla's rule,
 * so old saves read the same); {@link LightMode#MODE} says whether that lights it: With signal by default, Without
 * signal for the old inverted lamp (a hidden block of this class). Sneak + use with an empty hand: next mode.
 * <p>
 * #71: lamps of the same block next to each other join into one big lamp ({@link JoinSides}, {@link DecoJoin}).
 * <p>
 * #293: in Always on it doesn't write {@link #LIT} on redstone changes (its light doesn't change, and each write
 * remeshes the section); {@link LightMode#set} reads the signal again on a mode change.
 */
public class RiftLampBlock extends RedstoneLampBlock {
    /** {@code mode}: the redstone mode it places in (and an old save without the property loads in). */
    public RiftLampBlock(BlockBehaviour.Properties props, LightMode mode) {
        super(props);
        registerDefaultState(JoinSides.single(defaultBlockState().setValue(LightMode.MODE, mode)));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = LightMode.placeAs(this, super.getStateForPlacement(context)); // an old inverted lamp places the plain one
        return state == null ? null : JoinSides.connect(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        JoinSides.onPlace(state, level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (state.getValue(LightMode.MODE) == LightMode.ALWAYS_ON) return; // #293: the signal does nothing, so don't store it
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LightMode.MODE) == LightMode.ALWAYS_ON) return; // #293: a turn-off tick queued before the mode change
        super.tick(state, level, pos, random);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return JoinSides.update(super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random), dir, neighbour);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return JoinSides.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return JoinSides.mirror(state, mirror);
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
        JoinSides.addTo(builder);
    }
}
