package dev.restjack.draconicascension.repair.client;

import dev.restjack.draconicascension.repair.RepairStations;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client half of the Repair Station (#421): its screen (the block is a plain model). */
public final class RepairClient {
    private RepairClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(RepairStations.MENU.get(), RepairScreen.Screen::new));
    }
}
