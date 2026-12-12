package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.SavedSettings;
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
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Rift Vault, four tiers, one block entity type (job 19). Faces the player who places it; the three colour inlays sit
 * in the code strip on the lid's front, left to right as you face the vault. Comparator: share of the channel's slots
 * in use. The block model is only its break particles: the vault itself is drawn by its renderer (run 2b).
 */
public class VaultBlock extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Run 2g: single, or one half of a double vault (vanilla's chest types: LEFT has its partner clockwise of the facing). */
    public static final EnumProperty<ChestType> TYPE = BlockStateProperties.CHEST_TYPE;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);
    /** A double half's shape, reaching to its partner's side (by the partner's direction). */
    private static final java.util.Map<Direction, VoxelShape> HALF = java.util.Map.of(
            Direction.NORTH, Block.box(1, 0, 0, 15, 14, 15), Direction.SOUTH, Block.box(1, 0, 1, 15, 14, 16),
            Direction.WEST, Block.box(0, 0, 1, 15, 14, 15), Direction.EAST, Block.box(1, 0, 1, 16, 14, 15));
    public final int tier;
    /**
     * Creative Vault (#181): a Chaotic vault on the Chaotic channels; while one is loaded its channel holds an endless
     * count per slot ({@link VaultLogic#CREATIVE_MULT}, shown as ∞). Slots and saved data stay as they are.
     */
    public final boolean creative;

    public VaultBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public VaultBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TYPE, ChestType.SINGLE));
        setMobResistant();
        setExplosionResistant();
        setBlockEntity(() -> RiftVaults.TILE.get(), true); // run 2g: ticks for the Push / Pull card
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TYPE);
    }

    /** The direction of a double half's partner (vanilla's rule: LEFT clockwise of the facing, RIGHT counter-clockwise). */
    public static Direction partnerDirection(BlockState state) {
        Direction f = state.getValue(FACING);
        return state.getValue(TYPE) == ChestType.LEFT ? f.getClockWise() : f.getCounterClockWise();
    }

    /**
     * Run 2g, double vaults (the owner, 2026-12-05): placed beside a single vault of the same tier, facing the same way, whose
     * key (scope, owner, colours, tier) is the key the new vault will have, the two join into one wide vault. Sneaking
     * never joins.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockState st = defaultBlockState().setValue(FACING, facing);
        if (context.isSecondaryUseActive()) return st;
        VaultKey key = placedKey(context.getItemInHand(), context.getPlayer());
        if (key == null) return st;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (joins(level, pos.relative(facing.getClockWise()), facing, key)) return st.setValue(TYPE, ChestType.LEFT);
        if (joins(level, pos.relative(facing.getCounterClockWise()), facing, key)) return st.setValue(TYPE, ChestType.RIGHT);
        return st;
    }

    /** The key a vault placed from {@code stack} will have (its saved key on this tier, or a fresh one). */
    @Nullable VaultKey placedKey(ItemStack stack, @Nullable Player player) {
        var saved = stack.get(RiftVaults.VAULT_DATA.get());
        if (saved != null) {
            VaultKey k = VaultKey.parse(saved.copyTag().getStringOr("key", ""), tier);
            if (k != null) return k.withTier(tier);
        }
        return player != null ? new VaultKey(VaultKey.Scope.PERSONAL, player.getUUID(), 0, 0, 0, tier) : VaultKey.ofPublic(0, 0, 0).withTier(tier);
    }

    private boolean joins(Level level, BlockPos at, Direction facing, VaultKey key) {
        BlockState n = level.getBlockState(at);
        if (!n.is(this) || n.getValue(TYPE) != ChestType.SINGLE || n.getValue(FACING) != facing) return false;
        return level.getBlockEntity(at) instanceof VaultTile t && key.equals(t.key());
    }

    /** The partner half takes the other type when this one joined it; a half whose partner is gone becomes single. */
    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     BlockPos pos, Direction dir, BlockPos neighbourPos, BlockState neighbour, net.minecraft.util.RandomSource random) {
        if (neighbour.is(this) && dir.getAxis().isHorizontal()) {
            ChestType nt = neighbour.getValue(TYPE);
            if (state.getValue(TYPE) == ChestType.SINGLE && nt != ChestType.SINGLE && state.getValue(FACING) == neighbour.getValue(FACING)
                    && partnerDirection(neighbour) == dir.getOpposite())
                return state.setValue(TYPE, nt.getOpposite());
            if (state.getValue(TYPE) != ChestType.SINGLE && partnerDirection(state) == dir
                    && (nt == ChestType.SINGLE || partnerDirection(neighbour) != dir.getOpposite() || neighbour.getValue(FACING) != state.getValue(FACING)))
                return state.setValue(TYPE, ChestType.SINGLE);
        } else if (state.getValue(TYPE) != ChestType.SINGLE && partnerDirection(state) == dir) {
            return state.setValue(TYPE, ChestType.SINGLE);
        }
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(TYPE) == ChestType.SINGLE ? SHAPE : HALF.get(partnerDirection(state));
    }

    /**
     * Which inlay (0-2, left to right as you face the vault) a click at {@code hit} on face {@code face} is on, or -1:
     * only the front face counts (docs/jobs/19-vault-design.md, "Hit areas").
     */
    public static int inlayAt(BlockState state, BlockPos pos, Direction face, Vec3 hit) {
        Direction f = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
        if (face != f) return -1;
        Direction right = f.getCounterClockWise();
        double lx = hit.x - pos.getX() - 0.5, lz = hit.z - pos.getZ() - 0.5;
        double x = 8 + 16 * (lx * right.getStepX() + lz * right.getStepZ());
        double y = 16 * (hit.y - pos.getY());
        return VaultLogic.inlayAt(x, y);
    }

    /** Block events (lid, viewers, kit burst, remote shimmer) go to the block entity, on both sides. */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        var be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }

    /** A quiet, rare hum while the lid is open (client only). */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (random.nextInt(3) == 0 && level.getBlockEntity(pos) instanceof VaultTile t && t.lidOpenness(level.getGameTime(), 0) > 0.5F)
            level.playLocalSound(pos, RiftVaults.SOUND_HUM.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.25F, 0.6F, false);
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
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        VaultConfig.Tuning u = VaultConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.rift_vault.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.rift_vault.stats", u.slots(tier), u.cardSlots(tier)).withStyle(ChatFormatting.GOLD));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "rift_vault");
        var saved = stack.get(RiftVaults.VAULT_DATA.get());
        VaultKey key = saved == null ? null : VaultKey.parse(saved.copyTag().getStringOr("key", ""), tier);
        if (key != null) {
            String name = saved.copyTag().getStringOr("name", "");
            tip.add(SavedSettings.line(Component::translatable, SavedSettings.part("tooltip.draconicascension.rift_vault.channel",
                    name.isEmpty() ? VaultNetwork.tierColours(key.withTier(tier)) : Component.literal(name))).withStyle(ChatFormatting.AQUA));
            tip.detail(Component.translatable("tooltip.draconicascension.rift_vault.key", VaultNetwork.tierColours(key.withTier(tier)),
                    VaultNetwork.scopeName(key.scope())).withStyle(ChatFormatting.DARK_AQUA));
            if (key.tier() < tier)
                tip.detail(Component.translatable("tooltip.draconicascension.rift_vault.upgraded", RiftVaults.tierName(key.tier())).withStyle(ChatFormatting.GOLD));
        } else {
            tip.detail(Component.translatable("tooltip.draconicascension.rift_vault.fresh").withStyle(ChatFormatting.DARK_AQUA));
        }
        tip.detail(Component.translatable("tooltip.draconicascension.rift_vault.safe").withStyle(ChatFormatting.GREEN));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
