package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.Feedback;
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
 * Safe Edges, Clean Cut, Mob Guard, Lava to Power, Rift Output, Overclock; {@link QuarryModules.Kind}). It goes in by
 * using it on a Quarry Controller. The tooltip shows what it does, the lowest quarry tier, how many stack and its power
 * cost (the server's numbers).
 * <p>
 * Rift Output: sneak and use it on a Rift Vault to link it to the vault's channel (only a channel the player may use);
 * the quarry keeps the link while the module is in, and a linked one used on a quarry that already has Rift Output (or on
 * a Creative quarry, built in) passes on its channel only.
 */
public class QuarryModuleItem extends Item {
    public final QuarryModules.Kind kind;

    public QuarryModuleItem(Properties properties, QuarryModules.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    /** The Rift Output's link on an item: {id: the Vault channel, name: its name}, or null. */
    public static @Nullable CompoundTag link(ItemStack stack) {
        if (!(stack.getItem() instanceof QuarryModuleItem q) || q.kind != QuarryModules.Kind.RIFT_OUTPUT) return null;
        CustomData d = stack.get(Quarries.MODULE_LINK.get());
        if (d == null) return null;
        CompoundTag t = d.copyTag();
        return t.getStringOr("id", "").isEmpty() ? null : t;
    }

    public static void setLink(ItemStack stack, @Nullable CompoundTag link) {
        if (link == null || link.isEmpty()) stack.remove(Quarries.MODULE_LINK.get());
        else stack.set(Quarries.MODULE_LINK.get(), CustomData.of(link.copy()));
    }

    /** Rift Output: sneak and use on a Rift Vault links the item to its channel (the owner's rules as for the Laser Drill's link). */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (kind != QuarryModules.Kind.RIFT_OUTPUT || ctx.getPlayer() == null || !ctx.getPlayer().isShiftKeyDown()) return InteractionResult.PASS;
        if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof VaultTile v)) return InteractionResult.PASS;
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
        setLink(ctx.getItemInHand(), t);
        Feedback.bar(p, Feedback.Kind.DONE, k + "linked", t.getStringOr("name", ""));
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.quarry_module.";
        QuarryModules.Effects e = QuarryConfig.moduleEffects();
        Object[] args = switch (kind) {
            case SPEED -> new Object[]{e.speedPercent()};
            case EFFICIENCY -> new Object[]{e.efficiencySlowPercent()};
            case LAVA_POWER -> new Object[]{dev.restjack.draconicascension.ui.NumberFormat.op(e.lavaOP())};
            default -> new Object[0];
        };
        tips.add(Component.translatable(k + kind.key, args).withStyle(ChatFormatting.GRAY));
        Component tierName = Component.translatable("tooltip.draconicascension.quarry.tier." + QuarryMath.TIER_NAMES[kind.minTier]);
        tips.add(Component.translatable(kind == QuarryModules.Kind.OVERCLOCK ? k + "tier.only" : k + "tier", tierName).withStyle(ChatFormatting.DARK_GRAY));
        if (kind.stacks()) tips.detail(Component.translatable(k + "stacks", kind.stackLimit(QuarryMath.DRAKE), kind.stackLimit(QuarryMath.WYVERN),
                kind.stackLimit(QuarryMath.DRACONIC), kind.stackLimit(QuarryMath.CHAOTIC)).withStyle(ChatFormatting.DARK_GRAY));
        int pct = QuarryModules.percent(QuarryConfig.moduleCosts(), kind, 1);
        tips.detail(Component.translatable(pct < 0 ? k + "cost.less" : k + "cost", Math.abs(pct)).withStyle(ChatFormatting.GOLD));
        if (kind == QuarryModules.Kind.OVERCLOCK && !e.allowOverclock()) tips.add(Component.translatable(k + "overclock.off").withStyle(ChatFormatting.RED));
        if (kind == QuarryModules.Kind.RIFT_OUTPUT) {
            CompoundTag l = link(stack);
            tips.add((l == null ? Component.translatable(k + "rift_output.none") : Component.translatable(k + "rift_output.linked", l.getStringOr("name", "")))
                    .withStyle(ChatFormatting.AQUA));
            tips.detail(Component.translatable(k + "rift_output.how").withStyle(ChatFormatting.DARK_GRAY));
        }
        tips.detail(Component.translatable(k + "where").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
