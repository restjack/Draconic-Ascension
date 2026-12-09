package dev.restjack.draconicascension.tank.client;

import dev.restjack.draconicascension.tank.Tanks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Rift Tank (#11): its screen and the fluid renderer. */
public final class TankClient {
    private TankClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Tanks.MENU.get(), TankScreen.Screen::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Tanks.TILE.get(), TankRenderer::new));
    }
}
