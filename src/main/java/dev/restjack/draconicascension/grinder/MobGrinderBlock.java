package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Mob Grinder tier block. DA's model: the crystals' tier slab under a steel body whose eyes light while it runs
 * (facing, active). Faces the player who places it; the kill
 * zone is in front of its face.
 */
public class MobGrinderBlock extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public final int tier;
    /** Creative Mob Grinder (#181): Chaotic numbers, runs with no power. */
    public final boolean creative;

    public MobGrinderBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public MobGrinderBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
        setMobResistant();
        setExplosionResistant();
        setBlockEntity(() -> MobGrinders.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter world, BlockPos pos, @Nullable Direction side) {
        return true;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof MobGrinderTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        GrinderLogic.Tuning u = GrinderConfig.tuning();
        int w = GrinderLogic.zoneWidth(u.maxSize()[tier]);
        tip.add(Component.translatable("tooltip.draconicascension.mob_grinder.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.mob_grinder.stats", w + "x" + w + "x" + w,
                GrinderLogic.roman(u.looting()[tier]), GrinderLogic.rate(GrinderLogic.killsPerSecond(u.interval()[tier], u.perStrike()[tier]))).withStyle(ChatFormatting.GOLD));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "mob_grinder");
        else tip.detail(Component.translatable("tooltip.draconicascension.mob_grinder.power", NumberFormat.full(u.opPerHealth()[tier]),
                NumberFormat.full(u.xpTank()[tier])).withStyle(ChatFormatting.DARK_GRAY));
        // #602: Draconic Evolution's own Mob Grinder stays the Drake step (the Wyvern fusion's catalyst)
        if (tier == GrinderLogic.WYVERN && !creative) tip.detail(Component.translatable("tooltip.draconicascension.mob_grinder.drake_step").withStyle(ChatFormatting.AQUA));
        var saved = stack.get(MobGrinders.GRINDER_DATA.get());
        if (saved != null) {
            var t = saved.copyTag();
            long e = t.getLongOr("e", 0L);
            int xp = t.getIntOr("xp", 0);
            if (e > 0 || xp > 0) tip.add(Component.translatable("tooltip.draconicascension.mob_grinder.stored",
                    NumberFormat.full(e), NumberFormat.full(xp)).withStyle(ChatFormatting.AQUA));
            tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        }
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
