package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.ui.Feedback;
import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Trophy pedestal: shows one item floating over its top plate. Use it with an item to put one in (one at a time),
 * with an empty hand (or with anything while it holds one) to take it back; sneak + use with an empty hand turns
 * spinning on / off. Since #127 only the owner (the placer), their team or an op may do these; anyone can look.
 * <p>
 * #151: a stranger who breaks an owned pedestal, or an explosion, doesn't free the item: it stays saved on the
 * pedestal item that drops ({@link TrophyPedestalTile#carryAway()}). Pistons can't move it (it has a block entity).
 * Anything else that removes the block (commands, the Wither, other mods) drops the item loose as before, never lost.
 */
public class TrophyPedestalBlock extends BaseEntityBlock {
    public static final MapCodec<TrophyPedestalBlock> CODEC = simpleCodec(TrophyPedestalBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(5, 3, 5, 11, 13, 11),
            Block.box(3, 13, 3, 13, 15, 13));

    public TrophyPedestalBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrophyPedestalTile(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** World use (#127), shown on the item tooltip. */
    public static final KeyHints USE_HINTS = KeyHints.of().rightClick("tooltip.draconicascension.trophy_pedestal.use")
            .sneakRightClick("tooltip.draconicascension.trophy_pedestal.use.sneak");

    static final String MSG = "msg.draconicascension.trophy_pedestal.";

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide() && by instanceof Player p && level.getBlockEntity(pos) instanceof TrophyPedestalTile tile) tile.placedBy(p);
    }

    /** #151: a stranger's break keeps the item on the dropped pedestal item. Runs before the block is removed. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof TrophyPedestalTile tile && tile.keepsItemOnBreak(sp))
            tile.carryAway();
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** #151: an explosion (whoever lit it) keeps the item on the dropped pedestal item; that one always drops. */
    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
        if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK && level.getBlockEntity(pos) instanceof TrophyPedestalTile tile
                && tile.keepsItemOnBreak(null))
            tile.carryAway();
        super.onExplosionHit(state, level, pos, explosion, onHit);
    }

    /** #151: the pedestal already dropped as the item that carries the shown item: no second pedestal. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof TrophyPedestalTile tile && tile.carried()) return List.of();
        return super.getDrops(state, params);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrophyPedestalTile tile)
                || TrophyPedestalRules.of(!tile.item().isEmpty(), stack.isEmpty(), player.isSecondaryUseActive()) != TrophyPedestalRules.Action.PUT)
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer sp && tile.mayEdit(sp)) {
            tile.setFace(TrophyPedestalRules.faceFor(player.getDirection().get2DDataValue())); // #372: a statue looks at the player
            tile.setItem(stack.consumeAndReturn(1, player));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrophyPedestalTile tile)) return InteractionResult.PASS;
        // reached with an empty hand, or with an item while the pedestal already shows one (the item is not used)
        var action = TrophyPedestalRules.of(!tile.item().isEmpty(), player.getMainHandItem().isEmpty(), player.isSecondaryUseActive());
        if (action == TrophyPedestalRules.Action.NONE || action == TrophyPedestalRules.Action.PUT) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!tile.mayEdit(sp)) return InteractionResult.SUCCESS;
        if (action == TrophyPedestalRules.Action.TOGGLE_SPIN) {
            tile.setSpin(!tile.spins());
            Feedback.bar(sp, Feedback.Kind.ROW, MSG + (tile.spins() ? "spin_on" : "spin_off"));
        } else {
            ItemStack out = tile.item();
            tile.setItem(ItemStack.EMPTY);
            if (!player.getInventory().add(out)) player.drop(out, false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        return level.getBlockEntity(pos) instanceof TrophyPedestalTile tile && !tile.item().isEmpty() ? 15 : 0;
    }
}
