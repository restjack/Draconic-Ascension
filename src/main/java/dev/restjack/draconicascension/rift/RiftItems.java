package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/** Rift items: block items that keep settings through Fusion (#20) and the Dimensional upgrade (#14). */
public final class RiftItems {
    private RiftItems() {}

    /** Crystal / device item; the fusion upgrade (lower tier as catalyst) copies the settings onto the result. */
    public static final class BlockItem extends ItemBlockBCore implements IFusionDataTransfer {
        public BlockItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(RiftContent.SETTINGS.get());
            if (d != null) result.set(RiftContent.SETTINGS.get(), d);
        }
    }

    /**
     * #128: an old Creative Rift Void Crystal item (id kept, hidden). It places a Creative Rift Crystal in Void mode; the
     * settings it carries (intake limit, sides, channel, ...) load on top, as on any crystal item. It does not take
     * over the Creative Rift Crystal's own item ({@link #registerBlocks}), so pick-block and drops stay that item.
     */
    public static final class OldVoidItem extends ItemBlockBCore {
        public OldVoidItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void registerBlocks(java.util.Map<Block, Item> map, Item item) {}

        /** Runs after the block is placed and before the item's saved settings are applied. */
        @Override
        protected boolean updateCustomBlockEntityTag(net.minecraft.core.BlockPos pos, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable Player player,
                                                     ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RiftCrystalTile t) t.setVoidMode(true);
            return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        }
    }

    /** Right-click a Drake, Wyvern or Draconic crystal to let it cross dimensions (higher fee). */
    public static final class Upgrade extends Item {
        public Upgrade(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof RiftCrystalTile t)) return InteractionResult.PASS;
            if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            String k;
            if (RiftConfig.get().crossDim()[t.tier()]) k = "upgrade_needless";
            else if (t.upgrade()) k = "upgrade_already";
            else if (!RiftUi.canEdit(t, p)) k = "no_edit";
            else {
                t.setUpgrade(true);
                if (!p.isCreative()) ctx.getItemInHand().shrink(1);
                k = "upgrade_done";
            }
            Feedback.bar(p, k.equals("upgrade_done") ? Feedback.Kind.DONE : k.equals("no_edit") ? Feedback.Kind.FAIL : Feedback.Kind.NOTICE, "msg.draconicascension.rift." + k);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
            tips.add(Component.translatable("tooltip.draconicascension.rift.upgrade").withStyle(ChatFormatting.GRAY));
            tips.detail(Component.translatable("tooltip.draconicascension.rift.upgrade2", RiftLogic.pct(RiftConfig.get().upgradeFeeMult())).withStyle(ChatFormatting.DARK_GRAY));
            KeyHints.of().rightClick("tooltip.draconicascension.rift.upgrade.use").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            tips.into(tip);
        }
    }
}
