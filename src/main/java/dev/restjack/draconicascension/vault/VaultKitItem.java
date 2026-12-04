package dev.restjack.draconicascension.vault;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Injector Upgrade Kits: the old block entity goes first (so nothing is dropped and the vault does not leave its
 * channel), the new tier's block goes in, and the new block entity takes the old one's settings and joins the channel,
 * which grows to the new tier. No item moves.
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
            p.sendOverlayMessage(Component.translatable("vault.draconicascension.msg.kit_tier", RiftVaults.tierName(tier - 1), RiftVaults.tierName(tier))
                    .withStyle(ChatFormatting.GOLD));
            return InteractionResult.FAIL;
        }
        if (old.key() == null || !VaultNetwork.mayUse(p, old.key())) {
            VaultNetwork.tell(p, "no_access");
            return InteractionResult.FAIL;
        }
        CompoundTag data = old.data(false);
        level.removeBlockEntity(pos);
        level.setBlock(pos, RiftVaults.BLOCKS.get(tier).get().defaultBlockState().setValue(VaultBlock.FACING, state.getValue(VaultBlock.FACING)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof VaultTile t) t.upgradedFrom(data);
        if (!p.getAbilities().instabuild) stack.shrink(1);
        level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
        p.sendOverlayMessage(Component.translatable("vault.draconicascension.msg.kit_done", RiftVaults.tierName(tier)).withStyle(ChatFormatting.LIGHT_PURPLE));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        tip.accept(Component.translatable("tooltip.draconicascension.rift_vault_kit", RiftVaults.tierName(tier - 1), RiftVaults.tierName(tier)).withStyle(ChatFormatting.GRAY));
        tip.accept(Component.translatable("tooltip.draconicascension.rift_vault_kit.keeps").withStyle(ChatFormatting.DARK_GRAY));
    }
}
