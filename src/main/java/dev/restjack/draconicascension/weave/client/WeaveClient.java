package dev.restjack.draconicascension.weave.client;

import dev.restjack.draconicascension.weave.Weave;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client half of the Crystal Weave (#80): the renderer and the Binder strands (#188). The screen opens through the gadget screens (GadgetClient). */
public final class WeaveClient {
    private WeaveClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Weave.TILE.get(), WeaveRenderer::new));
        WeaveStrandsClient.register(modBus); // #188
    }
}
