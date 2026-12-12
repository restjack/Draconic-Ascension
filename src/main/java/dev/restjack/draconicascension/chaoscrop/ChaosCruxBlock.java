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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * Chaos Crux: goes two blocks under a Chaos crop (crux, farmland, crop), like Mystical Agradditions' cruxes. Holds an
 * OP buffer and grows the crop on its own timer (see {@link ChaosCruxTile}). Lit (7) while it has power for a tick.
 */
public class ChaosCruxBlock extends EntityBlockBCore {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public ChaosCruxBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
        setBlockEntity(() -> ChaosCrop.CRUX_TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof ChaosCruxTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        CropLogic.Tuning u = CropConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.chaos_crux.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.chaos_crux.needs").withStyle(ChatFormatting.GRAY)); // #119
        tip.detail(Component.translatable("tooltip.draconicascension.chaos_crop.stats", NumberFormat.full(u.opPerTick()),
                CropLogic.shardTime(u.hoursPerShard())).withStyle(ChatFormatting.GOLD));
        long e = ChaosCrop.savedOp(stack);
        if (e > 0) tip.add(Component.translatable("tooltip.draconicascension.chaos_crop.stored", NumberFormat.full(e)).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
