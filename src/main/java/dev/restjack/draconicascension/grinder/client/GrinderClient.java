package dev.restjack.draconicascension.grinder.client;

import dev.restjack.draconicascension.grinder.MobGrinders;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Mob Grinder tiers: fan, swords and zone renderer, and the screen. */
public final class GrinderClient {
    private GrinderClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(MobGrinders.TILE.get(), GrinderRenderer::new));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(MobGrinders.MENU.get(), GrinderScreen.Screen::new));
    }
}
