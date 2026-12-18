package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * #511 part 4b: a Crystal Quarry module that only fits the quarry (Speed, Efficiency, Ore Scanner, Extra Head, Auto-Smelt,
 * Clean Cut, Mob Guard, Lava to Power, Rift Output; {@link QuarryModules.Kind}). It goes in by using it on a Quarry
 * Controller. The tooltip shows what it does, the lowest quarry tier, how many stack and its power cost (the server's
 * numbers). #530: Safe Edges and Overclock are retired ({@link QuarryModules.Kind#retired}): the items stay so old
 * worlds keep them, with no recipe, and their tooltip says why they are no longer used.
 * <p>
 * Rift Output: sneak and use it on a Rift Vault to link it to the vault's channel (only a channel the player may use);
 * the quarry keeps the link while the module is in, and a linked one used on a quarry that already has Rift Output (or on
 * a Creative quarry, built in) passes on its channel only. #576: sneak and use it on a Rift Tank links that tank's
 * channel too, for liquid sources (Liquid Void, Drain only); one module carries both links.
 */
public class QuarryModuleItem extends Item {
    public final QuarryModules.Kind kind;

    public QuarryModuleItem(Properties properties, QuarryModules.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    /**
     * The Rift Output's link on an item: {id: the Vault channel, name: its name} and (#576) {tank: the Rift Tank
     * channel's key, tank_name: its name}, either or both; null when it has neither.
     */
    public static @Nullable CompoundTag link(ItemStack stack) {
        if (!(stack.getItem() instanceof QuarryModuleItem q) || q.kind != QuarryModules.Kind.RIFT_OUTPUT) return null;
        CustomData d = stack.get(Quarries.MODULE_LINK.get());
        if (d == null) return null;
        CompoundTag t = d.copyTag();
        return t.getStringOr("id", "").isEmpty() && t.getStringOr("tank", "").isEmpty() ? null : t;
    }

    /** #576: {@code old} with {@code add}'s Vault link and Rift Tank link put over it (each only when {@code add} has it). */
    public static CompoundTag merge(@Nullable CompoundTag old, CompoundTag add) {
        CompoundTag m = old == null ? new CompoundTag() : old.copy();
        if (!add.getStringOr("id", "").isEmpty()) {
            m.putString("id", add.getStringOr("id", ""));
            m.putString("name", add.getStringOr("name", ""));
        }
        if (!add.getStringOr("tank", "").isEmpty()) {
            m.putString("tank", add.getStringOr("tank", ""));
            m.putString("tank_name", add.getStringOr("tank_name", ""));
        }
        return m;
    }

    /** #576: what a link names, for a message: the Vault channel's name, else the Rift Tank channel's. */
    public static String linkName(CompoundTag link) {
        String n = link.getStringOr("name", "");
        return n.isEmpty() ? link.getStringOr("tank_name", "") : n;
    }

    public static void setLink(ItemStack stack, @Nullable CompoundTag link) {
        if (link == null || link.isEmpty()) stack.remove(Quarries.MODULE_LINK.get());
        else stack.set(Quarries.MODULE_LINK.get(), CustomData.of(link.copy()));
    }

    /** Rift Output: sneak and use on a Rift Vault links the item to its channel (the owner's rules as for the Laser Drill's link). */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (kind != QuarryModules.Kind.RIFT_OUTPUT || ctx.getPlayer() == null || !ctx.getPlayer().isShiftKeyDown()) return InteractionResult.PASS;
        var be = ctx.getLevel().getBlockEntity(ctx.getClickedPos());
        if (be instanceof dev.restjack.draconicascension.tank.TankTile tank) return linkTank(ctx, tank);
        if (!(be instanceof VaultTile v)) return InteractionResult.PASS;
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        String k = "msg.draconicascension.quarry.module.rift_link.";
        if (v.channelId() == null || v.key() == null || !VaultNetwork.mayUse(p, v.key())) {
            Feedback.bar(p, Feedback.Kind.FAIL, k + "not_allowed");
            return InteractionResult.CONSUME;
        }
        var ch = VaultNetwork.indexOf(p.level().getServer()).channel(v.channelId());
        CompoundTag t = new CompoundTag();
        t.putString("id", v.channelId().toString());
        t.putString("name", ch == null ? "" : ch.name);
        setLink(ctx.getItemInHand(), merge(link(ctx.getItemInHand()), t)); // #576: a Rift Tank link stays
        Feedback.bar(p, Feedback.Kind.DONE, k + "linked", t.getStringOr("name", ""));
        return InteractionResult.CONSUME;
    }

