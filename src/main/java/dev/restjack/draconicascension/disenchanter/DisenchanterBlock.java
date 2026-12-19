package dev.restjack.draconicascension.disenchanter;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * Disenchanter (#499), one block entity type for the four tiers (Drake, #602). {@code active} glows for a moment after a pull.
 */
public class DisenchanterBlock extends EntityBlockBCore {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public final int tier;

    public DisenchanterBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
        setBlockEntity(() -> Disenchanters.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(ACTIVE) ? 7 : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        DisenchantLogic.Tuning u = DisenchanterConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.disenchanter.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.disenchanter.tier." + DisenchantLogic.TIER_NAMES[tier]).withStyle(ChatFormatting.AQUA));
        tip.detail((switch (u.cost()) {
            case XP -> Component.translatable("tooltip.draconicascension.disenchanter.cost.xp", NumberFormat.decimal(u.xpPerPoint()));
            case LIQUID_XP -> Component.translatable("tooltip.draconicascension.disenchanter.cost.liquid_xp", NumberFormat.decimal(u.xpPerPoint()));
            case ENERGY -> Component.translatable("tooltip.draconicascension.disenchanter.cost.energy", NumberFormat.shortNum(u.opPerPoint()));
        }).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable("tooltip.draconicascension.disenchanter.books").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
