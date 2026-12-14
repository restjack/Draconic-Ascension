package dev.restjack.draconicascension.chrono.client;

import dev.restjack.draconicascension.chrono.Chronos;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of the Chrono Crystal (#512): its renderer, item model type and screen; #513: the burst HUD. */
public final class ChronoClient {
    private ChronoClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Chronos.TILE.get(), ChronoRenderer::new));
        modBus.addListener((RegisterSpecialModelRendererEvent e) ->
                e.register(Identifier.fromNamespaceAndPath(MODID, "chrono_crystal"), ChronoItemRenderer.Unbaked.MAP_CODEC));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Chronos.MENU.get(), ChronoScreen.Screen::new));
        ChronoBurstHud.register(modBus); // #513
    }
}
