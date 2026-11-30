package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.celestial.Celestials;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Celestial Manipulator tiers: the screen. */
public final class CelestialClient {
    private CelestialClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Celestials.MENU.get(), CelestialScreen.Screen::new));
    }
}
