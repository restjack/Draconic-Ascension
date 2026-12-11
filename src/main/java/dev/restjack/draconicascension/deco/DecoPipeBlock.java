package dev.restjack.draconicascension.deco;

import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.compactcore.CompactCoreBlock;
import dev.restjack.draconicascension.generator.CompactGeneratorBlock;
import dev.restjack.draconicascension.grinder.MobGrinderBlock;
import dev.restjack.draconicascension.spawner.SoulSpawnerBlock;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/**
 * Issue #373: a Decorative Pipe, one per tier. It looks like an energy pipe in the tier colours but carries nothing:
 * no energy, items or fluids (the item tooltip says so). No block entity: the six side properties hold the joins, like
 * a vanilla fence, and the multipart model draws straight runs, corners, T pieces, crosses and ends from them
 * ({@link PipeJoin}). A side joins the very same pipe (same tier), or shows a flange against a DA machine that pipes
 * dress up ({@link #machine}). Waterloggable, like a fence.
 */
public class DecoPipeBlock extends Block implements SimpleWaterloggedBlock {
    public static final MapCodec<DecoPipeBlock> CODEC = simpleCodec(DecoPipeBlock::new);

    /** One side's join; the ordinals are {@link PipeJoin#NONE}, {@link PipeJoin#PIPE} and {@link PipeJoin#MACHINE}. */
    public enum Link implements StringRepresentable {
        NONE, PIPE, MACHINE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The side properties, in {@link Direction} order (down, up, north, south, west, east). */
    public static final EnumProperty<Link>[] SIDES = sides();
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape[] SHAPES = new VoxelShape[729];

    @SuppressWarnings("unchecked")
    private static EnumProperty<Link>[] sides() {
        EnumProperty<Link>[] out = new EnumProperty[6];
        for (Direction d : Direction.values()) out[d.ordinal()] = EnumProperty.create(d.getSerializedName(), Link.class);
        return out;
    }

    public DecoPipeBlock(BlockBehaviour.Properties props) {
        super(props);
        BlockState s = stateDefinition.any().setValue(WATERLOGGED, false);
        for (EnumProperty<Link> p : SIDES) s = s.setValue(p, Link.NONE);
        registerDefaultState(s);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /**
     * The DA machines a pipe shows a flange against (a look only; nothing flows): the full-block power and mob machines,
     * Compact Generators, Compact Energy Cores, Mob Grinders and Soul Spawners, every tier and Creative.
     */
    public static boolean machine(Block block) {
        return block instanceof CompactGeneratorBlock || block instanceof CompactCoreBlock || block instanceof MobGrinderBlock
                || block instanceof SoulSpawnerBlock;
    }

    /** The link this pipe shows towards {@code other}. */
    public Link linkTo(BlockState other) {
        return Link.values()[PipeJoin.link(other.getBlock() == this, machine(other.getBlock()))];
    }

    /** The six links of a state, as {@link PipeJoin} reads them. */
    public static int[] links(BlockState state) {
        int[] out = new int[6];
        for (int i = 0; i < 6; i++) out[i] = state.getValue(SIDES[i]).ordinal();
        return out;
    }

    /** {@code state} with every side worked out from the neighbours. */
    public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.values()) state = state.setValue(SIDES[d.ordinal()], linkTo(level.getBlockState(pos.relative(d))));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean water = context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER;
        return connect(defaultBlockState().setValue(WATERLOGGED, water), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state.setValue(SIDES[dir.ordinal()], linkTo(neighbour));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int k = PipeJoin.index(links(state));
        VoxelShape s = SHAPES[k];
        if (s == null) {
            s = Shapes.empty();
            for (double[] b : PipeJoin.boxes(PipeJoin.links(k))) s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
            SHAPES[k] = s = s.optimize();
        }
        return s;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state;
        for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(SIDES[rotation.rotate(d).ordinal()], state.getValue(SIDES[d.ordinal()]));
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state;
        for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(SIDES[mirror.mirror(d).ordinal()], state.getValue(SIDES[d.ordinal()]));
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDES);
        builder.add(WATERLOGGED);
    }
}
