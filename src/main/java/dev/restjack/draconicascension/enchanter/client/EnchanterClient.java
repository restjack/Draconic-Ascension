package dev.restjack.draconicascension.enchanter.client;

import dev.restjack.draconicascension.enchanter.EnchanterMenu;
import dev.restjack.draconicascension.enchanter.Enchanters;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Draconic Enchanter (#422): its screen. */
public final class EnchanterClient {
    private EnchanterClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.<EnchanterMenu, EnchanterScreen.Screen>register(Enchanters.MENU.get(), (m, inv, title) -> new EnchanterScreen.Screen(m, inv, title)));
    }
}
