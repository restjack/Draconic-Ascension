package dev.restjack.draconicascension.rift;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.brandon3055.draconicevolution.api.energy.ICrystalBinder;
import com.brandon3055.draconicevolution.handlers.BinderHandler;
import com.brandon3055.draconicevolution.init.ItemData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.UUID;
import java.util.function.Consumer;

/** Rift items: block items that keep settings through Fusion (#20), the Dimensional upgrade (#14), Keys (#31), the binder (#39). */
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

    /** Right-click a Wyvern / Draconic crystal or a Gate to let it cross dimensions (higher fee). */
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
            p.sendOverlayMessage(Component.translatable("msg.draconicascension.rift." + k).withStyle(k.equals("upgrade_done") ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            tip.accept(Component.translatable("tooltip.draconicascension.rift.upgrade").withStyle(ChatFormatting.GRAY));
            tip.accept(Component.translatable("tooltip.draconicascension.rift.upgrade2", RiftLogic.pct(RiftConfig.get().upgradeFeeMult())).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** A blank Keystone: issued as a Key from a channel's page. */
    public static final class Keystone extends Item {
        public Keystone(Properties p) {
            super(p);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            tip.accept(Component.translatable("tooltip.draconicascension.rift.keystone").withStyle(ChatFormatting.GRAY));
        }
    }

    /** A Key: right-click to join its public channel. Carries the channel's hidden key code; revoked keys stop working. */
    public static final class Key extends Item {
        public Key(Properties p) {
            super(p);
        }

        public static ItemStack make(RiftChannel ch) {
            ItemStack s = new ItemStack(RiftContent.KEY.get());
            var t = new net.minecraft.nbt.CompoundTag();
            t.putString("ch", ch.id.toString());
            t.putLong("code", ch.keyCode);
            t.putString("name", ch.name);
            s.set(RiftContent.KEY_DATA.get(), CustomData.of(t));
            return s;
        }

        /** True if this key opens that channel now. */
        public static boolean opens(ItemStack s, RiftChannel ch) {
            CustomData d = s.get(RiftContent.KEY_DATA.get());
            if (d == null || ch == null) return false;
            var t = d.copyTag();
            return ch.id.toString().equals(t.getStringOr("ch", "")) && t.getLongOr("code", 0) == ch.keyCode;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer p) || !(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
            ItemStack s = player.getItemInHand(hand);
            CustomData d = s.get(RiftContent.KEY_DATA.get());
            RiftChannel ch = d == null ? null : RiftEngine.INSTANCE.channel(RiftChannel.uuid(d.copyTag().getStringOr("ch", "")));
            String k;
            if (ch == null) k = "key_gone";
            else if (!opens(s, ch)) k = "key_revoked";
            else if (ch.visibility != RiftLogic.VIS_PUBLIC) k = "key_not_public";
            else if (RiftEngine.INSTANCE.role(ch, p.getUUID()).send) k = "key_member";
            else {
                ch.keyJoined.add(p.getUUID());
                ch.names.put(p.getUUID(), p.getGameProfile().name());
                RiftEngine.INSTANCE.log(ch, p.getGameProfile().name(), "key_join");
                k = "key_joined";
            }
            p.sendSystemMessage(Component.translatable("msg.draconicascension.rift." + k, ch == null ? "" : ch.name)
                    .withStyle(k.equals("key_joined") ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return true;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            CustomData d = stack.get(RiftContent.KEY_DATA.get());
            tip.accept(Component.translatable("tooltip.draconicascension.rift.key", d == null ? "?" : d.copyTag().getStringOr("name", "?")).withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.accept(Component.translatable("tooltip.draconicascension.rift.key2").withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * Rift Binder (#39): a Crystal Binder (Draconic handles linking, it implements ICrystalBinder) that also opens the
     * network page of the Rift crystal it is bound to, from anywhere. Shift + right-click air clears it, like the binder.
     */
    public static final class Binder extends Item implements ICrystalBinder {
        public Binder(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (player.isShiftKeyDown()) {
                BinderHandler.clearBinder(player, s);
                return InteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer p) {
                var pos = s.get(ItemData.BINDER_POS.get());
                UUID ch = pos == null ? null : RiftUi.channelAt(pos.dimension().identifier().toString(), pos.pos().asLong());
                if (ch == null) p.sendOverlayMessage(Component.translatable("msg.draconicascension.rift.binder_unbound").withStyle(ChatFormatting.GOLD));
                else RiftNet.openRemote(p, ch);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
            tip.accept(Component.translatable("tooltip.draconicascension.rift.binder").withStyle(ChatFormatting.GRAY));
            tip.accept(Component.translatable("tooltip.draconicascension.rift.binder2").withStyle(ChatFormatting.DARK_GRAY));
            var pos = stack.get(ItemData.BINDER_POS.get());
            if (pos != null) tip.accept(Component.literal(pos.dimension().identifier().getPath() + " " + pos.pos().toShortString()).withStyle(ChatFormatting.DARK_PURPLE));
        }
    }
}
