package dev.restjack.draconicascension.compactcore;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Full-cube energy store; one block entity type for all three tiers. */
public class CompactCoreBlock extends EntityBlockBCore {
    public final int tier;

    public CompactCoreBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        setBlockEntity(() -> Gadgets.TILE_CORE.get(), true);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CompactCoreTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("tooltip.draconicascension.compact_core.what").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.draconicascension.compact_core.stats", FieldLogic.shortNumber(CompactCoreTile.capacity(tier)),
                FieldLogic.shortNumber(CompactCoreTile.rate(tier))).withStyle(ChatFormatting.GOLD));
        var saved = stack.get(Gadgets.CORE_DATA.get());
        if (saved != null) {
            long e = saved.copyTag().getLongOr("e", 0L);
            tooltip.add(Component.translatable("tooltip.draconicascension.compact_core.stored", String.format(java.util.Locale.ROOT, "%,d", e),
                    FieldLogic.shortNumber(CompactCoreTile.capacity(tier))).withStyle(ChatFormatting.AQUA));
        }
        if (tier < 2) tooltip.add(Component.translatable("tooltip.draconicascension.compact_core.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, tooltip);
    }
}
