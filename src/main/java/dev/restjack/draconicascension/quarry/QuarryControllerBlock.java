package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * Quarry Controller (#511), one block entity type for the five tiers (Drake to Creative). The tier sets the speed, the
 * lane width and the cost per block. {@code formed} lights the block while its multiblock stands. Part 5: the
 * overlay ({@link QuarryOverlay}) while a Quarry Remote or a Shield Gauntlet is held.
 */
public class QuarryControllerBlock extends EntityBlockBCore implements com.brandon3055.brandonscore.api.hud.IHudBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public final int tier;

    public QuarryControllerBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
        setBlockEntity(() -> Quarries.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    /** #515: a neighbour changed: the controller reads its redstone signal again (also from the casings). */
    @Override
    public void neighborChanged(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, Block block,
                                   @org.jetbrains.annotations.Nullable net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof QuarryTile t) t.readSignal();
    }

    /** #515: a comparator reads the job: 0 no job, 1-14 its percent, 15 done; #520 option 8: or the store's fill. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        return level.getBlockEntity(pos) instanceof QuarryTile t ? t.comparator() : 0;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(FORMED) ? 9 : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        QuarryMath.Tuning u = QuarryConfig.tuning();
        String p = "tooltip.draconicascension.quarry.";
        tip.add(Component.translatable(p + "controller").withStyle(ChatFormatting.GRAY));
        CustomData d = stack.get(Quarries.DATA.get());
        if (d != null) {
            CompoundTag t = d.copyTag();
            if (t.getBooleanOr("job", false))
                tip.add(Component.translatable(p + "job", t.getIntOr("index", 0), t.getIntOr("total", 0)).withStyle(ChatFormatting.GOLD));
            int held = t.getList("pending").map(l -> l.size()).orElse(0);
            if (held > 0) tip.add(Component.translatable(p + "held", held).withStyle(ChatFormatting.GOLD));
            carried(t, tip); // #579
        }
        tip.detail(Component.translatable(p + "tier." + QuarryMath.TIER_NAMES[tier]).withStyle(ChatFormatting.AQUA));
        tip.detail(Component.translatable(p + "speed", NumberFormat.decimal(QuarryMath.speed(u, tier)), QuarryMath.width(u, tier),
                QuarryMath.HEADS[tier]).withStyle(ChatFormatting.GRAY));
        tip.detail((QuarryMath.creative(tier) ? Component.translatable(p + "cost.free")
                : Component.translatable(p + "cost", QuarryOp.op(QuarryMath.cost(u, tier, 0)), NumberFormat.decimal(u.feePercent()[tier])))
                .withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable("tooltip.draconicascension.quarry.build").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    /** #579: what else the item carries: its modules, the queue, stored OP, then the saved-settings line. */
    private static void carried(CompoundTag t, ShiftTooltip tip) {
        int mods = t.getCompound("mods").flatMap(m -> m.getList("items")).map(l -> l.size()).orElse(0);
        if (mods > 0) tip.add(Component.translatable("tooltip.draconicascension.quarry.item.modules", mods).withStyle(ChatFormatting.GOLD));
        int queued = t.getCompound("queue").flatMap(q -> q.getList("jobs")).map(l -> l.size()).orElse(0);
        if (queued > 0) tip.add(Component.translatable("tooltip.draconicascension.quarry.item.queue", queued).withStyle(ChatFormatting.GOLD));
        long e = t.getLongOr("e", 0L);
        if (e > 0) tip.add(Component.translatable("tooltip.draconicascension.quarry.item.op", QuarryOp.op(e)).withStyle(ChatFormatting.GOLD));
        tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
    }

    @Override
    public boolean shouldDisplayHudText(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        return QuarryOverlay.holding(player);
    }

    @Override
    public void generateHudText(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, List<Component> lines) {
        QuarryOverlay.lines(level, pos, lines);
    }
}
