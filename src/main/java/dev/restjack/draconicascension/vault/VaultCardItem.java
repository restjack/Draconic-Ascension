package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A Rift Vault upgrade card (job 19, run 2g): Drake / Wyvern / Draconic / Chaotic Stack, Void, Compacting, Push / Pull.
 * Cards go into a channel's card slots on the vault's settings page ({@code Settings > Upgrade cards}). A card's setup
 * (the Void card's list and mode, the Push / Pull card's options) is saved on the card item ({@code rift_vault_card}),
 * so taking it out keeps it.
 */
public class VaultCardItem extends Item {
    public final VaultCards.Card card;

    public VaultCardItem(Properties properties, VaultCards.Card card) {
        super(properties);
        this.card = card;
    }

    /** The card an item stack is, or null when it isn't one. */
    public static @Nullable VaultCards.Card card(ItemStack stack) {
        return stack != null && stack.getItem() instanceof VaultCardItem c ? c.card : null;
    }

    private static CompoundTag data(ItemStack stack) {
        CustomData d = stack.get(RiftVaults.CARD_DATA.get());
        return d == null ? new CompoundTag() : d.copyTag();
    }

    private static ItemStack with(ItemStack stack, CompoundTag t) {
        ItemStack out = stack.copy();
        if (t.isEmpty()) out.remove(RiftVaults.CARD_DATA.get());
        else out.set(RiftVaults.CARD_DATA.get(), CustomData.of(t));
        return out;
    }

    // ------------------------------------------------------------------ Void card

    public static VaultVoid.Setup voidSetup(ItemStack stack) {
        CompoundTag t = data(stack);
        if (!t.contains("void_mode")) return VaultVoid.Setup.DEFAULT;
        List<String> items = new ArrayList<>(), chips = new ArrayList<>();
        for (Tag e : t.getList("void_items").orElseGet(ListTag::new)) e.asString().ifPresent(items::add);
        for (Tag e : t.getList("void_chips").orElseGet(ListTag::new)) e.asString().ifPresent(chips::add);
        return new VaultVoid.Setup(t.getIntOr("void_mode", VaultVoid.ALWAYS), items, chips, t.getBooleanOr("void_unstackable", false),
                t.getBooleanOr("void_damaged", false), t.getBooleanOr("void_keep_enchanted", true));
    }

    public static ItemStack withVoid(ItemStack stack, VaultVoid.Setup s) {
        CompoundTag t = data(stack);
        t.putInt("void_mode", s.mode());
        ListTag items = new ListTag();
        for (String id : s.items()) items.add(StringTag.valueOf(id));
        t.put("void_items", items);
        ListTag chips = new ListTag();
        for (String c : s.chips()) chips.add(StringTag.valueOf(c));
        t.put("void_chips", chips);
        t.putBoolean("void_unstackable", s.unstackable());
        t.putBoolean("void_damaged", s.damaged());
        t.putBoolean("void_keep_enchanted", s.keepEnchanted());
        return with(stack, t);
    }

    // ------------------------------------------------------------------ Push / Pull card

    public static VaultPushPull.Setup pushSetup(ItemStack stack) {
        CompoundTag t = data(stack);
        if (!t.contains("pp_power")) return VaultPushPull.Setup.DEFAULT;
        return new VaultPushPull.Setup(t.getBooleanOr("pp_every", false), t.getStringOr("pp_here", ""), t.getIntOr("pp_power", VaultPushPull.RIFT),
                VaultTile.uuid(t.getStringOr("pp_channel", "")));
    }

    public static ItemStack withPush(ItemStack stack, VaultPushPull.Setup s) {
        CompoundTag t = data(stack);
        t.putBoolean("pp_every", s.everyVault());
        t.putString("pp_here", s.here());
        t.putInt("pp_power", s.power());
        if (s.channel() != null) t.putString("pp_channel", s.channel().toString());
        else t.remove("pp_channel");
        return with(stack, t);
    }

    // ------------------------------------------------------------------ tooltip

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.vault_card.";
        if (card.isStack()) {
            int mult = VaultConfig.tuning().stackCard(card.tier());
            tips.add(Component.translatable(k + "stack", NumberFormat.full(mult), NumberFormat.full(64L * mult)).withStyle(ChatFormatting.GRAY));
            tips.detail(Component.translatable(k + "stack.tier", RiftVaults.tierName(card.tier())).withStyle(ChatFormatting.DARK_GRAY));
            tips.detail(Component.translatable(k + "stack.one").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tips.add(Component.translatable(k + card.kind().id()).withStyle(ChatFormatting.GRAY));
            if (card.kind() == VaultCards.Kind.VOID) {
                VaultVoid.Setup s = voidSetup(stack);
                tips.add(Component.translatable(k + "void.mode", Component.translatable(k + "void." + VaultVoid.MODE_NAMES[s.mode()]),
                        s.items().size() + s.chips().size()).withStyle(ChatFormatting.DARK_AQUA));
            } else if (card.kind() == VaultCards.Kind.PUSH_PULL) {
                VaultPushPull.Setup s = pushSetup(stack);
                tips.add(Component.translatable(k + "push_pull.setup", Component.translatable(k + (s.everyVault() ? "push_pull.every" : "push_pull.here")),
                        Component.translatable(k + "push_pull.power." + VaultPushPull.POWER_NAMES[s.power()])).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        tips.detail(Component.translatable(k + "where").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
