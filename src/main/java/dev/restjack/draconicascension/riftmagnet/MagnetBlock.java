package dev.restjack.draconicascension.riftmagnet;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.gadget.Gadgets;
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

import java.util.List;

/** The magnet: a plinth with an antenna mast (block model; the selection box is the plinth only), one block entity type for all four tiers (Drake to Chaotic, #121). */
public class MagnetBlock extends EntityBlockBCore {
    private static final VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(1, 5, 1, 15, 10, 15));
    /** DA scale: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic ({@link MagnetLogic}); comes from the block id. */
    public final int tier;

    public MagnetBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        setBlockEntity(() -> Gadgets.TILE_MAGNET.get(), true);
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
        return level.getBlockEntity(pos) instanceof MagnetTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tip.add(Component.translatable("tooltip.draconicascension.rift_magnet.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.rift_magnet.stats", MagnetTile.maxRange(tier),
                NumberFormat.full(MagnetTile.tankSize(tier)),
                MagnetLogic.upkeep(GadgetConfig.get(GadgetConfig.MAGNET_UPKEEP), tier, MagnetTile.maxRange(tier))).withStyle(ChatFormatting.LIGHT_PURPLE));
        var saved = stack.get(Gadgets.MAGNET_DATA.get());
        if (saved != null) {
            var t = saved.copyTag();
            int[] rad = t.getIntArray("rad").filter(a -> a.length == 3)
                    .orElseGet(() -> MagnetLogic.radiusFromRange(t.getIntOr("range", 0), 64)); // saves from before the box
            List<SavedSettings.Part> parts = new java.util.ArrayList<>();
            parts.add(SavedSettings.part("tooltip.draconicascension.rift_magnet.saved.box", MagnetLogic.size(rad)));
            int filter = t.getList("filter").map(l -> l.size()).orElse(0), xp = t.getIntOr("xp", 0);
            if (filter > 0) parts.add(SavedSettings.part("tooltip.draconicascension.rift_magnet.saved.filter", filter));
            if (xp > 0) parts.add(SavedSettings.part("tooltip.draconicascension.rift_magnet.saved.xp", NumberFormat.full(xp)));
            tip.add(SavedSettings.line(Component::translatable, parts).withStyle(ChatFormatting.AQUA));
        }
        if (MagnetLogic.canUpgrade(tier)) tip.detail(Component.translatable("tooltip.draconicascension.rift_magnet.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
