package dev.restjack.draconicascension.generator.client;

import dev.restjack.draconicascension.generator.CompactGenerators;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Compact Generator: fan renderer and screen. */
public final class GeneratorClient {
    private GeneratorClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(CompactGenerators.TILE.get(), GeneratorRenderer::new));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(CompactGenerators.MENU.get(), GeneratorScreen.Screen::new));
    }
}
