package dev.restjack.draconicascension.grinder.client;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.grinder.GrinderConfig;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.grinder.MobGrinders;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client half of the Mob Grinder tiers: fan, swords and zone renderer, the screen, and the XP line on a broken Draconic
 * Evolution Grinder's tooltip (that XP goes into the Wyvern tier's tank by fusion).
 */
public final class GrinderClient {
    private GrinderClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(MobGrinders.TILE.get(), GrinderRenderer::new));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(MobGrinders.MENU.get(), GrinderScreen.Screen::new));
        NeoForge.EVENT_BUS.addListener(GrinderClient::tooltip);
    }

    private static void tooltip(ItemTooltipEvent e) {
        if (!e.getItemStack().is(DEContent.ITEM_GRINDER.get())) return;
        int xp = MobGrinders.deGrinderXp(e.getItemStack());
        if (xp <= 0) return;
        e.getToolTip().add(Component.translatable("tooltip.draconicascension.mob_grinder.de_xp", NumberFormat.full(xp),
                NumberFormat.full(GrinderConfig.tuning().xpTank()[GrinderLogic.WYVERN])).withStyle(ChatFormatting.GREEN));
    }
}
