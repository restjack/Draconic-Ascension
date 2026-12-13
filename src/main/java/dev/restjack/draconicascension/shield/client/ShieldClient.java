package dev.restjack.draconicascension.shield.client;

import dev.restjack.draconicascension.shield.ShieldNet;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Shield Gauntlet client wiring (#500): the dome packet and the dome render go to {@link ShieldDomes}. */
public final class ShieldClient {
    private ShieldClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(ShieldNet.Dome.TYPE, (dome, context) ->
                context.enqueueWork(() -> ShieldDomes.receive(dome))));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> ShieldDomes.render(e));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ShieldDomes.clear());
    }
}
