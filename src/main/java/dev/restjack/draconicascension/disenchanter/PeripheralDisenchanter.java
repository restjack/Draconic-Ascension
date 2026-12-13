package dev.restjack.draconicascension.disenchanter;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.compat.ComputerItems;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CC: Tweaked generic peripheral "disenchanter" (#499 step 3): state, energy, the liquid XP tank, the slots, the
 * enchantments on the item (and which ones it may take), the mode, target, Auto, what the next press costs, the owner's
 * filter and the redstone control; setters for the mode, target, Auto, filter and the redstone control. A computer
 * never presses Pull itself (Auto does that). Every setter checks the owner first ({@link #owned}, the rule in
 * {@link ComputerAccess}: a computer only changes a block a player owns), and every call fails while the Disenchanters'
 * master switch is off. Energy is in OP. Registered by DAComputers.registerSources only when computercraft is installed.
 */
public class PeripheralDisenchanter implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:disenchanter";
    }

    /** The peripheral type scripts see ("disenchanter"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("disenchanter");
    }

    private static void check() throws LuaException {
        if (!DisenchanterConfig.enabled()) throw new LuaException(ComputerAccess.switchedOff("Disenchanters"));
    }

    /** A computer only changes a Disenchanter a player owns; also the master switch. */
    private static void owned(DisenchanterTile tile) throws LuaException {
        check();
        String error = ComputerAccess.ownerError(tile.owner.get());
        if (error != null) throw new LuaException(error);
    }

    private static void ok(String error) throws LuaException {
        if (error != null) throw new LuaException(error);
    }

    /** The screen's state: "empty", "ready", "pulling", "no_power", "no_liquid", "needs_player", "refused" and so on. */
    @LuaFunction(mainThread = true)
    public static String getState(DisenchanterTile tile) throws LuaException { check(); return tile.stateNow().key(); }

    @LuaFunction(mainThread = true)
    public static String getTier(DisenchanterTile tile) throws LuaException { check(); return DisenchantLogic.TIER_NAMES[tile.tier()]; }

    @LuaFunction(mainThread = true)
    public static long getEnergy(DisenchanterTile tile) throws LuaException { check(); return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(DisenchanterTile tile) throws LuaException { check(); return tile.energy.getMaxOPStored(); }

    /** XP points in the block's own liquid XP tank (20 mB a point). */
    @LuaFunction(mainThread = true)
    public static long getXp(DisenchanterTile tile) throws LuaException { check(); return tile.xp.get(); }

    @LuaFunction(mainThread = true)
    public static long getXpCapacity(DisenchanterTile tile) throws LuaException { check(); return tile.xpCapacity(); }

    /** Slot 1 the item, 2 plain books, 3 the item output, 4 to 9 the book outputs: {slot, name, count, damage, maxDamage}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(DisenchanterTile tile) throws LuaException {
        check();
        return ComputerItems.slots(DisenchanterTile.SLOTS, tile.items::getStackInSlot);
    }

    /**
     * The enchantments on the item in slot 1 (a book's stored ones): {id, level, maxLevel, curse, takes (true when this
     * mode may take it), reason ("curse", "denied", "over_max", "min_level" or "kept"; nil when it takes it)}.
     */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getEnchantments(DisenchanterTile tile) throws LuaException {
        check();
        List<Map<String, Object>> out = new ArrayList<>();
        ItemStack s = tile.items.getStackInSlot(DisenchanterTile.SLOT_IN);
        for (DisenchantLogic.Ench e : DisenchanterTile.enchants(s)) {
            DisenchantLogic.Refusal why = DisenchantLogic.refusal(tile.tuning(), e, tile.modeNow(), tile.filterNow());
            Map<String, Object> m = new HashMap<>();
            m.put("id", e.id());
            m.put("level", e.level());
            m.put("maxLevel", e.maxLevel());
            m.put("curse", e.curse());
            m.put("takes", why == null);
            if (why != null) m.put("reason", why.key());
            out.add(m);
        }
        return out;
    }

    /** "pull", "split" or "drop". */
    @LuaFunction(mainThread = true)
    public static String getMode(DisenchanterTile tile) throws LuaException { check(); return tile.modeNow().key(); }

    /** The picked enchantment's id, or "" for All. */
    @LuaFunction(mainThread = true)
    public static String getTarget(DisenchanterTile tile) throws LuaException { check(); return tile.target.get(); }

    @LuaFunction(mainThread = true)
    public static boolean getAuto(DisenchanterTile tile) throws LuaException { check(); return tile.auto.get(); }

    /**
     * What the next press on the item in slot 1 does: {type ("energy", "xp" or "liquid_xp"), energy (OP), levels, xp
     * (liquid XP points), books, xpBack (Drop level)}; only the one {@code type} names is paid. Nil when there is
     * nothing to take.
     */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getCost(DisenchanterTile tile) throws LuaException {
        check();
        DisenchantLogic.Plan p = tile.planFor(tile.items.getStackInSlot(DisenchanterTile.SLOT_IN));
        if (p == null || !p.any()) return null;
        DisenchantLogic.Cost c = DisenchantLogic.cost(tile.tuning(), p);
        Map<String, Object> m = new HashMap<>();
        m.put("type", tile.tuning().cost().id());
        m.put("energy", c.op());
        m.put("levels", c.levels());
        m.put("xp", c.points());
        m.put("books", p.books());
        m.put("xpBack", DisenchantLogic.xpBack(tile.tuning(), p));
        return m;
    }

    /** The owner's filter: {skipCurses, keep = {"minecraft:mending", ...}}. The server's rules come first. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getFilter(DisenchanterTile tile) throws LuaException {
        check();
        DisenchantLogic.Filter f = tile.filterNow();
        Map<String, Object> m = new HashMap<>();
        m.put("skipCurses", f.skipCurses());
        m.put("keep", new ArrayList<>(f.keep()));
        return m;
    }

    /** "always_on", "with_signal", "without_signal" or "always_off". */
    @LuaFunction(mainThread = true)
    public static String getRedstoneMode(DisenchanterTile tile) throws LuaException { check(); return ComputerAccess.redstoneName(tile.getRSMode().index); }

    /** Sets the mode: "pull", "split" or "drop". Fails on a block no player owns. */
    @LuaFunction(mainThread = true)
    public static void setMode(DisenchanterTile tile, String mode) throws LuaException {
        owned(tile);
        ok(tile.computerMode(mode));
    }

    /** Sets the target: an enchantment id ("minecraft:sharpness"), or nil / "" for All. */
    @LuaFunction(mainThread = true)
    public static void setTarget(DisenchanterTile tile, Optional<String> id) throws LuaException {
        owned(tile);
        ok(tile.computerTarget(id.orElse(DisenchantLogic.ALL)));
    }

    @LuaFunction(mainThread = true)
    public static void setAuto(DisenchanterTile tile, boolean on) throws LuaException {
        owned(tile);
        ok(tile.computerAuto(on));
    }

    /**
     * Sets the whole filter: skip curses, and the keep list (a table of ids or patterns, up to 32; nil for none), e.g.
     * {@code setFilter(true, {"minecraft:mending"})}.
     */
    @LuaFunction(mainThread = true)
    public static void setFilter(DisenchanterTile tile, boolean skipCurses, Optional<Map<?, ?>> keep) throws LuaException {
        owned(tile);
        List<String> list = new ArrayList<>();
        if (keep.isPresent()) for (Object v : keep.get().values()) if (v != null) list.add(v.toString());
        ok(tile.computerFilter(skipCurses, list));
    }

    /** Sets the redstone control (always_off turns it off). Fails on a block no player owns. */
    @LuaFunction(mainThread = true)
    public static void setRedstoneMode(DisenchanterTile tile, String mode) throws LuaException {
        owned(tile);
        ok(tile.computerRedstone(mode));
    }
}
