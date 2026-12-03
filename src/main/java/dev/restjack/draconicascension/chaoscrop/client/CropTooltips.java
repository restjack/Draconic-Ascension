package dev.restjack.draconicascension.chaoscrop.client;

import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Extra tooltip lines on Mystical Agriculture's Chaos Seeds and Chaos Essence (job 17): the seeds never grow on plain
 * farmland, and nothing in MA's own tooltip says why. Plain types only (the items come through {@link ChaosCrop}), so
 * this names no MA class. Registered from the client side only with MA loaded.
 */
public final class CropTooltips {
    private CropTooltips() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CropTooltips::onTooltip);
    }

    private static void onTooltip(ItemTooltipEvent e) {
        if (ChaosCrop.isSeeds(e.getItemStack()))
            e.getToolTip().add(Component.translatable("tooltip.draconicascension.chaos_seeds.how").withStyle(ChatFormatting.GRAY));
        else if (ChaosCrop.isEssence(e.getItemStack()))
            e.getToolTip().add(Component.translatable("tooltip.draconicascension.chaos_essence.what").withStyle(ChatFormatting.GRAY));
    }
}
