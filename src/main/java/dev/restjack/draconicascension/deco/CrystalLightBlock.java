package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Crystal light: a tier crystal placed on any face like an amethyst cluster, in one of 36 {@link LightShapes} (the
 * {@link #SHAPE} property; cube by default). Light 14. {@link #POWERED} still means "gets a signal"; the redstone mode
 * ({@link LightMode#MODE}, #129) says what it does: Without signal by default (a signal turns it off), With signal for
 * the old inverted light (a hidden block of this class). Sneak + use with an empty hand opens the shape and mode screen
 * (the item does the same in hand, see {@link Deco.DecoItem}).
 */
public class CrystalLightBlock extends AmethystClusterBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, LightShapes.COUNT - 1);

    /** {@code mode}: the redstone mode it places in (and an old save without the property loads in). */
    public CrystalLightBlock(BlockBehaviour.Properties props, LightMode mode) {
        super(15F, 12F, props);
        registerDefaultState(defaultBlockState().setValue(POWERED, false).setValue(SHAPE, LightShapes.DEFAULT).setValue(LightMode.MODE, mode));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state != null) state = state.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
        return LightMode.placeAs(this, state); // an old inverted light places the plain one, With signal
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        // #264: Always on ignores the signal, so don't write it (each write remeshes the section); LightMode.set reads it again
        if (level.isClientSide() || state.getValue(LightMode.MODE) == LightMode.ALWAYS_ON) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
    }

    /** Sneak + use with an empty hand: the shape and mode screen for this light (the server waits for {@link LightShapeNet}). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (level.isClientSide()) LightShapeNet.opener.open(null, pos, state.getValue(SHAPE), state.getValue(LightMode.MODE));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED, SHAPE, LightMode.MODE);
    }
}
