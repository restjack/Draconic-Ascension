package dev.restjack.draconicascension.celestial;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static dev.restjack.draconicascension.celestial.CelestialLogic.*;

/**
 * Celestial Manipulator, Wyvern / Draconic / Chaotic: the block model is the crystals' tier slab; the renderer adds the
 * spinning pendant or the older ring-and-orb top, as the client config picks (#72). The placer becomes the owner.
 */
public class CelestialBlock extends EntityBlockBCore {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);
    public final int tier;
    /** Creative Celestial Manipulator (#181): Chaotic actions and rules, uses no power. */
    public final boolean creative;

    public CelestialBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public CelestialBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        setBlockEntity(() -> Celestials.TILE.get(), true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player p && level.getBlockEntity(pos) instanceof CelestialTile t) t.setOwner(p);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CelestialTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        Tuning u = CelestialConfig.tuning();
        tooltip.add(Component.translatable("tooltip.draconicascension.celestial.what").withStyle(ChatFormatting.GRAY));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tooltip, "celestial_manipulator");
        else tooltip.add(Component.translatable(dev.restjack.draconicascension.ui.Plural.key("tooltip.draconicascension.celestial.costs", u.maxDays()[tier]), NumberFormat.shortNum(u.weatherCost()[tier]), NumberFormat.shortNum(u.opPerSkippedTick()[tier]),
                u.maxDays()[tier]).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.draconicascension.celestial.tier." + TIER_NAMES[tier]).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.draconicascension.celestial.rule." + RULE_NAMES[u.rule()[tier]].toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.DARK_GRAY));
        var saved = stack.get(Celestials.DATA.get());
        if (saved != null) {
            long e = saved.copyTag().getLongOr("e", 0L);
            if (e > 0) tooltip.add(Component.translatable("tooltip.draconicascension.celestial.stored", NumberFormat.shortNum(e)).withStyle(ChatFormatting.AQUA));
            tooltip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        }
        super.appendHoverText(stack, tooltip);
    }
}
