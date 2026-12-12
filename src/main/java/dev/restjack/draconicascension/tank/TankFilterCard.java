package dev.restjack.draconicascension.tank;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Fluid Filter Card (#13): in a Rift Tank's card slot, it decides which fluids pipes and the Push / Pull card may put in.
 * Allow: only the listed fluids; Block: all but them. An entry is a fluid id, a {@code #tag} or an {@code @mod}. The list
 * and mode live on the card, so moving the card keeps them.
 */
public class TankFilterCard extends Item {
    public static final int MAX = 12;

    public TankFilterCard(Properties properties) {
        super(properties);
    }

    private static CompoundTag data(ItemStack stack) {
        CustomData d = stack.get(Tanks.CARD_DATA.get());
        return d == null ? new CompoundTag() : d.copyTag();
    }

    private static void put(ItemStack stack, CompoundTag t) {
        stack.set(Tanks.CARD_DATA.get(), CustomData.of(t));
    }

    public static boolean allowList(ItemStack stack) {
        return data(stack).getBooleanOr("allow", true);
    }

    public static List<String> entries(ItemStack stack) {
        List<String> out = new ArrayList<>();
        for (Tag e : data(stack).getList("list").orElseGet(ListTag::new)) e.asString().ifPresent(out::add);
        return out;
    }

    public static void flip(ItemStack stack) {
        CompoundTag t = data(stack);
        t.putBoolean("allow", !t.getBooleanOr("allow", true));
        put(stack, t);
    }

    /** Adds {@code entry} (false: already there or full). */
    public static boolean add(ItemStack stack, String entry) {
        List<String> l = entries(stack);
        if (entry == null || entry.isBlank() || l.contains(entry) || l.size() >= MAX) return false;
        l.add(entry);
        write(stack, l);
        return true;
    }

    public static boolean remove(ItemStack stack, int i) {
        List<String> l = entries(stack);
        if (i < 0 || i >= l.size()) return false;
        l.remove(i);
        write(stack, l);
        return true;
    }

    private static void write(ItemStack stack, List<String> l) {
        CompoundTag t = data(stack);
        ListTag list = new ListTag();
        for (String s : l) list.add(StringTag.valueOf(s));
        t.put("list", list);
        put(stack, t);
    }

    /** Does {@code entry} name this fluid (id, #tag or @mod)? */
    public static boolean matches(String entry, FluidResource r) {
        if (r.isEmpty()) return false;
        var holder = r.getFluid().builtInRegistryHolder();
        Identifier id = BuiltInRegistries.FLUID.getKey(r.getFluid());
        if (entry.startsWith("#")) {
            Identifier tag = Identifier.tryParse(entry.substring(1));
            return tag != null && holder.is(TagKey.create(Registries.FLUID, tag));
        }
        if (entry.startsWith("@")) return id.getNamespace().equals(entry.substring(1));
        return id.toString().equals(entry);
    }

    /** May this card let {@code r} in? */
    public static boolean allows(ItemStack stack, FluidResource r) {
        boolean listed = false;
        for (String e : entries(stack)) if (matches(e, r)) {
            listed = true;
            break;
        }
        return allowList(stack) == listed;
    }

    /** "Water", "#c:lava", "@mekanism" for lists and tooltips. */
    public static Component describe(String entry) {
        if (entry.startsWith("#") || entry.startsWith("@")) return Component.literal(entry);
        Identifier id = Identifier.tryParse(entry);
        var f = id == null ? null : BuiltInRegistries.FLUID.getOptional(id).orElse(null);
        if (f == null) return Component.literal(entry);
        return f.getFluidType().getDescription();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable("tooltip.draconicascension.fluid_filter_card.what").withStyle(ChatFormatting.GRAY));
        List<String> l = entries(stack);
        tips.add(Component.translatable(allowList(stack) ? "tooltip.draconicascension.fluid_filter_card.allow"
                : "tooltip.draconicascension.fluid_filter_card.block", l.size()).withStyle(ChatFormatting.GOLD));
        for (String e : l) tips.detail(Component.literal("- ").append(describe(e)).withStyle(ChatFormatting.AQUA));
        tips.into(tip);
    }
}
