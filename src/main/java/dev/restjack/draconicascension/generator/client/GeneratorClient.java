package dev.restjack.draconicascension.generator.client;

import dev.restjack.draconicascension.generator.CompactGenerators;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Compact Generator: its screen (the block is a plain model). */
public final class GeneratorClient {
    private GeneratorClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(CompactGenerators.MENU.get(), GeneratorScreen.Screen::new));
    }
}
