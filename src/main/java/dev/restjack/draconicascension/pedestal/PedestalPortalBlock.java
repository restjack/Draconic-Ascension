package dev.restjack.draconicascension.pedestal;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pedestal portal cell. Uses Draconic Evolution's own portal models and texture (blockstate points at
 * draconicevolution:block/portal/...), with the same edge flags. {@code open} false = still loading: a dark pane that
 * nobody can enter. No item, no drops, can't be broken; its pedestal places and removes it, and a cell whose pedestal
 * no longer knows it removes itself ({@link PedestalPortalTile}).
 */
public class PedestalPortalBlock extends EntityBlockBCore {
    /** x: the portal spans Z (faces east/west); z: it spans X (faces north/south). Same meaning as DE's AXIS. */
    public static final EnumProperty<Direction.Axis> AXIS = EnumProperty.create("axis", Direction.Axis.class, Direction.Axis.X, Direction.Axis.Z);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final BooleanProperty DRAW_UP = BooleanProperty.create("drawup");
    public static final BooleanProperty DRAW_DOWN = BooleanProperty.create("drawdown");
    public static final BooleanProperty DRAW_EAST = BooleanProperty.create("draweast");
    public static final BooleanProperty DRAW_WEST = BooleanProperty.create("drawwest");

    public PedestalPortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(OPEN, false)
                .setValue(DRAW_UP, false).setValue(DRAW_DOWN, false).setValue(DRAW_EAST, false).setValue(DRAW_WEST, false));
        setBlockEntity(() -> Pedestals.PORTAL_TILE.get(), true);
    }

    /**
     * The cell at {@code p} of a portal made of the cells {@code all}: its axis, open or loading, and DE's edge flags
     * (drawn where the next cell is not part of the portal). Shared by the pedestal and the tablet's portals (job 07).
     */
    public static BlockState state(Direction.Axis axis, boolean open, java.util.Set<BlockPos> all, BlockPos p) {
        boolean spansX = axis == Direction.Axis.Z;
        // DE's edge flags: X-axis portals use south/north for "east/west"
        BlockPos east = spansX ? p.east() : p.south(), west = spansX ? p.west() : p.north();
        return Pedestals.PORTAL.get().defaultBlockState()
                .setValue(AXIS, axis)
                .setValue(OPEN, open)
                .setValue(DRAW_UP, !all.contains(p.above()))
                .setValue(DRAW_DOWN, !all.contains(p.below()))
                .setValue(DRAW_EAST, !all.contains(east))
                .setValue(DRAW_WEST, !all.contains(west));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, OPEN, DRAW_UP, DRAW_DOWN, DRAW_EAST, DRAW_WEST);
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
