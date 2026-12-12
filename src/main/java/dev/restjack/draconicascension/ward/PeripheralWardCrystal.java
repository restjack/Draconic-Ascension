package dev.restjack.draconicascension.ward;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;

import java.util.HashMap;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "ward_crystal" (#460), read only: run state, energy, upkeep, chunk counts, stored
 * food and the redstone control. A computer changes nothing on a ward (not even its redstone control): a ward is
 * protection, and turning one off must stay with the players its screen allows. Energy is in OP. Registered by
 * DAComputers.registerSources only when computercraft is installed.
 */
public class PeripheralWardCrystal implements GenericPeripheral {
    private static final String[] STATES = {"running", "low", "no_power", "off"};
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:ward_crystal";
    }

    /** The peripheral type scripts see ("ward_crystal"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("ward_crystal");
    }

    /** "running", "low" (still paying, buffer falling), "no_power" or "off" (redstone control). */
    @LuaFunction(mainThread = true)
    public static String getState(WardCrystalTile tile) {
        int s = tile.state();
        return s >= 0 && s < STATES.length ? STATES[s] : STATES[WardLogic.DOWN];
    }

    /** True while the ward pays and protects. */
    @LuaFunction(mainThread = true)
    public static boolean isActive(WardCrystalTile tile) { return tile.active(); }

    @LuaFunction(mainThread = true)
    public static String getTier(WardCrystalTile tile) { return tile.creative() ? "creative" : WardLogic.TIER_NAMES[tile.getTier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(WardCrystalTile tile) { return tile.stored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(WardCrystalTile tile) { return tile.capacity(); }

    /** OP per tick the ward costs now. */
    @LuaFunction(mainThread = true)
    public static long getUpkeep(WardCrystalTile tile) { return tile.draw(); }

    /** Chunks it wards. */
    @LuaFunction(mainThread = true)
    public static int getChunks(WardCrystalTile tile) { return tile.warded().size(); }

    /** {points, capacity}: food stored for players in the ward. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getFood(WardCrystalTile tile) {
        Map<String, Object> m = new HashMap<>();
        m.put("points", tile.foodPoints());
        m.put("capacity", tile.foodCapacity());
        return m;
    }

    /** "always_on", "with_signal", "without_signal" or "always_off" (read only). */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(WardCrystalTile tile) { return ComputerAccess.redstoneName(tile.redstoneMode()); }
}
