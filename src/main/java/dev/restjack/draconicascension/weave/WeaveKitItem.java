package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.function.Consumer;

/**
 * Weave Upgrade Kit (#320): right-click a placed Weave Relay, Weave I/O or Weave Tap of the tier just below to raise it
 * one tier in place, like the Vault and Injector Upgrade Kits. One kit per step (Wyvern, Draconic, Chaotic), one kit
 * for all three blocks. Links, sides, threads, colours, filters, names, owner and lock all stay and nothing drops: the
 * old block entity's state goes into the new one ({@link WeaveTile#takeForKit}, {@link WeaveTile#upgradedFrom}). A
 * tier's limits only grow, so nothing is lost on the way up.
 */
public class WeaveKitItem extends Item {
    private final int tier;

    public WeaveKitItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    /** The tier the kit makes: 1 Wyvern, 2 Draconic, 3 Chaotic. */
    public int tier() {
        return tier;
    }

    /** onItemUseFirst, not useOn: a Weave crystal opens its screen on right-click, and the block is asked before Item.useOn. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WeaveBlock have) || !(level.getBlockEntity(pos) instanceof WeaveTile old)) return InteractionResult.PASS;
        // Adventure mode (no building): the kit is a plain item there, like the Injector kit.
        if (ctx.getPlayer() == null || !ctx.getPlayer().mayBuild()) return InteractionResult.PASS;
        String why = WeaveLogic.kitRefusal(tier, have.tier, have.creative);
        // The client asks the same question (the tier is in the block), so a refused kit doesn't swing; only the server changes the block.
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return why.isEmpty() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        if (!why.isEmpty()) {
            Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.weave_kit." + why, tierName(tier - 1), tierName(tier), tierName(have.tier));
            return InteractionResult.FAIL;
        }
        if (!old.mayEdit(p)) {
            TeamAccess.tellBlocked(p, old.accessOwnerName());
            return InteractionResult.FAIL;
        }
        upgrade(level, pos, state, old, next(have, tier));
        if (!p.getAbilities().instabuild) stack.shrink(1);
        UiSounds.weaveUpgrade(level, pos, Weave.SOUND_UPGRADE.get());
        Feedback.bar(p, Feedback.Kind.DONE, "msg.draconicascension.weave_kit.done", tierName(tier));
        return InteractionResult.SUCCESS;
    }

    /** The same kind of Weave block as {@code have} (Relay, I/O or Tap) at tier {@code tier}. */
    static Block next(WeaveBlock have, int tier) {
        if (have instanceof WeaveTapBlock) return Weave.TAPS.get(tier).get();
        return (have.io ? Weave.IOS : Weave.RELAYS).get(tier).get();
    }

    /**
     * Swaps the crystal at {@code pos} for {@code next}, keeping everything. The old block entity goes first (so the block
     * change does not run its "broken" side effects, which unlink the other ends and drop old cards); the new block goes
     * in with the same state values (a Tap keeps its facing) and no neighbour updates, so its redstone outputs never read
     * 0 in between; then it takes the old state, tells its neighbours and recomputes its network at once.
     */
    static void upgrade(Level level, BlockPos pos, BlockState state, WeaveTile old, Block next) {
        CompoundTag data = old.takeForKit();
        level.removeBlockEntity(pos);
        level.setBlock(pos, copyState(state, next.defaultBlockState()), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof WeaveTile t) t.upgradedFrom(data);
    }

    /** {@code into} with every state value {@code from} has that {@code into}'s block has too. */
    private static BlockState copyState(BlockState from, BlockState into) {
        for (Property<?> p : from.getProperties()) if (into.hasProperty(p)) into = copy(from, into, p);
        return into;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState into, Property<T> p) {
        return into.setValue(p, from.getValue(p));
    }

    static Component tierName(int tier) {
        return Component.translatable("screen.draconicascension.weave.tier." + WeaveLogic.tier(tier));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable("tooltip.draconicascension.weave_kit", tierName(tier - 1), tierName(tier)).withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable("tooltip.draconicascension.weave_kit.keeps").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick("tooltip.draconicascension.weave_kit.use").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }
}
