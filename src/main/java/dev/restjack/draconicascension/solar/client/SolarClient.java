package dev.restjack.draconicascension.solar.client;

import dev.restjack.draconicascension.solar.SolarCrystals;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of the Solar Crystal: block renderer, item model type, screen. */
public final class SolarClient {
    private SolarClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(SolarCrystals.TILE.get(), SolarRenderer::new));
        modBus.addListener((RegisterSpecialModelRendererEvent e) ->
                e.register(Identifier.fromNamespaceAndPath(MODID, "solar_crystal"), SolarItemRenderer.Unbaked.MAP_CODEC));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(SolarCrystals.MENU.get(), SolarScreen.Screen::new));
    }
}
