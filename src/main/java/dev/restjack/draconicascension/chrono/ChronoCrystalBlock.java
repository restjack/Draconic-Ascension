package dev.restjack.draconicascension.chrono;

import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.CreativeTier;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Chrono Crystal (#512): the Field Crystal slab with a clock face; the renderer adds the socket crystal and a steel ring
 * that turns faster with the multiplier. The placer becomes the owner; the comparator gives 15 while it speeds
 * something up.
 */
public class ChronoCrystalBlock extends EntityBlockBCore implements IHudBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(5, 5, 5, 11, 13, 11));
    /** 0 Drake .. 3 Chaotic; the Creative crystal has 3 and {@link #creative}. */
    public final int tier;
    /** Creative Chrono Crystal: runs at the server's multiplier cap and pays nothing. */
    public final boolean creative;

    public ChronoCrystalBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        setBlockEntity(() -> Chronos.TILE.get(), true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player p && level.getBlockEntity(pos) instanceof ChronoTile t && t.owner.isNull()) t.setOwner(p);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ChronoTile t) t.placedNow();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof ChronoTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        ChronoLogic.Tuning u = ChronoConfig.tuning();
        int mult = ChronoLogic.multiplier(u, tier, creative), r = ChronoLogic.radiusMax(u, tier, creative);
        tip.add(Component.translatable("tooltip.draconicascension.chrono_crystal.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.chrono_crystal.stats", mult, 2 * r + 1).withStyle(ChatFormatting.AQUA));
        if (creative) CreativeTier.tooltip(tip.details(), "chrono_crystal");
        else tip.detail(Component.translatable("tooltip.draconicascension.chrono_crystal.cost",
                NumberFormat.shortNum(ChronoLogic.costPerBlock(u.baseCost(), mult))).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable("tooltip.draconicascension.chrono_crystal.limits").withStyle(ChatFormatting.DARK_GRAY));
        if (stack.get(Chronos.SETTINGS.get()) != null) tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof ChronoTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.GOLD));
        displayList.add(dev.restjack.draconicascension.ui.StatusBox.text(tile.statusLine()));
    }
}
