package dev.restjack.draconicascension.nexus;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Chaotic Rift Nexus block (#12). The placer becomes the owner; the comparator gives 15 while linked. */
public class NexusBlock extends EntityBlockBCore {
    public NexusBlock(Properties properties) {
        super(properties);
        setBlockEntity(() -> Nexus.TILE.get(), true);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player p && level.getBlockEntity(pos) instanceof NexusTile t) t.setOwner(p);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof NexusTile t ? NexusLogic.comparator(t.state()) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        NexusLogic.Tuning u = NexusConfig.tuning();
        tooltip.add(Component.translatable("tooltip.draconicascension.rift_nexus.what").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.draconicascension.rift_nexus.upkeep", NumberFormat.shortNum(u.upkeep())).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.draconicascension.rift_nexus.safe").withStyle(ChatFormatting.DARK_GRAY));
        var saved = stack.get(Nexus.DATA.get());
        if (saved != null) {
            long e = saved.copyTag().getLongOr("e", 0L);
            if (e > 0) tooltip.add(Component.translatable("tooltip.draconicascension.rift_nexus.stored", NumberFormat.shortNum(e)).withStyle(ChatFormatting.AQUA));
        }
        super.appendHoverText(stack, tooltip);
    }
}
