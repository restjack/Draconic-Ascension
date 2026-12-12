package dev.restjack.draconicascension.chaoscrop;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import java.util.List;

/**
 * Chaos Planter Feeder (shown name since #119; id {@code chaos_feeder}): powers one AgriTech planter next to it for Chaos
 * Seeds (see {@link ChaosFeederTile}). Lit (7) while it has power. Not merged into the Chaos Crux (#119): a Crux item in
 * a planter's soil slot can't take power, and a merge would cost two Cruxes (Dragon Hearts) per planter.
 */
public class ChaosFeederBlock extends EntityBlockBCore {
    public ChaosFeederBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ChaosCruxBlock.POWERED, false));
        setBlockEntity(() -> ChaosCrop.FEEDER_TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ChaosCruxBlock.POWERED);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof ChaosFeederTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        CropLogic.Tuning u = CropConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.chaos_feeder.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.chaos_feeder.order").withStyle(ChatFormatting.GRAY)); // #119
        tip.detail(Component.translatable("tooltip.draconicascension.chaos_feeder.needs").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.chaos_crop.stats", NumberFormat.full(u.opPerTick()),
                CropLogic.shardTime(u.hoursPerShard())).withStyle(ChatFormatting.GOLD));
        long e = ChaosCrop.savedOp(stack);
        if (e > 0) tip.add(Component.translatable("tooltip.draconicascension.chaos_crop.stored", NumberFormat.full(e)).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
