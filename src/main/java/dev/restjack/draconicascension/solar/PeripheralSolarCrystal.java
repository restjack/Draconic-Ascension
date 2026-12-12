package dev.restjack.draconicascension.solar;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;

import java.util.HashMap;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "solar_crystal" (#460): state, energy, output and where it went, and the redstone
 * control. The output faces, the beams and the links stay screen-only. Energy is in OP. Rules in {@link
 * ComputerAccess}. Registered by DAComputers.registerSources only when computercraft is installed.
 */
public class PeripheralSolarCrystal implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:solar_crystal";
    }

    /** The peripheral type scripts see ("solar_crystal"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("solar_crystal");
    }

    /** "run", "night", "idle", "no_sky", "wrong_dim", "redstone" or "dark". */
    @LuaFunction(mainThread = true)
    public static String getState(SolarCrystalTile tile) {
        int s = tile.status.get();
        return s >= 0 && s < SolarLogic.STATUS_KEYS.length ? SolarLogic.STATUS_KEYS[s] : SolarLogic.STATUS_KEYS[SolarLogic.IDLE];
    }

    @LuaFunction(mainThread = true)
    public static String getTier(SolarCrystalTile tile) { return tile.creative() ? "creative" : SolarLogic.TIER_NAMES[tile.getTier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(SolarCrystalTile tile) { return tile.stored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(SolarCrystalTile tile) { return tile.capacity(); }

    /** OP it makes per tick right now. */
    @LuaFunction(mainThread = true)
    public static long getRate(SolarCrystalTile tile) { return tile.output.get(); }

    /** Where its OP went over the last second, OP per tick: {toLinks, toFaces}. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getFlow(SolarCrystalTile tile) {
        Map<String, Object> m = new HashMap<>();
        m.put("toLinks", tile.toLinks.get());
        m.put("toFaces", tile.toFaces.get());
        return m;
    }

    /** "always_on", "with_signal", "without_signal" or "always_off". */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(SolarCrystalTile tile) { return ComputerAccess.redstoneName(tile.redstone.get()); }

    /** Sets the redstone control (always_off turns it off). Fails on a crystal no player owns. */
    @LuaFunction(mainThread = true)
    public static void setRedstoneMode(SolarCrystalTile tile, String mode) throws LuaException {
        String error = tile.computerRedstone(mode);
        if (error != null) throw new LuaException(error);
    }
}
