package dev.restjack.draconicascension.vault;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Rift Vault, four tiers, one block entity type (job 19). Faces the player who places it; the three colour inlays sit
 * on the lid, left to right as seen from the front. Comparator: share of the channel's slots in use.
 */
public class VaultBlock extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);
    public final int tier;

    public VaultBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        setMobResistant();
        setExplosionResistant();
        setBlockEntity(() -> RiftVaults.TILE.get(), false);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Which inlay (0-2, left to right seen from the front) a click on the lid at {@code hit} is over. */
    public static int inlayAt(BlockState state, BlockPos pos, Vec3 hit) {
        Direction f = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
        Direction right = f.getCounterClockWise();
        double lx = hit.x - pos.getX() - 0.5, lz = hit.z - pos.getZ() - 0.5;
        double t = lx * right.getStepX() + lz * right.getStepZ();
        return t < -1.0 / 6 ? 0 : t < 1.0 / 6 ? 1 : 2;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof VaultTile t) t.placedBy(placer instanceof Player p ? p : null);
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
        return level.getBlockEntity(pos) instanceof VaultTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        VaultConfig.Tuning u = VaultConfig.tuning();
        tooltip.add(Component.translatable("tooltip.draconicascension.rift_vault.what").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.draconicascension.rift_vault.stats", u.slots(tier), u.multiplier(tier)).withStyle(ChatFormatting.GOLD));
        var saved = stack.get(RiftVaults.VAULT_DATA.get());
        VaultKey key = saved == null ? null : VaultKey.parse(saved.copyTag().getStringOr("key", ""));
        if (key != null) {
            String name = saved.copyTag().getStringOr("name", "");
            tooltip.add(Component.translatable("tooltip.draconicascension.rift_vault.channel",
                    name.isEmpty() ? VaultNetwork.colours(key) : Component.literal(name)).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.draconicascension.rift_vault.key", VaultNetwork.colours(key), VaultNetwork.scopeName(key.scope()))
                    .withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.draconicascension.rift_vault.fresh").withStyle(ChatFormatting.DARK_AQUA));
        }
        tooltip.add(Component.translatable("tooltip.draconicascension.rift_vault.safe").withStyle(ChatFormatting.GREEN));
        super.appendHoverText(stack, tooltip);
    }
}
