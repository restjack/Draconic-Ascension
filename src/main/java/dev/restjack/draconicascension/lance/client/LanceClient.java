package dev.restjack.draconicascension.lance.client;

import dev.restjack.draconicascension.lance.LanceNet;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Chaos Lance client wiring (#374): the shot packet and the client tick go to {@link LanceBeams}. Lambdas only, so
 * Draconic's beam effect classes are not loaded during mod loading (see {@code RiftClient}).
 */
public final class LanceClient {
    private LanceClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LanceNet.Shot.TYPE, (shot, context) ->
                context.enqueueWork(() -> LanceBeams.add(shot))));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> LanceBeams.tick());
    }
}
