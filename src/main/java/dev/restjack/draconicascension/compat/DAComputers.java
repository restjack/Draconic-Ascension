package dev.restjack.draconicascension.compat;

import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.monitor.PeripheralCoreMonitor;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** CC: Tweaked peripherals. Only touched when computercraft is installed. */
public final class DAComputers {
    private DAComputers() {}

    /**
     * The older capability-style peripherals, on blocks with no item, fluid or energy port (the Core Monitor here; the
     * Sensor and Weave below), so there are no CC methods to hide. #463 moved the Fusion Conductor, Rift Magnet, Compact
     * Energy Core and Portal Pedestal to {@link #registerSources}: a peripheral capability replaces CC's own inventory /
     * fluid_storage / energy_storage methods on a block.
     */
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), DAContent.TILE_CORE_MONITOR.get(), (be, side) -> new PeripheralCoreMonitor(be));
    }

    /**
     * #460: the newer machines, as generic sources: their methods join CC's own ones (inventory, fluid_storage,
     * energy_storage) on the same peripheral, so scripts that already use those keep working. Read state on all; the
     * redstone control on the Repair Station, Compact Generator, Mob Grinder and Solar Crystal; #499 the Disenchanter's
     * mode, target, Auto and filter too; the rest are read only.
     * The rules are in {@link ComputerAccess}.
     */
    public static void registerSources() {
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.repair.PeripheralRepairStation());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.enchanter.PeripheralEnchanter());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.generator.PeripheralCompactGenerator());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.grinder.PeripheralMobGrinder());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.solar.PeripheralSolarCrystal());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.vault.PeripheralVault());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.tank.PeripheralTank());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.riftcharge.PeripheralRiftCharger());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.ward.PeripheralWardCrystal());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.disenchanter.PeripheralDisenchanter()); // #499 step 3
        // #463: older peripherals on blocks with item / fluid / energy ports; same type and method names as before
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.fusion.PeripheralFusionConductor());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.riftmagnet.PeripheralMagnet());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.compactcore.PeripheralCompactCore());
        ComputerCraftAPI.registerGenericSource(new dev.restjack.draconicascension.pedestal.PeripheralPedestal());
    }

    /** Sensor (job 09): read-only peripheral "draconic_sensor". */
    public static void registerSensor(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), dev.restjack.draconicascension.sensor.Sensors.TILE.get(),
                (be, side) -> new dev.restjack.draconicascension.sensor.PeripheralSensor(be));
    }

    /** Crystal Weave (#80): read-only peripheral "weave_io" on Weave I/Os and Relays. */
    public static void registerWeave(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(PeripheralCapability.get(), dev.restjack.draconicascension.weave.Weave.TILE.get(),
                (be, side) -> new dev.restjack.draconicascension.weave.PeripheralWeave(be));
    }
}
