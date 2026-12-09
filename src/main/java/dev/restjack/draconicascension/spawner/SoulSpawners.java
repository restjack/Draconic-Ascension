package dev.restjack.draconicascension.spawner;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * Soul Spawner tiers (#16): Wyvern, Draconic and Chaotic spawners above Draconic Evolution's Stabilized Spawner. Behind
 * the {@code soulSpawner} feature switch (recipes only; off by default). Only called with Draconic Evolution loaded.
 */
public final class SoulSpawners {
    private SoulSpawners() {}

    public static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModConfigEvent.Loading.class, SpawnerConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, SpawnerConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, SpawnerConfig::onUnload);
    }
}
