package dev.restjack.draconicascension.riftcharge;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dan200.computercraft.api.lua.LuaException;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.compat.ComputerItems;

import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "rift_charger" (#460): state, energy, what it sent, its paired card count and its item
 * slots. #487: the Control (redstone control) is the one thing a computer may set, as on its screen; who it charges
 * (accept, area, cards, channel) stays on the screen. Energy is in OP. Registered by DAComputers.registerSources only
 * when computercraft is installed.
 */
public class PeripheralRiftCharger implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:rift_charger";
    }

    /** The peripheral type scripts see ("rift_charger"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("rift_charger");
    }

    /** "charging" (it sent energy in the last second), "redstone" (#487: the Control stops it) or "idle". */
    @LuaFunction(mainThread = true)
    public static String getState(ChargerTile tile) { return tile.lastSecondTotal() > 0 ? "charging" : !tile.running() ? "redstone" : "idle"; }

    @LuaFunction(mainThread = true)
    public static String getTier(ChargerTile tile) { return tile.creative ? "creative" : ChargeLogic.TIER_NAMES[tile.tier]; }

    /** The name set on its screen, or the block's name. */
    @LuaFunction(mainThread = true)
    public static String getName(ChargerTile tile) { return tile.displayName(); }

    @LuaFunction(mainThread = true)
    public static long getEnergy(ChargerTile tile) { return tile.opStorage.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(ChargerTile tile) { return tile.opStorage.getMaxOPStored(); }

    /** OP sent to players over the last second. */
    @LuaFunction(mainThread = true)
    public static long getSent(ChargerTile tile) { return tile.lastSecondTotal(); }

    /** Link Cards paired here (Draconic and up). */
    @LuaFunction(mainThread = true)
    public static int getCardCount(ChargerTile tile) { return tile.cards.size(); }

    /** The four item slots: {slot, name, count, mode = "charge" or "discharge"}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(ChargerTile tile) {
        List<Map<String, Object>> out = ComputerItems.slots(ChargeLogic.SLOTS, tile.items::getStackInSlot);
        for (Map<String, Object> m : out)
            m.put("mode", tile.mode((Integer) m.get("slot") - 1) == ChargeLogic.MODE_DISCHARGE ? "discharge" : "charge");
        return out;
    }

    /** #487: "always_on", "with_signal", "without_signal" or "always_off". */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(ChargerTile tile) { return ComputerAccess.redstoneName(tile.redstone()); }

    /** #487: sets the Control (always_off turns it off). Fails on a charger no player owns. */
    @LuaFunction(mainThread = true)
    public static void setRedstoneMode(ChargerTile tile, String mode) throws LuaException {
        String error = tile.computerRedstone(mode);
        if (error != null) throw new LuaException(error);
    }
}
