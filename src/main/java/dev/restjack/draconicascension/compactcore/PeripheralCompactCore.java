package dev.restjack.draconicascension.compactcore;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import net.minecraft.core.Direction;

import java.util.HashMap;
import java.util.Map;

/**
 * CC: Tweaked peripheral "compact_energy_core" (#59): energy, flow and face modes. Energy is in OP. Since #463 a
 * generic source, so CC's own energy_storage methods stay on the block. Registered by DAComputers.registerSources only
 * when computercraft is installed. #494: setSide is refused on a core no player owns ({@link ComputerAccess}).
 */
public class PeripheralCompactCore implements GenericPeripheral {
    private static final String[] SIDES = {"input", "output", "off"};

    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:compact_energy_core";
    }

    /** The peripheral type scripts see ("compact_energy_core"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("compact_energy_core");
    }

    @LuaFunction(mainThread = true)
    public static long getEnergy(CompactCoreTile tile) { return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(CompactCoreTile tile) { return tile.energy.getMaxOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getInputRate(CompactCoreTile tile) { return tile.inPerTick(); }

    @LuaFunction(mainThread = true)
    public static long getOutputRate(CompactCoreTile tile) { return tile.outPerTick(); }

    @LuaFunction(mainThread = true)
    public static long getMaxRate(CompactCoreTile tile) { return CompactCoreTile.rate(tile.tier()); }

    @LuaFunction(mainThread = true)
    public static String getTier(CompactCoreTile tile) { return dev.restjack.draconicascension.gadget.GadgetConfig.CORE_TIERS[tile.tier()]; }

    /** {down = "input", up = "output", north = "off", ...} */
    @LuaFunction(mainThread = true)
    public static Map<String, String> getSides(CompactCoreTile tile) {
        Map<String, String> m = new HashMap<>();
        for (Direction d : Direction.values()) m.put(d.getSerializedName(), SIDES[tile.side(d)]);
        return m;
    }

    @LuaFunction(mainThread = true)
    public static void setSide(CompactCoreTile tile, String face, String mode) throws LuaException {
        owned(tile);
        Direction d = Direction.byName(face.toLowerCase(java.util.Locale.ROOT));
        if (d == null) throw new LuaException("Face must be down, up, north, south, west or east");
        for (int i = 0; i < SIDES.length; i++) if (SIDES[i].equalsIgnoreCase(mode)) {
            tile.setSide(d, i);
            return;
        }
        throw new LuaException("Mode must be input, output or off");
    }

    /** #494: a computer only changes a core a player owns (the rule the #460 peripherals follow). */
    private static void owned(CompactCoreTile tile) throws LuaException {
        String error = ComputerAccess.ownerError(tile.accessOwner());
        if (error != null) throw new LuaException(error);
    }
}
