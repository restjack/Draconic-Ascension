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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * #71: a full decorative block that joins the same block on all six sides into one larger panel (Rift rune stone,
 * polished stone). See {@link JoinSides} and {@link DecoJoin}.
 */
public class JoiningBlock extends Block {
    public JoiningBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(JoinSides.single(stateDefinition.any()));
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
