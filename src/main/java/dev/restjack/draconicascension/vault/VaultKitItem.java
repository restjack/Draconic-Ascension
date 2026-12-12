package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/**
 * Rift Vault Upgrade Kit (job 19): right-click a placed vault of the tier below to raise it in place. Same flow as the
 * Injector Upgrade Kits: the old block entity goes first (so nothing is dropped), the new tier's block goes in and takes
 * the old one's settings. Run 2g: each tier is its own channel, so the vault joins the same colours on the new tier and
 * the channel's items and cards move up with it, after a confirm when there is anything to move
 * ({@link VaultNetwork#requestUpgrade}); if they don't fit, nothing happens. A double vault upgrades both halves and
 * costs 2 kits, one per half (the owner, 2026-12-05).
 */
public class VaultKitItem extends Item {
    private final int tier;

    public VaultKitItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    public int tier() {
        return tier;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof VaultBlock have) || !(level.getBlockEntity(pos) instanceof VaultTile old)) return InteractionResult.PASS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (have.tier != tier - 1) {
            Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.msg.kit_tier", RiftVaults.tierName(tier - 1), RiftVaults.tierName(tier));
            return InteractionResult.FAIL;
        }
        if (old.key() == null || old.channelId() == null || !VaultNetwork.mayUse(p, old.key())) {
            VaultNetwork.tell(p, "no_access");
            return InteractionResult.FAIL;
        }
        int kits = old.partner() != null ? 2 : 1;
        if (!p.getAbilities().instabuild && stack.getCount() < kits) {
            Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.msg.kit_double", kits);
            return InteractionResult.FAIL;
        }
        VaultData.Channel low = VaultNetwork.index(p.level().getServer()).channel(old.channelId());
        if (low == null) {
            VaultNetwork.tell(p, "broken");
            return InteractionResult.FAIL;
        }
        VaultNetwork.requestUpgrade(p, old, low, old.key().withTier(tier), true, ctx.getHand(), kits);
        return InteractionResult.SUCCESS;
    }

    /**
     * Replaces the vault (and its double partner) with the next tier's block, using {@code kits} kits from the player's
     * hand. Checked again here: the kits are still in hand. Returns false (and tells the player) when it can't.
     */
    static boolean upgrade(ServerPlayer p, VaultTile tile, InteractionHand hand, int kits) {
        ItemStack stack = p.getItemInHand(hand);
        Level level = tile.getLevel();
        if (level == null || !(stack.getItem() instanceof VaultKitItem kit) || kit.tier != tile.tier() + 1
                || !p.getAbilities().instabuild && stack.getCount() < kits) {
            VaultNetwork.tell(p, "kit_gone");
            return false;
        }
        VaultTile partner = tile.partner();
        if (kits < (partner != null ? 2 : 1)) {
            VaultNetwork.tell(p, "changed_meanwhile");
            return false;
        }
        replace(level, tile, kit.tier);
        if (partner != null) replace(level, partner, kit.tier);
        if (!p.getAbilities().instabuild) stack.shrink(kits);
        Feedback.bar(p, Feedback.Kind.DONE, "vault.draconicascension.msg.kit_done", RiftVaults.tierName(kit.tier));
        return true;
    }

    private static void replace(Level level, VaultTile old, int newTier) {
        BlockPos pos = old.getBlockPos();
        BlockState state = old.getBlockState();
        CompoundTag data = old.data(false);
        long energy = old.energy.getOPStored();
        old.detachForUpgrade(); // it leaves the lower tier's channel: the new block joins the higher one
        level.removeBlockEntity(pos);
        level.setBlock(pos, RiftVaults.BLOCKS.get(newTier).get().defaultBlockState().setValue(VaultBlock.FACING, state.getValue(VaultBlock.FACING))
                .setValue(VaultBlock.TYPE, state.getValue(VaultBlock.TYPE)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof VaultTile t) {
            t.upgradedFrom(data);
            t.energy.modifyEnergyStored(Math.min(energy, t.energy.getMaxOPStored()));
            t.lookEvent(VaultTile.EV_BURST); // the lid bursts open on every client nearby, with its sounds (VaultEffects.burst)
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable("tooltip.draconicascension.rift_vault_kit", RiftVaults.tierName(tier - 1), RiftVaults.tierName(tier)).withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable("tooltip.draconicascension.rift_vault_kit.keeps").withStyle(ChatFormatting.DARK_GRAY));
        tips.detail(Component.translatable("tooltip.draconicascension.rift_vault_kit.double").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick("tooltip.draconicascension.rift_vault_kit.use").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }
}
