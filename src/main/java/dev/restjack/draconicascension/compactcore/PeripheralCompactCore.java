package dev.restjack.draconicascension.compactcore;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.Direction;

import java.util.HashMap;
import java.util.Map;

/** CC: Tweaked peripheral "compact_energy_core" (#59): energy, flow and face modes. Energy is in OP. */
public class PeripheralCompactCore implements IPeripheral {
    private static final String[] SIDES = {"input", "output", "off"};
    private final CompactCoreTile tile;

    public PeripheralCompactCore(CompactCoreTile tile) {
        this.tile = tile;
    }

    @Override
    public String getType() {
        return "compact_energy_core";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PeripheralCompactCore o && o.tile == tile;
    }

    @LuaFunction(mainThread = true)
    public final long getEnergy() { return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public final long getEnergyCapacity() { return tile.energy.getMaxOPStored(); }

    @LuaFunction(mainThread = true)
    public final long getInputRate() { return tile.inPerTick(); }

    @LuaFunction(mainThread = true)
    public final long getOutputRate() { return tile.outPerTick(); }

    @LuaFunction(mainThread = true)
    public final long getMaxRate() { return CompactCoreTile.rate(tile.tier()); }

    @LuaFunction(mainThread = true)
    public final String getTier() { return dev.restjack.draconicascension.gadget.GadgetConfig.CORE_TIERS[tile.tier()]; }

    /** {down = "input", up = "output", north = "off", ...} */
    @LuaFunction(mainThread = true)
    public final Map<String, String> getSides() {
        Map<String, String> m = new HashMap<>();
        for (Direction d : Direction.values()) m.put(d.getSerializedName(), SIDES[tile.side(d)]);
        return m;
    }

    @LuaFunction(mainThread = true)
    public final void setSide(String face, String mode) throws LuaException {
        Direction d = Direction.byName(face.toLowerCase(java.util.Locale.ROOT));
        if (d == null) throw new LuaException("Face must be down, up, north, south, west or east");
        for (int i = 0; i < SIDES.length; i++) if (SIDES[i].equalsIgnoreCase(mode)) {
            tile.setSide(d, i);
            return;
        }
        throw new LuaException("Mode must be input, output or off");
    }
}
