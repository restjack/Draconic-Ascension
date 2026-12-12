package dev.restjack.draconicascension.solar;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

import dev.restjack.draconicascension.ui.CreativeTier;
import java.util.List;

/** Field Crystal slab with a solar-cell top; the renderer adds the gimbal, the cored crystal and the corner gems. */
public class SolarCrystalBlock extends EntityBlockBCore implements IHudBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(4, 5, 4, 12, 15, 12));
    public final TechLevel techLevel;
    /** Creative Solar Crystal (#181): Chaotic numbers, full output day and night, anywhere. */
    public final boolean creative;

    public SolarCrystalBlock(Properties properties, TechLevel techLevel) {
        this(properties, techLevel, false);
    }

    public SolarCrystalBlock(Properties properties, TechLevel techLevel, boolean creative) {
        super(properties);
        this.techLevel = techLevel;
        this.creative = creative;
        setBlockEntity(() -> SolarCrystals.TILE.get(), true);
    }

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
        return level.getBlockEntity(pos) instanceof SolarCrystalTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        int t = techLevel.index;
        SolarLogic.Tuning u = SolarConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.solar_crystal.what").withStyle(ChatFormatting.GRAY));
        if (creative) CreativeTier.tooltip(tip.details(), "solar_crystal");
        else {
            tip.detail(Component.translatable(dev.restjack.draconicascension.ui.Plural.key("tooltip.draconicascension.solar_crystal.stats", SolarLogic.links(t)), NumberFormat.shortNum(u.peak()[t]),
                    SolarLogic.links(t), Math.round(u.nightFloor()[t] * 100)).withStyle(ChatFormatting.GOLD));
            tip.detail(Component.translatable("tooltip.draconicascension.solar_crystal.where." + t).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.get(SolarCrystals.SETTINGS.get()) != null) tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof SolarCrystalTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.GOLD));
        tile.addDisplayData(displayList);
    }
}
