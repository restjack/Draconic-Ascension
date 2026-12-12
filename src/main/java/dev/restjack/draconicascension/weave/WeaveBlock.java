package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Weave Relay and Weave I/O (#80), four tiers each, one block entity type. The tier slab and steel emitter are the
 * baked model; the floating diamond, the I/O's 16 jewels and the beams are drawn by the client renderer. The I/O gives
 * redstone on the sides its Out cards point at and offers a comparator (one picked colour's strength).
 */
public class WeaveBlock extends EntityBlockBCore {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(5, 5, 5, 11, 6.5, 11), Block.box(4, 9, 4, 12, 16, 12));
    public final int tier;
    public final boolean io;
    /** Creative Weave Relay / I/O (#181): Chaotic, with the most links, range and threads ({@link WeaveLogic#creative}). */
    public final boolean creative;

    public WeaveBlock(Properties properties, int tier, boolean io) {
        this(properties, tier, io, false);
    }

    public WeaveBlock(Properties properties, int tier, boolean io, boolean creative) {
        super(properties);
        this.tier = tier;
        this.io = io;
        this.creative = creative;
        this.canProvidePower = io;
        setBlockEntity(() -> Weave.TILE.get(), true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return io;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof WeaveTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        WeaveLogic.Tuning u = creative ? WeaveLogic.creative(WeaveConfig.tuning()) : WeaveConfig.tuning();
        String k = "tooltip.draconicascension.weave.";
        tip.add(Component.translatable(k + (io ? "io" : "relay")).withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(k + "links", u.links()[tier], u.range()[tier]).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (io) tip.detail(Component.translatable(k + "cards", u.colours()[tier], u.remotes()[tier], u.remoteRange()[tier]).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.detail(Component.translatable(k + "binder").withStyle(ChatFormatting.DARK_GRAY));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), io ? "weave_io" : "weave_relay");
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
