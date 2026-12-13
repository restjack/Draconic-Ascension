package dev.restjack.draconicascension.shield;

import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * The Shield Gauntlet (#500): an area shield, Wyvern to Chaotic. Worn in a Curios hands slot (through Brandon's Core's
 * equipment manager, no Curios dependency) or held in the off hand, it keeps hostile mobs out of a sphere around the
 * wearer and stops projectiles and thrown items at its edge, for energy from the gauntlet: a small standby drain, and a
 * much bigger one for a few seconds after something lands ({@link ShieldService}). The charge is {@link ShieldEnergy}:
 * receive only, so Rift Chargers and any charger fill it. Fusion to the next tier keeps the charge.
 */
public class ShieldGauntletItem extends Item implements IFusionDataTransfer {
    public final int tier;

    public ShieldGauntletItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    // ------------------------------------------------------------------ charge bar

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        long cap = ShieldEnergy.capacity(stack);
        return cap <= 0 ? 0 : (int) Math.round(13.0 * ShieldEnergy.stored(stack) / cap);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        long cap = ShieldEnergy.capacity(stack);
        float f = cap <= 0 ? 0 : (float) ShieldEnergy.stored(stack) / cap;
        return Mth.hsvToRgb(0.5F + 0.1F * f, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ tooltip

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.shield_gauntlet.";
        ShieldMath.Tuning u = ShieldConfig.tuning();
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(k + "charge", NumberFormat.full(ShieldEnergy.stored(stack)), NumberFormat.full(ShieldEnergy.capacity(stack)))
                .withStyle(ChatFormatting.AQUA));
        Integer mode = stack.get(ShieldGauntlets.MODE.get());
        String state = mode == null ? "unused" : ShieldMath.Mode.of(mode).name().toLowerCase(java.util.Locale.ROOT);
        tips.add(Component.translatable(k + "state", Component.translatable(k + "state." + state)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.add(Component.translatable(k + "radius", ShieldMath.radius(u, tier)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.detail(Component.translatable(k + "drain", NumberFormat.full(ShieldMath.drain(u, tier, ShieldMath.Mode.STANDBY)),
                NumberFormat.full(ShieldMath.drain(u, tier, ShieldMath.Mode.ACTIVE)), NumberFormat.seconds(u.activeTicks())).withStyle(ChatFormatting.GOLD));
        tips.detail(Component.translatable(k + "wear").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "charging").withStyle(ChatFormatting.DARK_GRAY));
        if (tier < ShieldMath.CHAOTIC) tips.detail(Component.translatable(k + "upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }

    // ------------------------------------------------------------------ fusion upgrade

    /** The next tier keeps the charge (capped to the new tier's capacity when read). */
    @Override
    public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
        Long op = inv.getCatalystStack().get(ShieldGauntlets.OP.get());
        if (op != null) result.set(ShieldGauntlets.OP.get(), op);
    }
}
