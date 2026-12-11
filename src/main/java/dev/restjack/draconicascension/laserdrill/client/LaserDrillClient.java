package dev.restjack.draconicascension.laserdrill.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Crystal Laser Drill client wiring (#375 part 1): the client tick goes to {@link DrillBeams}. A lambda only, so
 * Draconic's beam effect classes are not loaded during mod loading (see {@code LanceClient}).
 */
public final class LaserDrillClient {
    private LaserDrillClient() {}

    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> DrillBeams.tick());
    }
}
