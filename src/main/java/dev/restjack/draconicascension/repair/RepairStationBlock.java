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
 * Repair Station (#421), one block entity type for the three tiers. {@code active} glows while it repairs; {@code done}
 * gives a redstone signal of 15 on every side while a fully repaired item waits in the slot.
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
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(DONE) ? 15 : 0;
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
        RepairLogic.Tuning u = RepairConfig.tuning();
        tooltip.add(Component.translatable("tooltip.draconicascension.repair_station.what").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.draconicascension.repair_station.stats", RepairLogic.speed(u, tier) * 20,
                NumberFormat.shortNum(u.opPerPoint())).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.draconicascension.repair_station.takes." + RepairLogic.TIER_NAMES[tier]).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.draconicascension.repair_station.skips").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.draconicascension.repair_station.redstone").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, tooltip);
    }
}
