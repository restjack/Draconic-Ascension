package dev.restjack.draconicascension.rift;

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

/** Rift Relay, Cell, Alarm and Meter: plain machine blocks around {@link RiftDeviceTile}. */
public class RiftDeviceBlock extends EntityBlockBCore implements IHudBlock {
    public final int kind;

    public RiftDeviceBlock(Properties properties, int kind) {
        super(properties);
        this.kind = kind;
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
        return kind == RiftLogic.KIND_ALARM;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RiftDeviceTile t ? t.signal() : 0;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof RiftDeviceTile t) t.onBroken();
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("tooltip.draconicascension.rift." + RiftLogic.KIND_NAMES[kind]).withStyle(ChatFormatting.GRAY));
        if (kind == RiftLogic.KIND_CELL) {
            var saved = stack.get(RiftContent.SETTINGS.get());
            long e = saved == null ? 0 : saved.copyTag().getLongOr("energy", 0);
            tooltip.add(Component.literal(RiftLogic.shortNumber(e) + " / " + RiftLogic.shortNumber(RiftConfig.get().cellCapacity()) + " OP").withStyle(ChatFormatting.GOLD));
        }
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof RiftDeviceTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        tile.addDisplayData(displayList);
    }
}
