package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.ui.SavedSettings;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Portal Pedestal (shown name since #124; ids stay {@code <tier>_dislocator_pedestal}), four tiers, one block entity type. Faces the player who placed it: the front is where
 * the Drake's portal and the "One portal" open. Gives redstone 15 while a portal loads or is open; comparator 8 / 15.
 */
public class PedestalBlock extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public final int tier;
    /** Creative Portal Pedestal (#181): Chaotic spots and reach, opens and holds portals for free. */
    public final boolean creative;

    /** Job 14: the stepped body (plinth, trim band, collar, step, core, neck, cradle plate) and the four claws with their caps. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(1, 2, 1, 15, 3, 15),
            Block.box(2, 3, 2, 14, 5, 14), Block.box(3, 5, 3, 13, 6, 13), Block.box(4, 6, 4, 12, 11, 12), Block.box(3, 11, 3, 13, 12, 13),
            Block.box(1, 12, 1, 15, 13.5, 15), Block.box(1, 13.5, 1, 4, 17, 4), Block.box(12, 13.5, 1, 15, 17, 4),
            Block.box(1, 13.5, 12, 4, 17, 15), Block.box(12, 13.5, 12, 15, 17, 15));

    public PedestalBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public PedestalBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        setBlockEntity(() -> Pedestals.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PedestalTile t ? t.redstone() : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof PedestalTile t ? t.comparator() : 0;
    }

    /** World use (#104): right-click opens the wheel, sneak + right-click the full screen. */
    public static final KeyHints USE_HINTS = KeyHints.of().rightClick("tooltip.draconicascension.dislocator_pedestal.use")
            .sneakRightClick("tooltip.draconicascension.dislocator_pedestal.use.sneak");

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        PedestalLogic.Tuning u = PedestalConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.dislocator_pedestal.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(dev.restjack.draconicascension.ui.Plural.key("tooltip.draconicascension.dislocator_pedestal.stats", u.spots()[tier]), u.spots()[tier], u.width()[tier], u.height())
                .withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable(PedestalLogic.crossDimAllowed(u, tier) ? "tooltip.draconicascension.dislocator_pedestal.dim_yes"
                : "tooltip.draconicascension.dislocator_pedestal.dim_no").withStyle(ChatFormatting.DARK_PURPLE));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "dislocator_pedestal");
        var saved = stack.get(Pedestals.DATA.get());
        if (saved != null && !saved.copyTag().getStringOr("id", "").isEmpty())
            tip.add(SavedSettings.line(Component::translatable, SavedSettings.part("tooltip.draconicascension.dislocator_pedestal.saved"))
                    .withStyle(ChatFormatting.AQUA));
        if (tier < 3) tip.detail(Component.translatable("tooltip.draconicascension.dislocator_pedestal.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.dislocator_pedestal.add").withStyle(ChatFormatting.GRAY)); // #84: how points get in
        tip.details().addAll(USE_HINTS.lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
