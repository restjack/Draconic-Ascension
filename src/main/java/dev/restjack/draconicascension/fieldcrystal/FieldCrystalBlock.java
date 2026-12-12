package dev.restjack.draconicascension.fieldcrystal;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Slab block; the block model is the slab, the renderer adds the socket crystal and steel ring. */
public class FieldCrystalBlock extends EntityBlockBCore implements IHudBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(5, 5, 5, 11, 13, 11));
    public final TechLevel techLevel;
    /** Creative Field Crystal (#181): Chaotic reach and limits, powers its machines with no power coming in. */
    public final boolean creative;

    public FieldCrystalBlock(Properties properties, TechLevel techLevel) {
        this(properties, techLevel, false);
    }

    public FieldCrystalBlock(Properties properties, TechLevel techLevel, boolean creative) {
        super(properties);
        this.techLevel = techLevel;
        this.creative = creative;
        setBlockEntity(() -> FieldCrystals.TILE.get(), true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        int t = techLevel.index;
        tip.add(Component.translatable("tooltip.draconicascension.field_crystal.what").withStyle(ChatFormatting.GRAY)); // #110
        tip.detail(Component.translatable("tooltip.draconicascension.field_crystal.how").withStyle(ChatFormatting.DARK_GRAY));
        tip.detail(Component.translatable(dev.restjack.draconicascension.ui.Plural.key("tooltip.draconicascension.field_crystal.stats", FieldLogic.links(t)),
                NumberFormat.full(FieldLogic.perMachineMax(t)), FieldLogic.machineMax(t),
                2 * FieldLogic.radiusMax(t) + 1, FieldLogic.links(t)).withStyle(ChatFormatting.DARK_AQUA));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "field_crystal");
        if (stack.get(FieldCrystals.SETTINGS.get()) != null) tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof FieldCrystalTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.GOLD));
        tile.addDisplayData(displayList);
    }
}
