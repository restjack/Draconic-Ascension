package dev.restjack.draconicascension.generator;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.compat.ComputerItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluids;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "compact_generator" (#460): state, energy, output rate, mode, fuel, and the redstone
 * control. The mode and the Out sides stay screen-only. Energy is in OP. Rules in {@link ComputerAccess}; every call
 * fails while the generators' master switch is off. Registered by DAComputers.registerSources only when computercraft
 * is installed.
 */
public class PeripheralCompactGenerator implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:compact_generator";
    }

    /** The peripheral type scripts see ("compact_generator"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("compact_generator");
    }

    private static void check() throws LuaException {
        if (!GeneratorConfig.enabled()) throw new LuaException(ComputerAccess.switchedOff("Compact Generators"));
    }

    /** "running", "full" (the buffer is full), "off" (redstone control) or "no_fuel". */
    @LuaFunction(mainThread = true)
    public static String getState(CompactGeneratorTile tile) throws LuaException {
        check();
        if (!tile.isTileEnabled()) return "off";
        if (tile.opStorage.getOPStored() >= tile.opStorage.getMaxOPStored()) return "full";
        return tile.rate.get() > 0 ? "running" : "no_fuel";
    }

    @LuaFunction(mainThread = true)
    public static String getTier(CompactGeneratorTile tile) throws LuaException { check(); return tile.creative() ? "creative" : GeneratorLogic.TIER_NAMES[tile.tier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(CompactGeneratorTile tile) throws LuaException { check(); return tile.opStorage.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(CompactGeneratorTile tile) throws LuaException { check(); return tile.opStorage.getMaxOPStored(); }

    /** OP made last tick. */
    @LuaFunction(mainThread = true)
    public static long getRate(CompactGeneratorTile tile) throws LuaException { check(); return tile.rate.get(); }

    /** "eco_plus", "eco", "normal", "performance" or "performance_plus" (set on the screen). */
    @LuaFunction(mainThread = true)
    public static String getMode(CompactGeneratorTile tile) throws LuaException { check(); return GeneratorLogic.MODE_KEYS[tile.modeIndex()]; }

    /** {burnTicks (fuel on hand), fluid ("" when none), fluidAmount, fluidCapacity (0 on the item-only tiers)}. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getFuel(CompactGeneratorTile tile) throws LuaException {
        check();
        Map<String, Object> m = new HashMap<>();
        m.put("burnTicks", (long) tile.fuelOnHand());
        m.put("fluid", tile.tankFluid() == Fluids.EMPTY ? "" : BuiltInRegistries.FLUID.getKey(tile.tankFluid()).toString());
        m.put("fluidAmount", tile.tankAmountNow());
        m.put("fluidCapacity", tile.tankCapacity());
        return m;
    }

    /** The fuel slots (1 to 4): {slot, name, count}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(CompactGeneratorTile tile) throws LuaException {
        check();
        return ComputerItems.slots(GeneratorLogic.FUEL_SLOTS, tile.items::getStackInSlot);
    }

    /** "always_on", "with_signal", "without_signal" or "always_off". */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(CompactGeneratorTile tile) throws LuaException { check(); return ComputerAccess.redstoneName(tile.getRSMode().index); }

    /** Sets the redstone control (always_off turns it off). Fails on a generator no player owns. */
    @LuaFunction(mainThread = true)
    public static void setRedstoneMode(CompactGeneratorTile tile, String mode) throws LuaException {
        check();
        String error = tile.computerRedstone(mode);
        if (error != null) throw new LuaException(error);
    }
}
