package dev.restjack.draconicascension.nexus.client;

import dev.restjack.draconicascension.nexus.Nexus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Chaotic Rift Nexus (#12): its screen. */
public final class NexusClient {
    private NexusClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Nexus.MENU.get(), NexusScreen.Screen::new));
    }
}
