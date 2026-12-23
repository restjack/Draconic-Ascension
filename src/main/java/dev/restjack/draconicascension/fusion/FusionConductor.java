package dev.restjack.draconicascension.fusion;


import com.brandon3055.brandonscore.blocks.BlockBCore;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import com.brandon3055.brandonscore.utils.ItemNBTHelper;
import dev.restjack.draconicascension.DAContent;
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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Fusion Conductor (restjack fork, Extras switch fusionConductor): floats on top of a Fusion Crafting Core and
 * automates it. Since unofficial-1.35 it can stand anywhere: with no core below it is decorative (crystal idles, no
 * arcs, screen says "Not above a Fusion Crafting Core"). Drawn by {@code RenderTileFusionConductor}.
 */
public class FusionConductor extends EntityBlockBCore {
    private static final VoxelShape SHAPE = Shapes.box(0.25, 0.1, 0.25, 0.75, 0.9, 0.75);

    public FusionConductor(Properties properties) {
        super(properties);
        setBlockEntity(DAContent.TILE_FUSION_CONDUCTOR::get, true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    public static final Component[] INFO = {
            Component.translatable("tooltip.draconicascension.fusion_conductor.place").withStyle(ChatFormatting.GRAY),
            Component.translatable("tooltip.draconicascension.fusion_conductor.io").withStyle(ChatFormatting.GRAY),
            Component.translatable("tooltip.draconicascension.fusion_conductor.capacitor").withStyle(ChatFormatting.GRAY)
    };

    public static final Component[] JEI_INFO = {
            Component.translatable("jei.draconicascension.fusion_conductor.1"),
            Component.translatable("jei.draconicascension.fusion_conductor.2"),
            Component.translatable("jei.draconicascension.fusion_conductor.3"),
            Component.translatable("jei.draconicascension.fusion_conductor.4"),
            Component.translatable("jei.draconicascension.fusion_conductor.5") // #607: AE2 and used catalysts
    };

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new ShiftTooltip();
        tip.add(INFO[0]); // #447: where it goes; how it works with Shift
        for (int i = 1; i < INFO.length; i++) tip.detail(INFO[i]);
        if (hasSavedSettings(stack))
            tip.add(SavedSettings.line(Component::translatable)
                    .withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    /** True when a broken conductor's item carries its settings (#106; Brandon's Core keeps them in its item data). */
    public static boolean hasSavedSettings(ItemStack stack) {
        return ItemNBTHelper.getCompound(stack).getCompoundOrEmpty(BlockBCore.BC_TILE_DATA_TAG)
                .getCompoundOrEmpty("bc_managed_data").contains("auto_craft");
    }

    /** Placer becomes the owner (owner + team + operators may change settings). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player p
                && level.getBlockEntity(pos) instanceof TileFusionConductor t) t.setOwner(p);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof TileFusionConductor t ? t.getComparatorOutput() : 0;
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction side) {
        return true;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
