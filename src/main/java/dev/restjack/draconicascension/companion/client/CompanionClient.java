package dev.restjack.draconicascension.companion.client;

import dev.restjack.draconicascension.companion.Companions;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client registration for the Crystal Companion (#613): its model layer and renderer. */
public final class CompanionClient {
    private CompanionClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> e.registerLayerDefinition(CompanionRenderer.LAYER, CompanionModel::createLayer));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(Companions.TYPE.get(), CompanionRenderer::new));
    }
}
