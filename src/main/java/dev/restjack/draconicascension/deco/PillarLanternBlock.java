package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Crystal lantern: a vanilla lantern (standing or hanging) with the taller pillar shape of our model. Since #129 it has
 * a redstone mode ({@link LightMode#MODE}, Always on by default, so old lanterns stay lit) and {@link #POWERED} ("gets a
 * signal"). Sneak + use with an empty hand: next mode.
 * <p>
 * #71: a standing lantern can stand on a standing lantern of the same block, and they join into a taller pillar
 * ({@link #DOWN} / {@link #UP}: the same lantern below / above; {@link DecoJoin#stack}). Both false is the old look.
 */
public class PillarLanternBlock extends LanternBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final VoxelShape SHAPE_STANDING = Block.box(5, 0, 5, 11, 14, 11);
    private static final VoxelShape SHAPE_HANGING = Block.box(5, 1, 5, 11, 16, 11);
    /** #71: a lantern with the same lantern on top reaches the top of its block. */
    private static final VoxelShape SHAPE_PILLAR = Block.box(5, 0, 5, 11, 16, 11);
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN, UP = BlockStateProperties.UP;

    public PillarLanternBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(POWERED, false).setValue(LightMode.MODE, LightMode.ALWAYS_ON)
                .setValue(DOWN, false).setValue(UP, false));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HANGING) ? SHAPE_HANGING : state.getValue(UP) ? SHAPE_PILLAR : SHAPE_STANDING;
    }

    /** #71: a standing lantern of this very block (same tier): one can stand on it, and they join. */
    boolean standingSame(BlockState other) {
        return other.getBlock() == this && !other.getValue(HANGING);
    }

    /** {@code state} with its pillar sides worked out (only standing lanterns join, and only while the switch is on). */
    BlockState stacked(BlockState state, LevelReader level, BlockPos pos) {
        boolean on = !state.getValue(HANGING) && JoinSides.enabled();
        return state.setValue(DOWN, on && standingSame(level.getBlockState(pos.below())))
                .setValue(UP, on && standingSame(level.getBlockState(pos.above())));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        // #71: a standing lantern also stands on the same standing lantern (even with joining switched off, so a pillar never falls)
        return (!state.getValue(HANGING) && standingSame(level.getBlockState(pos.below()))) || super.canSurvive(state, level, pos);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : stacked(state.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos())),
                context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide() || level.getBlockState(pos) != state) return;
        BlockState joined = stacked(state, level, pos);
        if (joined != state) level.setBlock(pos, joined, Block.UPDATE_CLIENTS);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState out = super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
        if (!out.is(this) || dir.getAxis() != Direction.Axis.Y) return out;
        boolean join = !out.getValue(HANGING) && JoinSides.enabled() && standingSame(neighbour);
        return out.setValue(dir == Direction.UP ? UP : DOWN, join);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        // #264: Always on ignores the signal, so don't write it (each write remeshes the section); LightMode.set reads it again
        if (level.isClientSide() || state.getValue(LightMode.MODE) == LightMode.ALWAYS_ON) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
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
        builder.add(POWERED, LightMode.MODE, DOWN, UP);
    }
}
