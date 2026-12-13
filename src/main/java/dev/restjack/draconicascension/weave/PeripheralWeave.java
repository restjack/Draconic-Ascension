package dev.restjack.draconicascension.weave;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.world.item.DyeColor;

import java.util.HashMap;
import java.util.Map;

/**
 * CC: Tweaked peripheral "weave_crystal" (#80), read only in part 1: the network's colours and names. Writing a colour
 * from a computer ({@code setChannel}) is left for a later part (it needs a "computer" In source on the network).
 * #487: an I/O's Control (redstone control) can be read and set, as on its screen.
 */
public class PeripheralWeave implements IPeripheral {
    private final WeaveTile tile;

    public PeripheralWeave(WeaveTile tile) {
        this.tile = tile;
    }

    @Override
    public String getType() {
        return "weave_crystal";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PeripheralWeave o && o.tile == tile;
    }

    /** Every colour's strength on the network: {red = 15, blue = 0, ...} (dye names). */
    @LuaFunction(mainThread = true)
    public final Map<String, Integer> getChannels() {
        Map<String, Integer> out = new HashMap<>();
        for (DyeColor d : DyeColor.values()) out.put(d.getName(), tile.channels()[d.getId()]);
        return out;
    }

    /** One colour's strength, by dye name ("red"); -1 for an unknown name. */
    @LuaFunction(mainThread = true)
    public final int getChannel(String colour) {
        DyeColor d = DyeColor.byName(colour, null);
        return d == null ? -1 : tile.channels()[d.getId()];
    }

    /** The names given to the colours on this network: {red = "Doors", ...} (named colours only). */
    @LuaFunction(mainThread = true)
    public final Map<String, String> getNames() {
        Map<String, String> out = new HashMap<>();
        for (DyeColor d : DyeColor.values()) if (!tile.channelName(d.getId()).isEmpty()) out.put(d.getName(), tile.channelName(d.getId()));
        return out;
    }

    @LuaFunction(mainThread = true)
    public final String getNetworkName() {
        return tile.networkName();
    }

    @LuaFunction(mainThread = true)
    public final String getTier() {
        return WeaveLogic.TIER_NAMES[tile.tier()];
    }

    /** #487: an I/O's Control: "always_on", "with_signal", "without_signal" or "always_off" (a Relay: always_on). */
    @LuaFunction(mainThread = true)
    public final String getRedstoneMode() {
        return ComputerAccess.redstoneName(tile.redstone());
    }

    /** #487: sets an I/O's Control (always_off pauses its items, fluids and energy). Fails on a Relay or an I/O no player owns. */
    @LuaFunction(mainThread = true)
    public final void setRedstoneMode(String mode) throws LuaException {
        String error = tile.computerRedstone(mode);
        if (error != null) throw new LuaException(error);
    }
}
