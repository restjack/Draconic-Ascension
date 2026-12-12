package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.SavedSettings;
import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Rift Meter: a plain machine block around {@link RiftDeviceTile}; a redstone source while its alarm rings. */
public class RiftDeviceBlock extends EntityBlockBCore implements IHudBlock {
    public RiftDeviceBlock(Properties properties) {
        super(properties);
        setBlockEntity(() -> RiftContent.DEVICE_TILE.get(), true);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RiftDeviceTile t ? t.comparator() : 0;
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RiftDeviceTile t ? t.signal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tip.add(Component.translatable("tooltip.draconicascension.rift.meter").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.rift.meter2").withStyle(ChatFormatting.DARK_GRAY));
        var saved = stack.get(RiftContent.SETTINGS.get());
        if (saved != null) {
            boolean ch = !saved.copyTag().getStringOr("ch", "").isEmpty();
            tip.add((ch ? SavedSettings.line(Component::translatable, SavedSettings.part("tooltip.draconicascension.rift.saved.channel"))
                    : SavedSettings.line(Component::translatable)).withStyle(ChatFormatting.AQUA));
        }
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof RiftDeviceTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        tile.addDisplayData(displayList);
    }
}
