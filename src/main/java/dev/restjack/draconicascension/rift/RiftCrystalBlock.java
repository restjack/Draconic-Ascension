package dev.restjack.draconicascension.rift;

import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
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

/** Rift Crystal (Basic / Wyvern / Draconic / Chaotic / Creative, and the Void): the slab + portal core; the renderer adds the rest. */
public class RiftCrystalBlock extends EntityBlockBCore implements IHudBlock {
    private static final VoxelShape CRYSTAL = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(4, 5, 4, 12, 14, 12));
    /** One box for outlines (selection, Crystal Binder link highlight): the two-box shape drew a double outline. */
    private static final VoxelShape OUTLINE = Block.box(0, 0, 0, 16, 14, 16);
    public final int tier;
    /** The Rift Void Crystal: a creative crystal that destroys every OP it receives. */
    public final boolean voidSink;

    public RiftCrystalBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public RiftCrystalBlock(Properties properties, int tier, boolean voidSink) {
        super(properties);
        this.tier = tier;
        this.voidSink = voidSink;
        setBlockEntity(() -> RiftContent.CRYSTAL_TILE.get(), true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CRYSTAL;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RiftCrystalTile t ? t.comparator() : 0;
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RiftCrystalTile t ? t.signalOut() : 0;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof RiftCrystalTile t) t.onBroken();
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        RiftTickets.set(level, pos, false);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var t = RiftConfig.get();
        if (voidSink) {
            tooltip.add(Component.translatable("tooltip.draconicascension.rift.void").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.draconicascension.rift.void2").withStyle(ChatFormatting.DARK_PURPLE));
            super.appendHoverText(stack, tooltip);
            return;
        }
        tooltip.add(Component.translatable("tooltip.draconicascension.rift." + (tier == RiftLogic.BASIC ? "basic" : "crystal")).withStyle(ChatFormatting.GRAY));
        int r = t.range()[tier];
        Component range = r == RiftLogic.RANGE_ANY ? Component.translatable("tooltip.draconicascension.rift.range_any")
                : r == RiftLogic.RANGE_DIM ? Component.translatable("tooltip.draconicascension.rift.range_dim")
                : Component.translatable("tooltip.draconicascension.rift.range_blocks", r);
        tooltip.add(Component.translatable("tooltip.draconicascension.rift.stats", tier == RiftLogic.CREATIVE ? "∞" : RiftLogic.shortNumber(t.rate(tier)), range,
                Component.translatable(t.crossDim()[tier] ? "tooltip.draconicascension.rift.cross_yes" : "tooltip.draconicascension.rift.cross_no")).withStyle(ChatFormatting.LIGHT_PURPLE));
        var saved = stack.get(RiftContent.SETTINGS.get());
        if (saved != null) {
            tooltip.add(Component.translatable("tooltip.draconicascension.rift.configured").withStyle(ChatFormatting.AQUA));
            if (saved.copyTag().getBooleanOr("up", false))
                tooltip.add(Component.translatable("item.draconicascension.rift_dimensional_upgrade").withStyle(ChatFormatting.DARK_PURPLE));
        }
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof RiftCrystalTile tile)) return;
        displayList.add(Component.translatable(asItem().getDescriptionId()).withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        tile.addDisplayData(displayList);
    }
}
