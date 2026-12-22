package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ui.ShiftTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * The Dormant Crystal Core and the Crystal Seed (#613 part 3): a dead Crystal Companion, and the same companion after
 * the water and glowstone ritual. Both hold all its data ({@link CompanionData}). Dropped, they never despawn, can't be
 * burnt, blown up or hurt (they float up out of lava like Netherite), and come back to their owner from the void
 * ({@link CompanionLoop#guard}). A core in water next to glowstone dust becomes a seed ({@link CompanionLoop#ritual});
 * a seed goes in a Companion Charger.
 */
public class CompanionCoreItem extends Item {
    /** {@link CompanionLoop#CORE} or {@link CompanionLoop#SEED}. */
    public final String kind;

    public CompanionCoreItem(Properties properties, String kind) {
        super(properties);
        this.kind = kind;
    }

    public boolean isSeed() {
        return CompanionLoop.SEED.equals(kind);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (CompanionLoop.guard(entity, kind)) return true;
        if (!isSeed()) CompanionLoop.ritual(entity);
        return false;
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return false; // not by fire, lava, cactus or explosions
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.crystal_companion.";
        CompanionData data = stack.get(Companions.DATA.get());
        var tips = new ShiftTooltip();
        tips.add(Component.translatable(isSeed() ? "tooltip.draconicascension.companion_seed.use" : "tooltip.draconicascension.companion_core.use").withStyle(ChatFormatting.AQUA));
        if (data != null) {
            if (!data.name().isEmpty()) tips.add(Component.translatable(k + "name", data.name()).withStyle(ChatFormatting.GRAY));
            if (data.owner().isPresent()) tips.add(Component.translatable(k + "owner", data.ownerName()).withStyle(ChatFormatting.GRAY));
            tips.add(Component.translatable(k + "role", Component.translatable(k + "role." + data.role().id)).withStyle(ChatFormatting.GRAY));
            CompanionItem.chestLine(data).ifPresent(tips::add);
            String tier = CompanionRules.tierName(data.tier());
            tips.detail(Component.translatable(k + "tier", Component.translatable(k + "tier." + tier)).withStyle(ChatFormatting.DARK_PURPLE));
            CompanionItem.tierLines(data, context, false).forEach(tips::detail);
        }
        tips.detail(Component.translatable(isSeed() ? "tooltip.draconicascension.companion_seed.safe" : "tooltip.draconicascension.companion_core.safe").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }
}
