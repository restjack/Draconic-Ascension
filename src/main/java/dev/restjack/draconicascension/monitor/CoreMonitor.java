package dev.restjack.draconicascension.monitor;


import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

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
        setBlockEntity(DAContent.TILE_CORE_MONITOR::get, true);
        canProvidePower = true; // Round C redstone modes
    }

    /** No black selection box over the screen itself; the sides and back still show it. */
    @Override
    public boolean renderSelectionBox(ExtractBlockOutlineRenderStateEvent event, Level level) {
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
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        tip.add(Component.translatable("tooltip.draconicascension.core_monitor.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.core_monitor.link").withStyle(ChatFormatting.DARK_GRAY));
        // #107: a Rift Monitor (or an old Rift Meter item) carries its channel and alarms
        var saved = stack.get(RiftContent.SETTINGS.get());
        if (saved != null) {
            boolean ch = !saved.copyTag().getStringOr("ch", "").isEmpty();
            tip.add((ch ? SavedSettings.line(Component::translatable,
                    SavedSettings.part("tooltip.draconicascension.rift.saved.channel"))
                    : SavedSettings.line(Component::translatable)).withStyle(ChatFormatting.AQUA));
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
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof TileCoreMonitor t ? t.comparatorOut() : 0;
    }
}
