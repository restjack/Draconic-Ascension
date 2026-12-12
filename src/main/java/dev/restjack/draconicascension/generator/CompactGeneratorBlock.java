package dev.restjack.draconicascension.generator;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import dev.restjack.draconicascension.ui.CreativeTier;

import java.util.List;

/**
 * Compact Generator, one block entity type for all four tiers. DA's model: the crystals' tier slab under a steel
 * furnace; facing turns it, active lights the fire.
 */
public class CompactGeneratorBlock extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public final int tier;
    /** Creative Compact Generator (#181): Chaotic numbers, endless output, no fuel. */
    public final boolean creative;

    public CompactGeneratorBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public CompactGeneratorBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
        setBlockEntity(() -> CompactGenerators.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(ACTIVE) ? 13 : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CompactGeneratorTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        GeneratorLogic.Tuning u = GeneratorConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.compact_generator.what").withStyle(ChatFormatting.GRAY));
        if (creative) CreativeTier.tooltip(tip.details(), "compact_generator");
        else {
            tip.detail(Component.translatable("tooltip.draconicascension.compact_generator.stats",
                    NumberFormat.shortNum(GeneratorLogic.modeOutput(u, tier, GeneratorLogic.NORMAL)), u.opPerBurnTick()[tier]).withStyle(ChatFormatting.GOLD));
            tip.detail(Component.translatable(GeneratorLogic.burnsFluid(tier) ? "tooltip.draconicascension.compact_generator.fluid"
                    : "tooltip.draconicascension.compact_generator.solid").withStyle(ChatFormatting.DARK_GRAY));
        }
        var saved = stack.get(CompactGenerators.GEN_DATA.get());
        if (saved != null) {
            long e = saved.copyTag().getLongOr("e", 0L);
            if (e > 0) tip.add(Component.translatable("tooltip.draconicascension.compact_generator.stored", NumberFormat.shortNum(e)).withStyle(ChatFormatting.AQUA));
            tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        }
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
