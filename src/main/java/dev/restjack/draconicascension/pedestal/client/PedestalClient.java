package dev.restjack.draconicascension.pedestal.client;

import dev.restjack.draconicascension.gadget.client.PedestalView;
import dev.restjack.draconicascension.gadget.client.PedestalWheelView;
import dev.restjack.draconicascension.pedestal.Pedestals;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client half of the pedestal: the spires renderer, the screen and the radial wheel (its packets are the gadget screen packets). */
public final class PedestalClient {
    private PedestalClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Pedestals.TILE.get(), PedestalRenderer::new));
        Pedestals.openScreen = PedestalView::open;
        Pedestals.openWheel = PedestalWheelView::open;
    }
}
