package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * #311: a Crystal Fence Gate that joins the same gate (same tier and facing) stacked on or under it into one tall gate,
 * like the lanterns' pillar ({@link DecoJoin#stack}). {@link #UP} and {@link #DOWN} are true while such a gate sits
 * there; the models then carry the gate on to the block edge with no frame line between the two. The gates of a stack
 * open and close together, by hand or by redstone (any one powered opens them all). Breaking one leaves the other a
 * normal gate. Old saves have no {@code up} / {@code down}: they load as false (a single gate, as before) and join
 * when a gate next to them changes.
 */
public class CrystalGateBlock extends FenceGateBlock {
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    /** The tallest stack that moves together (a stack is 2 high in a doorway; this only bounds the walk). */
    static final int MAX_STACK = 16;

    public CrystalGateBlock(BlockBehaviour.Properties props, net.minecraft.sounds.SoundEvent open, net.minecraft.sounds.SoundEvent close) {
        super(props, open, close);
        registerDefaultState(defaultBlockState().setValue(UP, false).setValue(DOWN, false));
    }

    /** True when {@code other} is the very same gate (same tier) with the same facing. */
    public static boolean joins(BlockState self, BlockState other) {
        return other.getBlock() == self.getBlock() && other.getValue(FACING) == self.getValue(FACING);
    }

    /** {@code state} with {@link #UP} and {@link #DOWN} worked out from the blocks above and below. */
    public static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(UP, joins(state, level.getBlockState(pos.above())))
                .setValue(DOWN, joins(state, level.getBlockState(pos.below())));
    }

    /** Every gate of the stack {@code pos} is in, bottom to top (just {@code pos} for a single gate). */
    public static List<BlockPos> stack(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos bottom = pos;
        for (int i = 0; i < MAX_STACK && joins(state, level.getBlockState(bottom.below())); i++) bottom = bottom.below();
        List<BlockPos> out = new ArrayList<>();
        out.add(bottom);
        for (BlockPos p = bottom; out.size() < MAX_STACK && joins(state, level.getBlockState(p.above())); ) {
            p = p.above();
            out.add(p);
        }
        return out;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        // Placed on or under a gate of this tier facing either way along the same line: take its facing and open state,
        // so the two join (a gate flips its facing when opened from the other side).
        for (BlockPos n : new BlockPos[]{pos.below(), pos.above()}) {
            BlockState other = level.getBlockState(n);
            if (other.getBlock() == this && other.getValue(FACING).getAxis() == state.getValue(FACING).getAxis()) {
                state = state.setValue(FACING, other.getValue(FACING)).setValue(OPEN, other.getValue(OPEN) || state.getValue(POWERED));
                break;
            }
        }
        return connect(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState out = super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
        if (dir == Direction.UP) return out.setValue(UP, joins(out, neighbour));
        if (dir == Direction.DOWN) return out.setValue(DOWN, joins(out, neighbour));
        return out;
    }

    /** Opened or closed by hand: the rest of the stack follows (open state and facing). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        List<BlockPos> stack = stack(level, pos, state);
        InteractionResult result = super.useWithoutItem(state, level, pos, player, hit);
        BlockState now = level.getBlockState(pos);
        if (stack.size() > 1 && now.getBlock() == this) follow(level, stack, now.getValue(OPEN), now.getValue(FACING), false);
        return result;
    }

    /**
     * By redstone: the stack is powered while any of its gates gets a signal. Like a single gate it opens when that
     * starts and closes when it stops; each gate keeps its own {@link #POWERED}.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide()) return;
        List<BlockPos> stack = stack(level, pos, state);
        if (stack.size() == 1) {
            super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
            return;
        }
        boolean was = false, now = false;
        for (BlockPos p : stack) {
            was |= level.getBlockState(p).getValue(POWERED);
            now |= level.hasNeighborSignal(p);
        }
        Boolean open = was != now ? now : null;
        boolean moved = open != null && level.getBlockState(pos).getValue(OPEN) != open;
        follow(level, stack, open, state.getValue(FACING), true);
        if (moved) {
            level.playSound(null, pos, open ? openSound : closeSound, SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
            level.gameEvent(null, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        }
    }

    /**
     * Sets every gate of {@code stack} to {@code open} (null: unchanged) and {@code facing}; with {@code power} each
     * gate's {@link #POWERED} is set from its own signal. Then joins them again.
     */
    private void follow(Level level, List<BlockPos> stack, @Nullable Boolean open, Direction facing, boolean power) {
        for (BlockPos p : stack) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() != this) continue;
            BlockState n = s.setValue(FACING, facing);
            if (open != null) n = n.setValue(OPEN, open);
            if (power) n = n.setValue(POWERED, level.hasNeighborSignal(p));
            if (n != s) level.setBlock(p, n, Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        }
        for (BlockPos p : stack) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() != this) continue;
            BlockState n = connect(s, level, p);
            if (n != s) level.setBlock(p, n, Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UP, DOWN);
    }
}
