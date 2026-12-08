package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.celestial.Celestials;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of the Celestial Manipulator tiers: the screen, and the look (#72: block renderer, item model types). */
public final class CelestialClient {
    private CelestialClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Celestials.MENU.get(), CelestialScreen.Screen::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Celestials.TILE.get(), CelestialRenderer::new));
        modBus.addListener(CelestialRenderer::registerModels);
        modBus.addListener((RegisterSpecialModelRendererEvent e) ->
                e.register(Identifier.fromNamespaceAndPath(MODID, "celestial_pendant"), CelestialItemRenderer.Unbaked.MAP_CODEC));
        modBus.addListener((RegisterConditionalItemModelPropertyEvent e) ->
                e.register(Identifier.fromNamespaceAndPath(MODID, "celestial_classic_look"), CelestialItemRenderer.ClassicLook.MAP_CODEC));
    }
}
