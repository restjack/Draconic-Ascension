package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * #371: Crystal Glass, glass with a crystal frame in the tier colour. Glass of the very same block next to it joins
 * ({@link JoinSides}, {@link DecoJoin}, like polished stone): the frame runs round the outside of the group, so a wall
 * of it shows one outer frame, and the faces between two of them are not drawn (vanilla glass culling).
 * <p>
 * The tinted one is see-through but stops light, like vanilla Tinted Glass.
 */
public class CrystalGlassBlock extends TransparentBlock {
    private final boolean tinted;

    public CrystalGlassBlock(BlockBehaviour.Properties props, boolean tinted) {
        super(props);
        this.tinted = tinted;
        registerDefaultState(JoinSides.single(stateDefinition.any()));
    }

    public boolean tinted() {
        return tinted;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return !tinted;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return tinted ? 15 : super.getLightDampening(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return JoinSides.connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        JoinSides.onPlace(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return JoinSides.update(state, dir, neighbour);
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        JoinSides.addTo(builder);
    }
}
