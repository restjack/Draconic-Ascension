package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.Deco;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client half of the decorative blocks: only the trophy pedestal needs a renderer (its item). */
public final class DecoClient {
    private DecoClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Deco.PEDESTAL_TILE.get(), TrophyPedestalRenderer::new));
    }
}
