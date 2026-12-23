package dev.restjack.draconicascension.weave;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Weave Tap (#185): the small, one-sided Weave I/O. Placed against a block (a chest, a tank, a lever) it faces that
 * block, like Draconic's Energy I/O crystal, and works on it alone: redstone, items and fluids, set in its screen with
 * the target block in the 3D view. Same block entity as the Weave I/O (one side used, no wireless cards, one Binder
 * link). Four tiers, like every Weave crystal.
 */
public class WeaveTapBlock extends WeaveBlock {
    /** The side the Tap faces: the block it works on is there. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final VoxelShape[] SHAPES = new VoxelShape[6];

    static {
        for (Direction d : Direction.values()) SHAPES[d.ordinal()] = shape(d);
    }

    /** 8 x 8 wide, 8 deep, against the face it is placed on. */
    static VoxelShape shape(Direction d) {
        double lo = 4, hi = 12;
        return switch (d) {
            case DOWN -> Block.box(lo, 0, lo, hi, 8, hi);
            case UP -> Block.box(lo, 8, lo, hi, 16, hi);
            case NORTH -> Block.box(lo, lo, 0, hi, hi, 8);
            case SOUTH -> Block.box(lo, lo, 8, hi, hi, 16);
            case WEST -> Block.box(0, lo, lo, 8, hi, hi);
            case EAST -> Block.box(8, lo, lo, 16, hi, hi);
        };
    }

    public WeaveTapBlock(Properties properties, int tier) {
        super(properties, tier, true);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    /** Facing only: not the Relay and I/O's {@link WeaveBlock#SINK} (#668: the Tap mounts on a face and never sinks). */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** It faces the block it was placed against. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState s = super.getStateForPlacement(context);
        return (s == null ? defaultBlockState() : s).setValue(FACING, context.getClickedFace().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).ordinal()];
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        WeaveLogic.Tuning u = WeaveConfig.tuning();
        String k = "tooltip.draconicascension.weave.";
        tip.add(Component.translatable(k + "tap").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(k + "tap.numbers", WeaveLogic.ITEMS_PER_MOVE[tier], WeaveLogic.MB_PER_MOVE[tier], u.colours()[tier])
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.detail(Component.translatable(k + "tap.binder", u.range()[tier]).withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
    }
}