    /** #576: sneak and use on a Rift Tank links its channel for liquids (a channel the player may use; the Vault link stays). */
    private static InteractionResult linkTank(UseOnContext ctx, dev.restjack.draconicascension.tank.TankTile tank) {
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        String k = "msg.draconicascension.quarry.module.rift_link.";
        String key = tank.channelKey();
        if (key == null || !tank.mayUseChannel(p)) {
            Feedback.bar(p, Feedback.Kind.FAIL, k + "tank_not_allowed");
            return InteractionResult.CONSUME;
        }
        CompoundTag t = new CompoundTag();
        t.putString("tank", key);
        t.putString("tank_name", tank.channelName());
        setLink(ctx.getItemInHand(), merge(link(ctx.getItemInHand()), t));
        Feedback.bar(p, Feedback.Kind.DONE, k + "tank_linked", tank.channelName());
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.quarry_module.";
        if (kind.retired()) { // #530
            tips.add(Component.translatable(k + "retired." + kind.key).withStyle(ChatFormatting.RED));
            tips.detail(Component.translatable(k + "retired").withStyle(ChatFormatting.GRAY));
            tips.into(tip);
            return;
        }
        QuarryModules.Effects e = QuarryConfig.moduleEffects();
        tips.add(Component.translatable(k + kind.key, QuarryModuleGuide.tooltipArgs(kind, e)).withStyle(ChatFormatting.GRAY));
        Component tierName = Component.translatable("tooltip.draconicascension.quarry.tier." + QuarryMath.TIER_NAMES[kind.minTier]);
        tips.add(Component.translatable(k + "tier", tierName).withStyle(ChatFormatting.DARK_GRAY));
        if (kind.stacks()) tips.detail(Component.translatable(k + "stacks", kind.stackLimit(QuarryMath.DRAKE), kind.stackLimit(QuarryMath.WYVERN),
                kind.stackLimit(QuarryMath.DRACONIC), kind.stackLimit(QuarryMath.CHAOTIC)).withStyle(ChatFormatting.DARK_GRAY));
        int pct = QuarryModules.percent(QuarryConfig.moduleCosts(), kind, 1);
        tips.detail(Component.translatable(pct < 0 ? k + "cost.less" : k + "cost", Math.abs(pct)).withStyle(ChatFormatting.GOLD));
        if (kind == QuarryModules.Kind.RIFT_OUTPUT) {
            CompoundTag l = link(stack);
            boolean items = l != null && !l.getStringOr("id", "").isEmpty(), liquids = l != null && !l.getStringOr("tank", "").isEmpty();
            tips.add((items ? Component.translatable(k + "rift_output.linked", l.getStringOr("name", "")) : Component.translatable(k + "rift_output.none"))
                    .withStyle(ChatFormatting.AQUA));
            tips.add((liquids ? Component.translatable(k + "rift_output.tank.linked", l.getStringOr("tank_name", "")) // #576
                    : Component.translatable(k + "rift_output.tank.none")).withStyle(ChatFormatting.AQUA));
            tips.detail(Component.translatable(k + "rift_output.how").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (kind == QuarryModules.Kind.XP_COLLECTOR) // #581: the tank sizes, or that the server has XP off
            tips.detail((QuarryXp.enabled() ? Component.translatable(k + "xp_collector.tanks", NumberFormat.full(QuarryXp.tank(QuarryMath.DRAKE)),
                    NumberFormat.full(QuarryXp.tank(QuarryMath.WYVERN)), NumberFormat.full(QuarryXp.tank(QuarryMath.DRACONIC)),
                    NumberFormat.full(QuarryXp.tank(QuarryMath.CHAOTIC))) : Component.translatable(k + "xp_collector.off"))
                    .withStyle(QuarryXp.enabled() ? ChatFormatting.GREEN : ChatFormatting.RED));
        tips.detail(Component.translatable(k + "where").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
