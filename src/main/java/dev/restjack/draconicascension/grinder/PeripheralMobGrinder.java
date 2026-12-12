package dev.restjack.draconicascension.grinder;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.compat.ComputerItems;

import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "mob_grinder" (#460): state, energy, stored XP, kills, and the redstone control. The
 * zone, the filter, the drop sides and the Rift channel stay screen-only. Energy is in OP. Rules in {@link
 * ComputerAccess}; every call fails while the grinders' master switch is off. Registered by
 * DAComputers.registerSources only when computercraft is installed.
 */
public class PeripheralMobGrinder implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:mob_grinder";
    }

    /** The peripheral type scripts see ("mob_grinder"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("mob_grinder");
    }

    private static void check() throws LuaException {
        if (!GrinderConfig.enabled()) throw new LuaException(ComputerAccess.switchedOff("Mob Grinders"));
    }

    /** "running", "idle", "no_power" or "off" (redstone control). */
    @LuaFunction(mainThread = true)
    public static String getState(MobGrinderTile tile) throws LuaException { check(); return GrinderLogic.stateKey(tile.status.get()); }

    @LuaFunction(mainThread = true)
    public static String getTier(MobGrinderTile tile) throws LuaException { check(); return tile.creative() ? "creative" : GrinderLogic.TIER_NAMES[tile.tier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(MobGrinderTile tile) throws LuaException { check(); return tile.opStorage.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(MobGrinderTile tile) throws LuaException { check(); return tile.opStorage.getMaxOPStored(); }

    /** XP points in its tank. */
    @LuaFunction(mainThread = true)
    public static int getXp(MobGrinderTile tile) throws LuaException { check(); return tile.xp(); }

    @LuaFunction(mainThread = true)
    public static int getXpCapacity(MobGrinderTile tile) throws LuaException { check(); return tile.tankSize(); }

    /** Mobs killed since it was placed. */
    @LuaFunction(mainThread = true)
    public static long getKills(MobGrinderTile tile) throws LuaException { check(); return tile.kills.get(); }

    /** The Battery slot (1) and the weapon slot (2): {slot, name, count, damage, maxDamage}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(MobGrinderTile tile) throws LuaException {
        check();
        return ComputerItems.slots(2, tile.items::getStackInSlot);
    }

    /** "always_on", "with_signal", "without_signal" or "always_off". */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(MobGrinderTile tile) throws LuaException { check(); return ComputerAccess.redstoneName(tile.getRSMode().index); }

    /** Sets the redstone control (always_off turns it off). Fails on a grinder no player owns. */
    @LuaFunction(mainThread = true)
    public static void setRedstoneMode(MobGrinderTile tile, String mode) throws LuaException {
        check();
        String error = tile.computerRedstone(mode);
        if (error != null) throw new LuaException(error);
    }
}
