package dev.restjack.draconicascension.disenchanter.client;

import dev.restjack.draconicascension.disenchanter.Disenchanters;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Disenchanter (#499): its screen (the block is a plain model). */
public final class DisenchanterClient {
    private DisenchanterClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Disenchanters.MENU.get(), DisenchanterScreen.Screen::new));
    }
}
