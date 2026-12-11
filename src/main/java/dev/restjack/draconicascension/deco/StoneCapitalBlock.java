package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * #355: a Stone Capital, one per tier: the wide carved top of a pillar for temple and throne-room builds. A full block
 * (collision, light, walls and fences join it like any full block); the look flares out past the block on each side,
 * with a 1 px echinus and a 2 px abacus. A side with a full solid block next to it (another capital, a pillar, a wall of
 * stone) is {@code true} in {@link #CLOSED} and draws no overhang there, so the overhang never pokes into a neighbour or
 * flickers against it: a row of capitals reads as one long carved band.
 */
public class StoneCapitalBlock extends Block {
    public static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
    /** Per side: true while a full solid block sits there (no overhang drawn). */
    public static final java.util.Map<Direction, BooleanProperty> CLOSED = PipeBlock.PROPERTY_BY_DIRECTION;

    public StoneCapitalBlock(BlockBehaviour.Properties props) {
        super(props);
        BlockState s = defaultBlockState();
        for (Direction d : SIDES) s = s.setValue(CLOSED.get(d), false);
        registerDefaultState(s);
    }

    /**
     * The side a standing pillar it ends sits on: under a capital, above a base ({@link StoneBaseBlock}, #364). The
     * pillar there shows no cap at that end ({@link StonePillarBlock#joins}).
     */
    public Direction pillarSide() {
        return Direction.DOWN;
    }

    /** Whether {@code neighbour} closes the side it touches: a full, solid block. */
    public static boolean closes(BlockState neighbour) {
        return neighbour.isSolidRender();
    }

    /** {@code state} with every side worked out from the blocks around {@code pos}. */
    public static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction d : SIDES) state = state.setValue(CLOSED.get(d), closes(level.getBlockState(pos.relative(d))));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return dir.getAxis().isVertical() ? state : state.setValue(CLOSED.get(dir), closes(neighbour));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state;
        for (Direction d : SIDES) out = out.setValue(CLOSED.get(rotation.rotate(d)), state.getValue(CLOSED.get(d)));
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state;
        for (Direction d : SIDES) out = out.setValue(CLOSED.get(mirror.mirror(d)), state.getValue(CLOSED.get(d)));
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction d : SIDES) builder.add(CLOSED.get(d));
    }
}
