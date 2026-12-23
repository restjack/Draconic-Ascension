package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * Crystal Quarry parts (#511): the Quarry Casing (eight round the controller; power and output go through them) and the
 * Quarry Crystal (on top of the controller). The controller checks its multiblock every tick, and the parts hand energy
 * to it through a block capability ({@link Quarries}); their block entity is empty (#562, {@link QuarryPartTile}). Part 5: the overlay
 * ({@link QuarryOverlay}) shows on the parts too. Using a casing or the crystal of a formed quarry acts as using its
 * controller (the controller is boxed in once built): the screen opens, a module item goes in ({@link Quarries#formedOf}).
 * <p>
 * #514: {@link #FORMED} is set by the controller when its multiblock forms or breaks (only on a change): a formed
 * casing's stripes glow (an emissive layer in the model) and join into one ring round the base. The crystal adds its
 * status ({@link QuarryCrystalBlock}).
 */
public class QuarryPartBlock extends com.brandon3055.brandonscore.blocks.BlockBCore implements com.brandon3055.brandonscore.api.hud.IHudBlock,
        net.minecraft.world.level.block.EntityBlock {
    /** {@code casing} or {@code crystal}: the tooltip's words. */
    public final String part;

    /** #514: part of a formed quarry (set by the controller, {@link QuarryTile#checkFormed}). */
    public static final BooleanProperty FORMED = QuarryControllerBlock.FORMED;

    public QuarryPartBlock(Properties properties, String part) {
        super(properties);
        this.part = part;
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    /** #562: an empty block entity, so a DE I/O crystal set to Output gives power to the part ({@link QuarryPartTile}). */
    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuarryPartTile(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        tip.add(Component.translatable("tooltip.draconicascension.quarry." + part).withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.quarry.build").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    /** #511: a part of a formed quarry used with an item: as if the controller were used (a module goes in, or the screen). */
    @Override
    public InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        QuarryTile t = Quarries.formedOf(level, pos);
        if (t == null) return super.useItemOn(held, state, level, pos, player, hand, hit);
        return t.onBlockUse(t.getBlockState(), player, hand, hit);
    }

    /** #511: a part of a formed quarry used with an empty hand opens the controller's screen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        QuarryTile t = Quarries.formedOf(level, pos);
        if (t == null) return super.useWithoutItem(state, level, pos, player, hit);
        return t.onBlockUse(t.getBlockState(), player, InteractionHand.MAIN_HAND, hit);
    }

    /** A part placed or broken: the controller next to it looks again at once (it also looks every tick). */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        // #669: the crystal's Weave link goes on both ends (the controller under it keeps the link's state)
        if (this instanceof QuarryCrystalBlock && level.getBlockEntity(pos.below()) instanceof QuarryTile q)
            dev.restjack.draconicascension.weave.WeaveBuiltIns.broken(level, pos, q);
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

    /** #515: a neighbour of a casing changed: its quarry reads its redstone signal again. */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   @org.jetbrains.annotations.Nullable net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level.isClientSide() || this instanceof QuarryCrystalBlock) return;
        QuarryTile t = Quarries.controllerOf(level, pos);
        if (t != null) {
            t.readSignal();
            t.sidesChanged(); // #517: a storage beside it may have gone or changed
        }
    }

    /** #515: a comparator on a casing reads what the controller gives (the job, or #520 option 8's store fill). */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return !(this instanceof QuarryCrystalBlock);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        QuarryTile t = Quarries.controllerOf(level, pos);
        return t == null ? 0 : t.comparator();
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
