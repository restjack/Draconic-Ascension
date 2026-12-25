package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import java.util.function.Consumer;

/**
 * Bucket Card (#12): a held link to a Rift Tank channel. Sneak-use on a tank links it. Use on a fluid source picks it up
 * into the channel; sneak-use on a block face pours the picked fluid there; sneak-use in the air picks the next fluid.
 * Works within {@link #RANGE} blocks of the linked tank in its dimension, or anywhere while a tank on the channel holds a
 * Remote Range card. The player needs access to the channel, as at the tank. Used away from the channel's home dimension
 * it pays the other-dimension cost from the channel's power, as a tank there does for pipes (#678).
 */
public class BucketCard extends Item {
    public static final int RANGE = 64;

    public BucketCard(Properties properties) {
        super(properties);
    }

    private static CompoundTag data(ItemStack stack) {
        CustomData d = stack.get(Tanks.CARD_DATA.get());
        return d == null ? new CompoundTag() : d.copyTag();
    }

    public static boolean linked(ItemStack stack) {
        return !data(stack).getStringOr("key", "").isEmpty();
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        if (level.getBlockEntity(ctx.getClickedPos()) instanceof TankTile tank && player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp) link(sp, ctx.getItemInHand(), tank);
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp) pour(sp, ctx.getItemInHand(), ctx.getClickedPos(), ctx.getClickedFace());
            return InteractionResult.SUCCESS;
        }
        return use(level, player, ctx.getHand());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            pick(sp, stack);
            return InteractionResult.SUCCESS;
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
        if (!mayBucket(sp, stack, hit.getBlockPos(), hit.getDirection())) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_pickup");
            return InteractionResult.FAIL;
        }
        TankTile.CardAccess access = access(sp, stack);
        if (access == null) return InteractionResult.FAIL;
        long per = costPerMb(sp, access.channel());
        if (!TankLogic.affords(access.channel().op, per * 1000)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_power");
            return InteractionResult.FAIL;
        }
        var got = FluidUtil.tryPickupFluid(access.handler(), sp, level, hit.getBlockPos(), hit.getDirection());
        if (got.isEmpty()) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_pickup");
            return InteractionResult.FAIL;
        }
        pay(access.channel(), per * got.getAmount());
        Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.bucket_card.picked", got.getHoverName(), TankLogic.amount(got.getAmount(), TankLogic.UNIT_MB));
        return InteractionResult.SUCCESS;
    }

    private static void link(ServerPlayer sp, ItemStack stack, TankTile tank) {
        if (tank.channelKey() == null) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.not_linked");
            return;
        }
        if (!tank.mayUseChannel(sp)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.no_access");
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putString("key", tank.channelKey());
        t.putInt("tier", tank.tier());
        t.putString("dim", tank.getLevel().dimension().identifier().toString());
        t.putLong("pos", tank.getBlockPos().asLong());
        t.putString("name", tank.channelName());
        stack.set(Tanks.CARD_DATA.get(), CustomData.of(t));
        Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.bucket_card.linked", tank.channelName());
    }

    private static void pick(ServerPlayer sp, ItemStack stack) {
        TankTile.CardAccess access = access(sp, stack);
        if (access == null) return;
        CompoundTag t = data(stack);
        int n = access.channel().store.size();
        int next = Math.floorMod(t.getIntOr("slot", 0) + 1, Math.max(1, n));
        t.putInt("slot", next);
        var s = access.channel().store.slot(next);
        // #675: the card remembers the slot's fluid, so it follows it when Sort moves the slots
        if (s.raw == null && s.shown() != null) t.putString("f", BuiltInRegistries.FLUID.getKey(s.shown().getFluid()).toString());
        else t.remove("f");
        stack.set(Tanks.CARD_DATA.get(), CustomData.of(t));
        Component what = s.shown() == null ? Component.translatable("screen.draconicascension.rift_tank.empty") : s.shown().getFluidType().getDescription();
        Feedback.bar(sp, Feedback.Kind.ROW, "msg.draconicascension.bucket_card.slot", next + 1, what);
    }

    /**
     * The build checks a bucket makes: the player may change the block clicked ({@code pos}, not spawn protected or
     * past the world border) and may use an item on the block on {@code face} of it (not Adventure mode).
     */
    static boolean mayBucket(ServerPlayer sp, ItemStack stack, BlockPos pos, Direction face) {
        return sp.level().mayInteract(sp, pos) && sp.mayUseItemAt(pos.relative(face), face, stack);
    }

    private static void pour(ServerPlayer sp, ItemStack stack, BlockPos clicked, Direction face) {
        BlockPos at = clicked.relative(face);
        if (!mayBucket(sp, stack, clicked, face) || !sp.level().mayInteract(sp, at)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_place");
            return;
        }
        TankTile.CardAccess access = access(sp, stack);
        if (access == null) return;
        CompoundTag t = data(stack);
        var store = access.channel().store;
        int saved = t.getIntOr("slot", 0);
        String f = t.getStringOr("f", "");
        int slot = TankLogic.cardSlot(store, saved, f.isEmpty() ? null : r -> BuiltInRegistries.FLUID.getKey(r.getFluid()).toString().equals(f));
        if (slot != saved) {
            t.putInt("slot", slot);
            stack.set(Tanks.CARD_DATA.get(), CustomData.of(t));
        }
        if (slot >= store.size() || store.slot(slot).amount < 1000) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_fluid");
            return;
        }
        long cost = costPerMb(sp, access.channel()) * 1000;
        if (!TankLogic.affords(access.channel().op, cost)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_power");
            return;
        }
        var fluid = store.slot(slot).fluid;
        if (!FluidUtil.tryPlaceFluid(fluid, sp, sp.level(), at, false)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.no_place");
            return;
        }
        store.drain(slot, 1000, false);
        pay(access.channel(), cost);
        access.channel().changed();
        Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.bucket_card.poured", fluid.getFluidType().getDescription());
    }

    /** The linked channel, if the player may use it from here; else tells them why and returns null. */
    private static TankTile.CardAccess access(ServerPlayer sp, ItemStack stack) {
        CompoundTag t = data(stack);
        String key = t.getStringOr("key", "");
        if (key.isEmpty()) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.unlinked");
            return null;
        }
        var server = sp.level().getServer();
        TankChannels.Channel ch = TankChannels.get(server).find(key);
        if (ch == null) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.gone");
            return null;
        }
        if (!TankTile.mayUse(sp, key)) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.no_access");
            return null;
        }
        boolean anywhere = sp.level().getGameTime() - ch.rangeSeen < 100;
        BlockPos pos = BlockPos.of(t.getLongOr("pos", 0L));
        String dim = t.getStringOr("dim", "");
        // #675: "near" counts only while the linked tank is still on the channel (not moved away or re-coloured)
        boolean there = linkedTankThere(ch, dim, pos);
        boolean near = there && sp.level().dimension().identifier().toString().equals(dim)
                && sp.distanceToSqr(pos.getCenter()) <= (double) RANGE * RANGE;
        if (!anywhere && !there) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.moved");
            return null;
        }
        if (!anywhere && !near) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.bucket_card.too_far", RANGE);
            return null;
        }
        return new TankTile.CardAccess(ch, TankTile.channelHandler(ch, (ServerLevel) sp.level()));
    }

    /**
     * #678: OP per mB the card pays where the player is: the tier's other-dimension cost when the player is outside the
     * channel's home dimension and no Rift Nexus links the channel's key (for a Public key, the player's own link).
     */
    static long costPerMb(ServerPlayer sp, TankChannels.Channel ch) {
        TankLogic.Tuning u = TankConfig.tuning();
        String dim = sp.level().dimension().identifier().toString();
        if (!TankLogic.away(u.crosses(ch.tier), ch.home, dim, false)) return 0;
        boolean nexus = dev.restjack.draconicascension.nexus.NexusLinks.coversKey(sp.level().getServer(), ch.vaultKey(), sp.getUUID());
        return TankLogic.crossCost(u, ch.tier, 1, !nexus);
    }

    private static void pay(TankChannels.Channel ch, long cost) {
        if (cost <= 0) return;
        ch.op = Math.max(0, ch.op - cost);
        ch.changed();
    }

    /** #675: is the tank the card was linked to still on {@code ch} at its saved place? */
    static boolean linkedTankThere(TankChannels.Channel ch, String dim, BlockPos pos) {
        return ch.members.contains(dim + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable("tooltip.draconicascension.bucket_card.what").withStyle(ChatFormatting.GRAY));
        CompoundTag t = data(stack);
        if (t.getStringOr("key", "").isEmpty()) tips.add(Component.translatable("tooltip.draconicascension.bucket_card.unlinked").withStyle(ChatFormatting.GOLD));
        else {
            tips.add(Component.translatable("tooltip.draconicascension.bucket_card.linked", t.getStringOr("name", "")).withStyle(ChatFormatting.AQUA));
            tips.add(Component.translatable("tooltip.draconicascension.bucket_card.slot", t.getIntOr("slot", 0) + 1).withStyle(ChatFormatting.AQUA));
        }
        tips.detail(Component.translatable("tooltip.draconicascension.bucket_card.keys").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
