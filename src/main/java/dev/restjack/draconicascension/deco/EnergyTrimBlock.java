package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * Energy trim: a 2 px strip with a glowing line, on any face (floor, wall, ceiling). {@link #FACING} points away from
 * the block it sits on. The four side properties in the trim's plane join it to trim next to it on the same face, like
 * redstone dust; the other two stay false.
 * <p>
 * #295: a side is also joined when the trim next to it is the floor (or wall) half of an inside corner whose facing
 * points back at this one, and the bend of an inside corner is drawn by the client model from {@link TrimJoin}. Only
 * the very same block (same tier) joins.
 */
public class EnergyTrimBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateAll(Block.boxZ(16, 14, 16));

    public EnergyTrimBlock(BlockBehaviour.Properties props) {
        super(props);
        BlockState s = stateDefinition.any().setValue(FACING, Direction.UP);
        for (BooleanProperty p : SIDES.values()) s = s.setValue(p, false);
        registerDefaultState(s);
    }

    /** True when {@code other}, at the {@code dir} side of {@code self}, draws a joined arm there ({@link TrimJoin#flat}). */
    static boolean joins(BlockState self, Direction dir, BlockState other) {
        return other.getBlock() == self.getBlock()
                && TrimJoin.flat(side(self.getValue(FACING)), side(dir), side(other.getValue(FACING)));
    }

    /** The {@link DecoJoin.Side} of a direction (the same order). */
    public static DecoJoin.Side side(Direction d) {
        return DecoJoin.Side.values()[d.ordinal()];
    }

    /**
     * #295: how each side of the trim at {@code pos} joins, by {@link TrimJoin#kind}: only the very same block counts.
     * The client model reads this while it builds the chunk mesh.
     */
    public static TrimJoin.Kind kind(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        Block block = state.getBlock();
        return TrimJoin.kind(side(state.getValue(FACING)), side(dir), (dx, dy, dz) -> {
            BlockState there = level.getBlockState(pos.offset(dx, dy, dz));
            return there.getBlock() == block ? side(there.getValue(FACING)) : null;
        });
    }

    /** This state with every in-plane side worked out from the neighbours. */
    BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        for (Direction d : Direction.values())
            state = state.setValue(SIDES.get(d), d.getAxis() != facing.getAxis() && joins(state, d, level.getBlockState(pos.relative(d))));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(defaultBlockState().setValue(FACING, context.getClickedFace()), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos support = pos.relative(facing.getOpposite());
        return level.getBlockState(support).isFaceSturdy(level, support, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        Direction facing = state.getValue(FACING);
        if (dir == facing.getOpposite() && !state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
        if (dir.getAxis() == facing.getAxis()) return state;
        return state.setValue(SIDES.get(dir), joins(state, dir, neighbour));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(SIDES.get(rotation.rotate(d)), state.getValue(SIDES.get(d)));
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
        SIDES.values().forEach(builder::add);
    }
}
