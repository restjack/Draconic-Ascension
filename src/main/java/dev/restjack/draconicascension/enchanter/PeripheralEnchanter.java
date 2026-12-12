package dev.restjack.draconicascension.enchanter;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.compat.ComputerItems;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * CC: Tweaked generic peripheral "enchanter" (#460), read only: state, energy, the running job, what it has learned
 * and its slots; #435 the Auto switch and the job list. Starting or cancelling a job stays on the screen: a job takes its XP from the player who presses the
 * button and Cancel gives it back to that player, and a computer has no player. Energy is in OP. Every call fails
 * while the Enchanters' master switch is off ({@link ComputerAccess}). Registered by DAComputers.registerSources only
 * when computercraft is installed.
 */
public class PeripheralEnchanter implements GenericPeripheral {
    private static final String[] KINDS = {"idle", "enchanting", "merging"};

    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:enchanter";
    }

    /** The peripheral type scripts see ("enchanter"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("enchanter");
    }

    private static void check() throws LuaException {
        if (!EnchanterConfig.enabled()) throw new LuaException(ComputerAccess.switchedOff("Enchanters"));
    }

    /** "idle", "enchanting" or "merging". */
    @LuaFunction(mainThread = true)
    public static String getState(EnchanterTile tile) throws LuaException {
        check();
        int k = tile.job().kind();
        return k >= 0 && k < KINDS.length ? KINDS[k] : KINDS[0];
    }

    @LuaFunction(mainThread = true)
    public static String getTier(EnchanterTile tile) throws LuaException { check(); return EnchanterLogic.TIER_NAMES[tile.tier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(EnchanterTile tile) throws LuaException { check(); return tile.opStorage.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(EnchanterTile tile) throws LuaException { check(); return tile.opStorage.getMaxOPStored(); }

    /**
     * The running job: {kind = "enchanting" or "merging", enchantment ("" for a merge), level, progress (0..1),
     * energyPaid, energyTotal, xp (points it holds, given back on Cancel)}; nil when idle.
     */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getJob(EnchanterTile tile) throws LuaException {
        check();
        EnchanterJob j = tile.job();
        if (!j.active()) return null;
        Map<String, Object> m = new HashMap<>();
        m.put("kind", KINDS[j.kind()]);
        m.put("enchantment", j.id());
        m.put("level", j.level());
        m.put("progress", j.fraction());
        m.put("energyPaid", j.paid());
        m.put("energyTotal", j.total());
        m.put("xp", j.xp());
        return m;
    }

    /** What it has learned from books: {["minecraft:sharpness"] = 6, ...} (learned levels cost no XP). */
    @LuaFunction(mainThread = true)
    public static Map<String, Integer> getLearned(EnchanterTile tile) throws LuaException {
        check();
        return new TreeMap<>(tile.library().levels());
    }

    /** Enchantments and merges finished here. */
    @LuaFunction(mainThread = true)
    public static long getDone(EnchanterTile tile) throws LuaException { check(); return tile.done.get(); }

    /** The Item (1), Book (2), Battery (3) and (#435) output (4) slots: {slot, name, count, damage, maxDamage}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(EnchanterTile tile) throws LuaException {
        check();
        return ComputerItems.slots(4, tile.items::getStackInSlot);
    }

    /** #435: is the Auto switch on? */
    @LuaFunction(mainThread = true)
    public static boolean getAuto(EnchanterTile tile) throws LuaException { check(); return tile.auto.get(); }

    /** #435: the job list in order: {{enchantment = "minecraft:sharpness", level = 5}, ...}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getJobList(EnchanterTile tile) throws LuaException {
        check();
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (EnchanterQueue.Entry e : tile.queue().entries()) {
            Map<String, Object> m = new HashMap<>();
            m.put("enchantment", e.id());
            m.put("level", e.level());
            out.add(m);
        }
        return out;
    }
}
