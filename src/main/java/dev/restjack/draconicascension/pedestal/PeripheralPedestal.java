package dev.restjack.draconicascension.pedestal;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CC: Tweaked peripheral "dislocator_pedestal". A computer acts as the pedestal's owner: it may open any point on a
 * spot. Energy is in OP. Only loaded when computercraft is installed (DAComputers).
 */
public class PeripheralPedestal implements IPeripheral {
    private final PedestalTile tile;

    public PeripheralPedestal(PedestalTile tile) {
        this.tile = tile;
    }

    @Override
    public String getType() {
        return "dislocator_pedestal";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PeripheralPedestal o && o.tile == tile;
    }

    /** Every saved point: name, x, y, z, dimension, spot (1-based, 0 = not on a spot), cost (OP). */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getPoints() {
        List<Map<String, Object>> out = new ArrayList<>();
        PedestalData.Entry e = tile.entry();
        if (e == null) return out;
        for (PedestalPoint p : e.points) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", p.name);
            m.put("x", p.bx());
            m.put("y", p.by());
            m.put("z", p.bz());
            m.put("dimension", p.dim);
            int s = e.spotOf(p.id);
            m.put("spot", s >= 0 && s < tile.spotCount() ? s + 1 : 0);
            m.put("cost", tile.cost(p));
            out.add(m);
        }
        return out;
    }

    /** Each spot: spot (1-based), point name ("" = empty), state ("idle", "loading", "open", "closing"), returnPortal. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getSpots() {
        return tile.spotInfo();
    }

    /** Opens the point with this name (it must be on a spot, or One portal must be on). Returns true, or false + reason. */
    @LuaFunction(mainThread = true)
    public final Object[] open(String name) {
        return result(tile.computerOpen(name));
    }

    /** Opens spot n (1-based). Returns true, or false + reason. */
    @LuaFunction(mainThread = true)
    public final Object[] openSpot(int spot) throws LuaException {
        if (spot < 1 || spot > tile.spotCount()) throw new LuaException("Spot must be 1 to " + tile.spotCount());
        return result(tile.computerOpenSpot(spot - 1));
    }

    /** Closes every portal this pedestal opened (spot n only, when given). */
    @LuaFunction(mainThread = true)
    public final void close(java.util.Optional<Integer> spot) {
        if (spot.isPresent()) tile.closeSpot(spot.get() - 1);
        else tile.closeAll();
    }

    @LuaFunction(mainThread = true)
    public final long getEnergy() {
        return tile.opStorage.getOPStored();
    }

    @LuaFunction(mainThread = true)
    public final long getMaxEnergy() {
        return tile.opStorage.getMaxOPStored();
    }

    /** "idle", "loading" or "open". */
    @LuaFunction(mainThread = true)
    public final String status() {
        return tile.status();
    }

    private static Object[] result(String error) {
        return error == null ? new Object[]{true} : new Object[]{false, error};
    }
}
