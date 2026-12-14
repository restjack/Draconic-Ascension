package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Crystal Quarry parts (#511): the Quarry Casing (eight round the controller; power and output go through them) and the
 * Quarry Crystal (on top of the controller). Plain blocks with no block entity: the controller checks its multiblock
 * every tick, and the casings hand energy to it through a block capability ({@link Quarries}). Part 5: the overlay
 * ({@link QuarryOverlay}) shows on the parts too.
 */
public class QuarryPartBlock extends com.brandon3055.brandonscore.blocks.BlockBCore implements com.brandon3055.brandonscore.api.hud.IHudBlock {
    /** {@code casing} or {@code crystal}: the tooltip's words. */
    public final String part;

    public QuarryPartBlock(Properties properties, String part) {
        super(properties);
        this.part = part;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        tip.add(Component.translatable("tooltip.draconicascension.quarry." + part).withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.quarry.build").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    /** A part placed or broken: the controller next to it looks again at once (it also looks every tick). */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        QuarryTile t = Quarries.controllerNear(level, pos);
        if (t != null) t.checkFormed();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        super.onPlace(state, level, pos, old, movedByPiston);
        if (level.isClientSide()) return;
        QuarryTile t = Quarries.controllerNear(level, pos);
        if (t != null) t.checkFormed();
    }

    @Override
    public boolean shouldDisplayHudText(Level level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        return QuarryOverlay.holding(player) && Quarries.controllerNear(level, pos) != null;
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, List<Component> lines) {
        QuarryOverlay.lines(level, pos, lines);
    }
}
