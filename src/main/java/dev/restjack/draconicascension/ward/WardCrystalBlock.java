package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

/** Same slab + socket as the Field Crystal; the renderer adds the rose crystal, the two rings and the dome. */
public class WardCrystalBlock extends EntityBlockBCore implements IHudBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(5, 5, 5, 11, 13, 11));
    public final TechLevel techLevel;
    /** Creative Ward Crystal (#181): Chaotic range and chunk budget, uses no power. */
    public final boolean creative;

    public WardCrystalBlock(Properties properties, TechLevel techLevel) {
        this(properties, techLevel, false);
    }

    public WardCrystalBlock(Properties properties, TechLevel techLevel, boolean creative) {
        super(properties);
        this.techLevel = techLevel;
        this.creative = creative;
        setBlockEntity(() -> WardCrystals.TILE.get(), true);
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
        return level.getBlockEntity(pos) instanceof WardCrystalTile t ? t.comparator() : 0;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof WardCrystalTile t) t.onBroken();
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        // the tile is gone by now; make sure no ticket outlives the block (explosions, /setblock, pistons)
        WardTickets.releaseAll(level, pos);
        WardRegistry.gone(level, pos); // #663: also when no player broke it
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        int t = techLevel.index;
        var tu = Config.ward();
        tip.add(Component.translatable("tooltip.draconicascension.ward_crystal.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.ward_crystal.stats", 2 * tu.range()[t] + 1, 2 * tu.range()[t] + 1,
                tu.budget()[t], tu.extraLoaded()[t], NumberFormat.full(tu.scaled(tu.perChunk()))).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "ward_crystal");
        var saved = stack.get(WardCrystals.SETTINGS.get());
        if (saved != null) {
            var tag = saved.copyTag();
            int o = tag.getIntOr("opts", 0), list = tag.getIntOr("list", 0);
            List<SavedSettings.Part> w = new java.util.ArrayList<>();
            w.add(SavedSettings.part("tooltip.draconicascension.ward_crystal.chunks", tag.getLongArray("w").map(v -> v.length).orElse(1)));
            String p = "screen.draconicascension.ward_crystal.w.";
            if (list == WardLogic.LIST_ALLOW) w.add(SavedSettings.part(p + "allow_only"));
            else {
                if (WardLogic.has(o, WardLogic.HOSTILE)) w.add(SavedSettings.part(p + "hostile"));
                if (WardLogic.has(o, WardLogic.PASSIVE)) w.add(SavedSettings.part(p + "passive"));
                if (list == WardLogic.LIST_DENY) w.add(SavedSettings.part(p + "deny"));
            }
            if (WardLogic.has(o, WardLogic.TP_LEAVE) || WardLogic.has(o, WardLogic.TP_ENTER)) w.add(SavedSettings.part(p + "tp"));
            if (WardLogic.has(o, WardLogic.GRIEF_PICK) || WardLogic.has(o, WardLogic.GRIEF_BLAST)) w.add(SavedSettings.part(p + "grief"));
            tip.add(SavedSettings.line(Component::translatable, w).withStyle(ChatFormatting.AQUA));
            tip.detail(Component.translatable("tooltip.draconicascension.ward_crystal.configured.info").withStyle(ChatFormatting.DARK_GRAY));
        }
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof WardCrystalTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        tile.addDisplayData(displayList);
    }
}
