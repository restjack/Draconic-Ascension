package dev.restjack.draconicascension.spawner.client;

import dev.restjack.draconicascension.spawner.SoulSpawners;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Soul Spawner: its screen (#227). */
public final class SpawnerClient {
    private SpawnerClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(SoulSpawners.MENU.get(), SpawnerScreen.Screen::new));
    }
}
