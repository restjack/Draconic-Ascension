package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.Locale;

/**
 * #355: a Stone Pillar, one per tier. Placed on any axis like a log ({@link #AXIS}: standing, or a sideways beam).
 * Pillars of the same tier on the same axis join ({@link #PART}, the same rule as the lanterns' {@link DecoJoin#stack}):
 * an end cap in the tier colour at each end of the run, a plain middle; a single pillar shows both caps. Along the axis,
 * "bottom" is the end towards down, north or west. A Stone Capital ({@link StoneCapitalBlock}) on top of a standing
 * pillar ends it like another pillar would: the capital is the top; a Stone Base ({@link StoneBaseBlock}, #364) under it
 * is the bottom the same way, so a pillar between a base and a capital shows no caps. Config
 * {@code [decorativeBlocks] connect} false keeps new and changed pillars single. A full block, so walls and fences join it by vanilla's rules (a sturdy face).
 */
public class StonePillarBlock extends RotatedPillarBlock {
    /** Which piece of a run this pillar is. */
    public enum Part implements StringRepresentable {
        SINGLE, BOTTOM, MIDDLE, TOP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The piece for whether a pillar joins the one before it (down, north, west) and after it along the axis. */
        public static Part of(boolean before, boolean after) {
            return switch (DecoJoin.stack(before, after)) {
                case SINGLE -> SINGLE;
                case BOTTOM -> BOTTOM;
                case MIDDLE -> MIDDLE;
                case TOP -> TOP;
            };
        }

        public boolean before() {
            return this == MIDDLE || this == TOP;
        }

        public boolean after() {
            return this == MIDDLE || this == BOTTOM;
        }

        /** The same run read the other way along the axis. */
        public Part flipped() {
            return of(after(), before());
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public StonePillarBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(PART, Part.SINGLE));
    }

    /** Whether {@code other}, the next block towards {@code dir} along the pillar's axis, carries the run on. */
    public static boolean joins(BlockState self, Direction dir, BlockState other) {
        if (!JoinSides.enabled()) return false;
        if (other.getBlock() == self.getBlock()) return other.getValue(AXIS) == self.getValue(AXIS);
        return other.getBlock() instanceof StoneCapitalBlock end && end.pillarSide() == dir.getOpposite();
    }

    /** {@code state} with {@link #PART} worked out from the blocks at both ends. */
    public static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        Direction.Axis axis = state.getValue(AXIS);
        Direction before = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE), after = before.getOpposite();
        return state.setValue(PART, Part.of(joins(state, before, level.getBlockState(pos.relative(before))),
                joins(state, after, level.getBlockState(pos.relative(after)))));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (dir.getAxis() != state.getValue(AXIS)) return state;
        boolean join = joins(state, dir, neighbour);
        Part p = state.getValue(PART);
        return state.setValue(PART, dir.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? Part.of(join, p.after()) : Part.of(p.before(), join));
    }

    /** Turned: the axis turns like a log's, and the ends swap when the axis now points the other way. */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation.rotate(positive(state)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror.mirror(positive(state)));
    }

    private static Direction positive(BlockState state) {
        return Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
    }

    private static BlockState turned(BlockState state, Direction nowPositive) {
        Part p = state.getValue(PART);
        return state.setValue(AXIS, nowPositive.getAxis())
                .setValue(PART, nowPositive.getAxisDirection() == Direction.AxisDirection.POSITIVE ? p : p.flipped());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }
}
