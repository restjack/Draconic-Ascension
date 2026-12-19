package dev.restjack.draconicascension.repair;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.compat.ComputerItems;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "repair_station" (#460): state, energy, the item and how far its repair is, and the
 * redstone control (the one setting its screen offers). Energy is in OP. Rules in {@link ComputerAccess}; every call
 * fails while the Repair Stations' master switch is off. Registered by DAComputers.registerSources only when
 * computercraft is installed.
 */
public class PeripheralRepairStation implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:repair_station";
    }

    /** The peripheral type scripts see ("repair_station"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("repair_station");
    }

    private static void check() throws LuaException {
        if (!RepairConfig.enabled()) throw new LuaException(ComputerAccess.switchedOff("Repair Stations"));
    }

    /** "empty", "repairing", "no_power", "done", "off", "too_costly", "no_durability", "energy", "blocked" or "too_hard". */
    @LuaFunction(mainThread = true)
    public static String getState(RepairStationTile tile) throws LuaException { check(); return tile.stateNow().key(); }

    @LuaFunction(mainThread = true)
    public static String getTier(RepairStationTile tile) throws LuaException { check(); return RepairLogic.TIER_NAMES[tile.tier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(RepairStationTile tile) throws LuaException { check(); return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(RepairStationTile tile) throws LuaException { check(); return tile.energy.getMaxOPStored(); }

    /** The input (slot 1) and output (slot 2): {slot, name, count, damage, maxDamage}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(RepairStationTile tile) throws LuaException {
        check();
        return ComputerItems.slots(2, tile.items::getStackInSlot);
    }

    /**
     * The item being repaired: {damage, maxDamage, progress (0..1, 1 = like new), nextCost, energyToFinish, rate (points
     * in the last repair step; #602: a step every ticksPerPoint ticks, so a Drake station does 1 point every 4 ticks)}, or nil when the input is empty or has no durability.
     */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getProgress(RepairStationTile tile) throws LuaException {
        check();
        ItemStack s = tile.items.getStackInSlot(RepairStationTile.SLOT_IN);
        if (s.isEmpty() || !s.isDamageableItem() || s.getMaxDamage() <= 0) return null;
        Map<String, Object> m = new HashMap<>();
        m.put("damage", s.getDamageValue());
        m.put("maxDamage", s.getMaxDamage());
        m.put("progress", 1.0 - (double) s.getDamageValue() / s.getMaxDamage());
        m.put("nextCost", tile.cost.get());
        m.put("energyToFinish", tile.toFinish.get());
        m.put("rate", tile.rate.get());
        return m;
    }

    /** "always_on", "with_signal", "without_signal" or "always_off". */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(RepairStationTile tile) throws LuaException { check(); return ComputerAccess.redstoneName(tile.getRSMode().index); }

    /** Sets the redstone control (always_off turns it off). Fails on a station no player owns. */
    @LuaFunction(mainThread = true)
    public static void setRedstoneMode(RepairStationTile tile, String mode) throws LuaException {
        check();
        String error = tile.computerRedstone(mode);
        if (error != null) throw new LuaException(error);
    }
}
