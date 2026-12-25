package dev.restjack.draconicascension.tank;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.SavedSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Rift Tank block (#11), one block entity type for the four tiers. {@link #LIGHT} is the light of the fluid it shows
 * (#26: a tank of lava glows). Its fluid lives on the channel, so breaking it loses nothing (#7).
 */
public class TankBlock extends EntityBlockBCore {
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    public final int tier;

    public TankBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(LIGHT, 0));
        setBlockEntity(() -> Tanks.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof TankTile t ? t.comparator() : 0;
    }

    /** After the item's saved settings are on the tank: a saved key the placer may not use is not kept. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof TankTile t) t.placedBy(p);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        TankLogic.Tuning u = TankConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.rift_tank.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.rift_tank.stats", u.fluids(tier),
                TankLogic.amount(u.capacity(tier), TankLogic.UNIT_B)).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable(u.crosses(tier) ? "tooltip.draconicascension.rift_tank.dims" : "tooltip.draconicascension.rift_tank.one_dim")
                .withStyle(ChatFormatting.DARK_GRAY));
        if (stack.get(Tanks.TANK_DATA.get()) != null) tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
