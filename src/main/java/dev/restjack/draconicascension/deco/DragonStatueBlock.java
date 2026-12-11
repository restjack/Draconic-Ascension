package dev.restjack.draconicascension.deco;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Issue #372: a Dragon Bust (standing, {@code wall} false) or a Dragon Head (a wall trophy on a plaque, {@code wall}
 * true), one of each per tier: DA's own carved dragon, its horns growing with the tier. Pure decoration: it faces one of
 * four ways ({@link #FACING}, the snout's side), needs nothing to stand on or hang from (like a mob head), and drops
 * itself. A bust placed looks back at the player; a head clicked onto the side of a block hangs there facing out.
 * Put either on a Trophy Pedestal and it sits on the top plate, facing the player who put it there (or turning slowly
 * while the pedestal's spin is on); see {@link TrophyPedestalRules#seats}.
 * <p>
 * #377: while it gets a redstone signal ({@link #POWERED}) the jaw opens and shuts ({@link #OPEN}, every
 * {@link DragonStatueRules#JAW_TICKS} ticks, by a scheduled tick that only runs while powered); with no signal it is shut
 * and nothing runs. The open look is a second block model ({@code <id>_open}), so there is no block entity. When the
 * signal comes on it growls once, quietly (vanilla's dragon growl, played on each player's computer, muted by the
 * client option "Statue growl").
 */
public class DragonStatueBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<DragonStatueBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.fieldOf("wall").forGetter(DragonStatueBlock::wall), propertiesCodec()).apply(i, (w, p) -> new DragonStatueBlock(p, w)));

    /** #377: it gets a redstone signal. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** #377: the jaw is open (only ever true while powered). */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** #377: the block event that growls on each player's computer. */
    static final int GROWL_EVENT = 1;

    private final boolean wall;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public DragonStatueBlock(BlockBehaviour.Properties props, boolean wall) {
        super(props);
        this.wall = wall;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(OPEN, false));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            for (double[] b : DragonStatueRules.boxes(wall, d.get2DDataValue()))
                s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
            shapes.put(d, s.optimize());
        }
    }

    /** A wall head (true) or a standing bust (false). */
    public boolean wall() {
        return wall;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean powered = context.getLevel().hasNeighborSignal(context.getClickedPos()); // #377
        Direction clicked = context.getClickedFace();
        int face = DragonStatueRules.placeFacing(wall, clicked.getAxis().isHorizontal() ? clicked.get2DDataValue() : -1,
                context.getHorizontalDirection().get2DDataValue());
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(face))
                .setValue(POWERED, powered).setValue(OPEN, DragonStatueRules.openOnSignal(powered));
    }

    /** #377: placed (or loaded by a command) with a signal already on: start the jaw. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getValue(POWERED) && !oldState.is(this)) startJaw(state, level, pos);
    }

    /** #377: the signal comes on: open at once, growl, and keep biting; it goes: shut at once. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level.isClientSide()) return;
        boolean powered = level.hasNeighborSignal(pos), was = state.getValue(POWERED);
        if (powered == was) return;
        BlockState now = state.setValue(POWERED, powered).setValue(OPEN, DragonStatueRules.openOnSignal(powered));
        level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        if (powered) startJaw(now, level, pos);
    }

    private void startJaw(BlockState state, Level level, BlockPos pos) {
        if (!state.getValue(OPEN)) level.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_CLIENTS);
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, DragonStatueRules.JAW_TICKS);
        level.blockEvent(pos, this, GROWL_EVENT, 0);
    }

    /** #377: one jaw step while powered; a tick left over from before the signal went does nothing. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(POWERED)) return;
        if (!level.hasNeighborSignal(pos)) { // lost the signal without a neighbour update (rare): shut
            level.setBlock(pos, state.setValue(POWERED, false).setValue(OPEN, false), Block.UPDATE_CLIENTS);
            return;
        }
        level.setBlock(pos, state.setValue(OPEN, DragonStatueRules.nextOpen(true, state.getValue(OPEN))), Block.UPDATE_CLIENTS);
        level.scheduleTick(pos, this, DragonStatueRules.JAW_TICKS);
    }

    /** #377: the growl, played on each player's computer (true on the server sends it there). */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        if (id != GROWL_EVENT) return false;
        if (level.isClientSide()) growl(level, pos);
        return true;
    }

    /** #377: a quiet, high dragon growl at {@code pos}, unless this player muted it ("Statue growl"). Client side. */
    static void growl(Level level, BlockPos pos) {
        if (!dev.restjack.draconicascension.LookConfig.statueGrowl()) return;
        level.playLocalSound(pos, net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL, SoundSource.BLOCKS, DragonStatueRules.GROWL_VOLUME,
                DragonStatueRules.GROWL_PITCH + level.getRandom().nextFloat() * 0.2F, false);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, OPEN);
    }
}
