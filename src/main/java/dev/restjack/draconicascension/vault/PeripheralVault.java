package dev.restjack.draconicascension.vault;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "rift_vault" (#460), read only: the channel's name and fill, and its items as id and
 * count. It reads the channel the way pipes do, as the vault's owner ({@link VaultTile#storageForAutomation}): when
 * the owner may not use the key (a Team vault whose owner left the team) it sees no items, state "no_access". CC's own
 * "inventory" methods stay on the same peripheral and keep the vault's side rules. A Personal or Team vault with no
 * side set Out or Both shows no items, only its slot count (#677), as its sides do. Energy (the Push / Pull card's
 * store) is in OP. Registered by DAComputers.registerSources only when computercraft is installed.
 */
public class PeripheralVault implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:rift_vault";
    }

    /** The peripheral type scripts see ("rift_vault"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("rift_vault");
    }

    /** "ready", "not_linked" (no key) or "no_access" (the vault's owner may not use the key). */
    @LuaFunction(mainThread = true)
    public static String getState(VaultTile tile) {
        if (tile.key() == null || tile.channelId() == null) return "not_linked";
        return tile.storageForAutomation() == null ? "no_access" : "ready";
    }

    @LuaFunction(mainThread = true)
    public static String getTier(VaultTile tile) { return tile.creative() ? "creative" : VaultLogic.TIER_NAMES[tile.tier()]; }

    /** The vault's own name (from an anvil), "" when none. */
    @LuaFunction(mainThread = true)
    public static String getName(VaultTile tile) { return tile.vaultName(); }

    @LuaFunction(mainThread = true)
    public static String getChannelName(VaultTile tile) { return tile.channelName(); }

    /** The Push / Pull card's power store. */
    @LuaFunction(mainThread = true)
    public static long getEnergy(VaultTile tile) { return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(VaultTile tile) { return tile.energy.getMaxOPStored(); }

    /** #677: the storage when its items may be read here ({@link VaultTile#computerReads}), else null. */
    private static VaultStorage contents(VaultTile tile) {
        VaultStorage s = tile.storageForAutomation();
        return s != null && tile.computerReads() ? s : null;
    }

    /** {slots, slotsUsed, items (total count)}; all 0 without access; slotsUsed and items 0 where items may not be read. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getFill(VaultTile tile) {
        VaultStorage s = tile.storageForAutomation(), in = contents(tile);
        Map<String, Object> m = new HashMap<>();
        m.put("slots", s == null ? 0 : s.size());
        m.put("slotsUsed", in == null ? 0 : in.usedSlots());
        m.put("items", in == null ? 0L : in.totalItems());
        return m;
    }

    /** Every kind of item on the channel, added up over its slots: {name = "minecraft:cobblestone", count = 12000}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getItems(VaultTile tile) {
        VaultStorage s = contents(tile);
        if (s == null) return List.of();
        Map<String, Long> totals = new LinkedHashMap<>();
        for (int i = 0; i < s.size(); i++) {
            ItemResource r = s.getResource(i);
            if (r.isEmpty()) continue;
            totals.merge(BuiltInRegistries.ITEM.getKey(r.getItem()).toString(), s.getAmountAsLong(i), Long::sum);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        totals.forEach((name, count) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("name", name);
            m.put("count", count);
            out.add(m);
        });
        return out;
    }

    /** How many of this item id the channel holds (0 without access). */
    @LuaFunction(mainThread = true)
    public static long getItemCount(VaultTile tile, String name) {
        VaultStorage s = contents(tile);
        if (s == null) return 0;
        long n = 0;
        for (int i = 0; i < s.size(); i++) {
            ItemResource r = s.getResource(i);
            if (!r.isEmpty() && BuiltInRegistries.ITEM.getKey(r.getItem()).toString().equals(name)) n += s.getAmountAsLong(i);
        }
        return n;
    }
}
