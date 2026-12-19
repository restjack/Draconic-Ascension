package dev.restjack.draconicascension.repair;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * Repair Station (#421), one block entity type for the four tiers (#602: Drake to Chaotic). {@code active} glows while it repairs; {@code done}:
 * a comparator reads 15 while a fully repaired item waits.
 * <p>
 * #436: comparator only, no direct signal any more: a direct signal on every side locked the hoppers next to it, so a
 * hopper under it could never take the finished item out (and the one above stopped feeding it).
 */
public class RepairStationBlock extends EntityBlockBCore {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty DONE = BooleanProperty.create("done");
    public final int tier;

    public RepairStationBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(DONE, false));
        setBlockEntity(() -> RepairStations.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, DONE);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(ACTIVE) ? 7 : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return state.getValue(DONE) ? 15 : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        RepairLogic.Tuning u = RepairConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.repair_station.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.repair_station.stats", Math.round(RepairLogic.perSecond(u, tier)),
                NumberFormat.shortNum(RepairLogic.basePrice(u, tier))).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable("tooltip.draconicascension.repair_station.takes." + RepairLogic.TIER_NAMES[tier]).withStyle(ChatFormatting.AQUA));
        tip.detail(Component.translatable("tooltip.draconicascension.repair_station.skips").withStyle(ChatFormatting.DARK_GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.repair_station.redstone").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
