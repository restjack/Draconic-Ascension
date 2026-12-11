package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * #354: every DA wall (the Crystal Walls and the plain stone walls). A vanilla wall that also joins a Crystal Fence
 * ({@link CrystalFenceBlock}) next to it; the fence joins back. Vanilla walls already join fence gates and other walls.
 * Vanilla's connection code is private, so the side and post rules are copied here (same shapes, same results).
 */
public class DecoWallBlock extends WallBlock {
    private static final VoxelShape TEST_SHAPE_POST = Block.column(2.0, 0.0, 16.0);
    private static final Map<Direction, VoxelShape> TEST_SHAPES_WALL = Shapes.rotateHorizontal(Block.boxZ(2.0, 16.0, 0.0, 9.0));

    public DecoWallBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    /** Whether a wall joins {@code state} beside it, besides vanilla's rules: the Crystal Fences. */
    public static boolean joinsExtra(BlockState state) {
        return state.getBlock() instanceof CrystalFenceBlock;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : rejoin(context.getLevel(), context.getClickedPos(), state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockState out = super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
        return directionToNeighbour.getAxis().isVertical() || !out.is(this) ? out : rejoin(level, pos, out);
    }

    /** Adds the sides that face a Crystal Fence; returns {@code state} itself when there are none to add. */
    private BlockState rejoin(LevelReader level, BlockPos pos, BlockState state) {
        boolean n = joined(level, pos, state, Direction.NORTH), e = joined(level, pos, state, Direction.EAST);
        boolean s = joined(level, pos, state, Direction.SOUTH), w = joined(level, pos, state, Direction.WEST);
        if (n == on(state, NORTH) && e == on(state, EAST) && s == on(state, SOUTH) && w == on(state, WEST)) return state;
        BlockPos topPos = pos.above();
        BlockState top = level.getBlockState(topPos);
        VoxelShape above = top.getCollisionShape(level, topPos).getFaceShape(Direction.DOWN);
        BlockState sides = state.setValue(NORTH, side(n, above, Direction.NORTH)).setValue(EAST, side(e, above, Direction.EAST))
                .setValue(SOUTH, side(s, above, Direction.SOUTH)).setValue(WEST, side(w, above, Direction.WEST));
        return sides.setValue(UP, raisePost(sides, top, above));
    }

    private static boolean joined(LevelReader level, BlockPos pos, BlockState state, Direction dir) {
        return on(state, PROPERTY_BY_DIRECTION.get(dir)) || joinsExtra(level.getBlockState(pos.relative(dir)));
    }

    private static boolean on(BlockState state, EnumProperty<WallSide> side) {
        return state.getValue(side) != WallSide.NONE;
    }

    private static boolean covered(VoxelShape above, VoxelShape test) {
        return !Shapes.joinIsNotEmpty(test, above, BooleanOp.ONLY_FIRST);
    }

    private static WallSide side(boolean connected, VoxelShape above, Direction dir) {
        return !connected ? WallSide.NONE : covered(above, TEST_SHAPES_WALL.get(dir)) ? WallSide.TALL : WallSide.LOW;
    }

    /** Vanilla's post rule (WallBlock.shouldRaisePost). */
    private static boolean raisePost(BlockState state, BlockState top, VoxelShape above) {
        if (top.getBlock() instanceof WallBlock && top.getValue(UP)) return true;
        WallSide north = state.getValue(NORTH), south = state.getValue(SOUTH), east = state.getValue(EAST), west = state.getValue(WEST);
        boolean nn = north == WallSide.NONE, sn = south == WallSide.NONE, en = east == WallSide.NONE, wn = west == WallSide.NONE;
        if (nn && sn && wn && en || nn != sn || wn != en) return true;
        if (north == WallSide.TALL && south == WallSide.TALL || east == WallSide.TALL && west == WallSide.TALL) return false;
        return top.is(BlockTags.WALL_POST_OVERRIDE) || covered(above, TEST_SHAPE_POST);
    }
}
