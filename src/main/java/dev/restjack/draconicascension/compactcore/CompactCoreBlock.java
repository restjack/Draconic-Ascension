package dev.restjack.draconicascension.compactcore;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.restjack.draconicascension.ui.CreativeTier;

import java.util.List;

/** Energy store ("Orbit Core": slab + floating orb); one block entity type for all four tiers (Drake to Chaotic, #116). */
public class CompactCoreBlock extends EntityBlockBCore {
    /** DA scale: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic ({@link CompactCoreLogic}); comes from the block id. */
    public final int tier;
    /** Creative Compact Energy Core (#181): Chaotic numbers, never runs dry and never fills. */
    public final boolean creative;

    public CompactCoreBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public CompactCoreBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        setBlockEntity(() -> Gadgets.TILE_CORE.get(), true);
    }

    /** The slab under the floating orb (CoreRenderer draws the orb and rings): the crystals' 5 px slab and base. */
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 5, 16);

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CompactCoreTile t ? t.comparator() : 0;
    }

    /** After the item's saved settings are on the core: the placer owns it and keeps a saved channel only if they may join it. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof CompactCoreTile t)
            t.placedBy(placer instanceof net.minecraft.server.level.ServerPlayer p ? p : null);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tip.add(Component.translatable("tooltip.draconicascension.compact_core.what").withStyle(ChatFormatting.GRAY));
        if (creative) CreativeTier.tooltip(tip.details(), "compact_energy_core");
        else tip.detail(Component.translatable("tooltip.draconicascension.compact_core.stats", NumberFormat.shortNum(CompactCoreTile.capacity(tier)),
                NumberFormat.shortNum(CompactCoreTile.rate(tier))).withStyle(ChatFormatting.GOLD));
        var saved = stack.get(Gadgets.CORE_DATA.get());
        if (saved != null && !creative) {
            long e = saved.copyTag().getLongOr("e", 0L);
            tip.add(Component.translatable("tooltip.draconicascension.compact_core.stored", NumberFormat.full(e),
                    NumberFormat.shortNum(CompactCoreTile.capacity(tier))).withStyle(ChatFormatting.AQUA));
            tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        }
        if (CompactCoreLogic.canUpgrade(tier) && !creative) tip.detail(Component.translatable("tooltip.draconicascension.compact_core.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
