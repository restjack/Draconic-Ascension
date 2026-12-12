package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.machines.*; // was in this fork package before the split

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import com.brandon3055.draconicevolution.init.DEContent;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/**
 * #107: the Monitor (shown name; the id stays core_monitor). It watches an Energy Core, a Compact Energy Core or a Rift
 * channel (the Rift Meter merged in), gives a redstone output and, since #107, a comparator output.
 * <p>
 * eli.8 (restjack fork, Extras switch coreMonitor): a display panel linked to an energy core. Panels facing the same way
 * next to each other form one screen up to 4x4. Link: Shift-right-click the core (or a stabilizer/pylon) with a Crystal
 * Binder, then right-click the monitor with it.
 */
public class CoreMonitor extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public CoreMonitor(Block.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        setBlockEntity(dev.restjack.draconicascension.DAContent.TILE_CORE_MONITOR::get, true);
        canProvidePower = true; // Round C redstone modes
    }

    /** No black selection box over the screen itself; the sides and back still show it. */
    @Override
    public boolean renderSelectionBox(net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent event, net.minecraft.world.level.Level level) {
        BlockState state = level.getBlockState(event.getHitResult().getBlockPos());
        return !state.hasProperty(FACING) || event.getHitResult().getDirection() != state.getValue(FACING);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, java.util.List<net.minecraft.network.chat.Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tip.add(net.minecraft.network.chat.Component.translatable("tooltip.draconicascension.core_monitor.what").withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.detail(net.minecraft.network.chat.Component.translatable("tooltip.draconicascension.core_monitor.link").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        // #107: a Rift Monitor (or an old Rift Meter item) carries its channel and alarms
        var saved = stack.get(dev.restjack.draconicascension.rift.RiftContent.SETTINGS.get());
        if (saved != null) {
            boolean ch = !saved.copyTag().getStringOr("ch", "").isEmpty();
            tip.add((ch ? dev.restjack.draconicascension.ui.SavedSettings.line(net.minecraft.network.chat.Component::translatable,
                    dev.restjack.draconicascension.ui.SavedSettings.part("tooltip.draconicascension.rift.saved.channel"))
                    : dev.restjack.draconicascension.ui.SavedSettings.line(net.minecraft.network.chat.Component::translatable)).withStyle(net.minecraft.ChatFormatting.AQUA));
        }
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    /** #107: a comparator reads the fill level (a Rift Monitor: the reading it picked, as the Rift Meter did). */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof TileCoreMonitor t ? t.comparatorOut() : 0;
    }
}
