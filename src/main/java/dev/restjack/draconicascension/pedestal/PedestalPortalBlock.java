package dev.restjack.draconicascension.pedestal;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pedestal portal cell (job 14, "Riftglass"): an invisible trigger with an empty model and no collision. The lead
 * cell's renderer draws the whole pane ({@code PortalPaneRenderer}). {@code open} false = still loading: nobody can
 * enter. No item, no drops, can't be broken; its pedestal places and removes it, and a cell whose pedestal no longer
 * knows it removes itself ({@link PedestalPortalTile}). Light 11 while open, 7 while loading. Cells saved by 1.7.0
 * still carry the old axis and edge properties; they load with this block's defaults and remove themselves.
 */
public class PedestalPortalBlock extends EntityBlockBCore {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    public PedestalPortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
        setBlockEntity(() -> Pedestals.PORTAL_TILE.get(), true);
    }

    /** A cell, open or loading. Shared by the pedestal and the tablet's portals (job 07). */
    public static BlockState state(boolean open) {
        return Pedestals.PORTAL.get().defaultBlockState().setValue(OPEN, open);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return ItemStack.EMPTY;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean isPrecise) {
        if (level.isClientSide() || !state.getValue(OPEN)) return;
        if (level.getBlockEntity(pos) instanceof PedestalPortalTile t) t.entered(entity);
    }
}
