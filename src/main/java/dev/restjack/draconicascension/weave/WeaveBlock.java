package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Weave Relay and Weave I/O (#80), four tiers each, one block entity type. The tier slab and steel emitter are the
 * baked model; the floating diamond, the I/O's 16 jewels and the beams are drawn by the client renderer. The I/O gives
 * redstone on the sides its Out cards point at and offers a comparator (one picked colour's strength).
 * <p>
 * #668: on a block with a low top (a bottom slab, a path, farmland, snow layers, a carpet) the Relay and I/O sit on it
 * instead of floating: {@link #SINK} says how many sixteenths the whole look moves down. It is worked out from the
 * block below whenever that block changes or this one is placed ({@link WeaveSink}), never saved by the crystal itself;
 * the baked model has one variant per value and the renderer moves the diamond, jewels and beams with it. The click
 * and collision box stays in the block's own space, lowered as far as it can go. The Weave Tap has no such value.
 */
public class WeaveBlock extends EntityBlockBCore {
    /** #668: how far (sixteenths) the look sits down onto a low block below; 0 = as before. */
    public static final IntegerProperty SINK = IntegerProperty.create("sink", 0, WeaveSink.MAX);
    /** The slab, the emitter and the gem's space, per sink value: each box moved down, cut off at the block's floor. */
    private static final VoxelShape[] SHAPES = new VoxelShape[WeaveSink.MAX + 1];

    static {
        double[][] boxes = {{0, 0, 0, 16, 5, 16}, {5, 5, 5, 11, 6.5, 11}, {4, 9, 4, 12, 16, 12}};
        for (int s = 0; s <= WeaveSink.MAX; s++) {
            VoxelShape v = Shapes.empty();
            for (double[] b : boxes) {
                double lo = Math.max(0, b[1] - s), hi = b[4] - s;
                if (hi > lo) v = Shapes.or(v, Block.box(b[0], lo, b[2], b[3], hi, b[5]));
            }
            SHAPES[s] = v;
        }
    }

    public final int tier;
    public final boolean io;
    /** Creative Weave Relay / I/O (#181): Chaotic, with the most links, range and threads ({@link WeaveLogic#creative}). */
    public final boolean creative;

    public WeaveBlock(Properties properties, int tier, boolean io) {
        this(properties, tier, io, false);
    }

    public WeaveBlock(Properties properties, int tier, boolean io, boolean creative) {
        super(properties);
        this.tier = tier;
        this.io = io;
        this.creative = creative;
        this.canProvidePower = io;
        setBlockEntity(() -> Weave.TILE.get(), true);
        if (stateDefinition.any().hasProperty(SINK)) registerDefaultState(stateDefinition.any().setValue(SINK, 0));
    }

    /** The Tap ({@link WeaveTapBlock}) builds its own states, without {@link #SINK}. */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SINK);
    }

    /** #668: how far this crystal's look sits down (sixteenths), 0 for a Tap or any other block. */
    public static int sink(BlockState state) {
        return state.hasProperty(SINK) ? state.getValue(SINK) : 0;
    }

    /** {@code state} with the sink the block at {@code below} asks for (unchanged for a Tap). */
    static BlockState withSink(BlockState state, BlockGetter level, BlockPos below) {
        if (!state.hasProperty(SINK)) return state;
        return state.setValue(SINK, WeaveSink.of(level.getBlockState(below), level, below));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState s = super.getStateForPlacement(context);
        return s == null ? null : withSink(s, context.getLevel(), context.getClickedPos().below());
    }

    /** Placed by a command, a design or a test (no placement context): take the right sink at once. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        BlockState want = withSink(state, level, pos.below());
        if (want != state) level.setBlock(pos, want, Block.UPDATE_CLIENTS);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        BlockState s = super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
        return dir == Direction.DOWN && s.is(this) ? withSink(s, level, neighbourPos) : s;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[sink(state)];
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return io;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof WeaveTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        WeaveLogic.Tuning u = creative ? WeaveLogic.creative(WeaveConfig.tuning()) : WeaveConfig.tuning();
        String k = "tooltip.draconicascension.weave.";
        tip.add(Component.translatable(k + (io ? "io" : "relay")).withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(k + "links", u.links()[tier], u.range()[tier]).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (io) tip.detail(Component.translatable(k + "cards", u.colours()[tier], u.remotes()[tier], u.remoteRange()[tier]).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.detail(Component.translatable(k + "binder").withStyle(ChatFormatting.DARK_GRAY));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), io ? "weave_io" : "weave_relay");
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
