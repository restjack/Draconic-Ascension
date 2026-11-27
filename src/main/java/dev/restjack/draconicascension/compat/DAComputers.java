package dev.restjack.draconicascension.compat;

import dan200.computercraft.api.peripheral.PeripheralCapability;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.fusion.PeripheralFusionConductor;
import dev.restjack.draconicascension.monitor.PeripheralCoreMonitor;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** CC: Tweaked peripherals. Only touched when computercraft is installed. */
public final class DAComputers {
    private DAComputers() {}

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), DAContent.TILE_CORE_MONITOR.get(), (be, side) -> new PeripheralCoreMonitor(be));
        event.registerBlockEntity(PeripheralCapability.get(), DAContent.TILE_FUSION_CONDUCTOR.get(), (be, side) -> new PeripheralFusionConductor(be));
    }
}
