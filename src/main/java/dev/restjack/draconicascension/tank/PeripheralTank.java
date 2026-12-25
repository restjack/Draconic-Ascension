package dev.restjack.draconicascension.tank;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked generic peripheral "rift_tank" (#460), read only: state, the channel's fluids and liquid XP, and the
 * tank's power store. It reads the channel the way pipes do, as the tank's owner ({@link TankTile#ownerOk}): when the
 * owner may not use the key (a Team tank whose owner left the team) it sees no fluids. A Personal or Team tank with no
 * side set Out or Both shows its slots as empty, their number and size only (#677), as its sides do. Moving fluid stays with pipes
 * and the screen. Energy is in OP. Registered by DAComputers.registerSources only when computercraft is installed.
 */
public class PeripheralTank implements GenericPeripheral {
    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:rift_tank";
    }

    /** The peripheral type scripts see ("rift_tank"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("rift_tank");
    }

    /** The channel, looked up only (a computer never makes one). */
    private static TankChannels.Channel channel(TankTile tile) {
        String k = tile.channelKey();
        if (k == null || !(tile.getLevel() instanceof ServerLevel sl)) return null;
        return TankChannels.get(sl.getServer()).find(k);
    }

    /** The channel when the owner may read it, else null. */
    private static TankChannels.Channel readable(TankTile tile) {
        TankChannels.Channel ch = channel(tile);
        return ch != null && tile.ownerOk() ? ch : null;
    }

    /** #677: the channel when its fluids may be read here (see {@link TankTile#computerReads}), else null. */
    private static TankChannels.Channel contents(TankTile tile) {
        TankChannels.Channel ch = readable(tile);
        return ch != null && tile.computerReads() ? ch : null;
    }

    /** "ready", "not_linked", "no_power", "full", "owner_left", "disabled" or "idle". */
    @LuaFunction(mainThread = true)
    public static String getState(TankTile tile) {
        int s = tile.status(channel(tile));
        return s >= 0 && s < TankLogic.STATUS_KEYS.length ? TankLogic.STATUS_KEYS[s] : "idle";
    }

    @LuaFunction(mainThread = true)
    public static String getTier(TankTile tile) { return TankLogic.TIER_NAMES[tile.tier()]; }

    /** The three colours as words ("Red Blue Green"), or "Not linked". */
    @LuaFunction(mainThread = true)
    public static String getChannelName(TankTile tile) { return tile.channelName(); }

    /** The tank's power store (Push / Pull card, other-dimension cost). */
    @LuaFunction(mainThread = true)
    public static long getEnergy(TankTile tile) { return tile.opStorage.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(TankTile tile) { return tile.opStorage.getMaxOPStored(); }

    /** Every slot that holds fluid: {slot, name = "minecraft:water", amount (mB)}; empty without access. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getFluids(TankTile tile) {
        TankChannels.Channel ch = contents(tile);
        List<Map<String, Object>> out = new ArrayList<>();
        if (ch == null) return out;
        for (int i = 0; i < ch.store.size(); i++) {
            TankStore.Slot<FluidResource> s = ch.store.slot(i);
            if (s.fluid == null || s.fluid.isEmpty() || s.amount <= 0 || s.raw != null) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("slot", i + 1);
            m.put("name", BuiltInRegistries.FLUID.getKey(s.fluid.getFluid()).toString());
            m.put("amount", s.amount);
            out.add(m);
        }
        return out;
    }

    /**
     * {slots, slotCapacity (mB), used (mB), capacity (mB), xp (liquid XP points)}; all 0 without access; used and xp
     * 0 where the fluids may not be read (#677).
     */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getFill(TankTile tile) {
        TankChannels.Channel ch = readable(tile), in = contents(tile);
        Map<String, Object> m = new HashMap<>();
        m.put("slots", ch == null ? 0 : ch.store.size());
        m.put("slotCapacity", ch == null ? 0L : ch.store.capacity());
        m.put("used", in == null ? 0L : in.store.used());
        m.put("capacity", ch == null ? 0L : ch.store.total());
        m.put("xp", in == null ? 0L : in.xp);
        return m;
    }
}
