package dev.restjack.draconicascension.quarry.client;

import dev.restjack.draconicascension.quarry.Quarries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Crystal Quarry (#511): the controller's screen (the blocks are plain models). */
public final class QuarryClient {
    private QuarryClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Quarries.MENU.get(), QuarryScreen.Screen::new));
    }
}
