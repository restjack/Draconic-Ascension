package dev.restjack.draconicascension.sensor;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** CC: Tweaked peripheral "draconic_sensor" (job 09), read only: what it watches, the value and the redstone it gives. */
public class PeripheralSensor implements IPeripheral {
    private final SensorTile tile;

    public PeripheralSensor(SensorTile tile) {
        this.tile = tile;
    }

    @Override
    public String getType() {
        return "draconic_sensor";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PeripheralSensor o && o.tile == tile;
    }

    /** The redstone strength it gives now, 0..15 (after Invert). */
    @LuaFunction(mainThread = true)
    public final int getSignal() { return tile.output(); }

    /** The last reading: 1 / 0 for rain, thunder and time; a count; or an energy percent. */
    @LuaFunction(mainThread = true)
    public final long getValue() { return tile.value(); }

    /** "rain", "thunder", "time", "box", "ward" or "energy". */
    @LuaFunction(mainThread = true)
    public final String getWatch() { return SensorLogic.WATCH_KEYS[tile.watch()]; }

    /** "running", or why there is no reading ("no_ward", "no_core", "no_reactor", "no_channel", ...). */
    @LuaFunction(mainThread = true)
    public final String getStatus() { return tile.status(); }

    @LuaFunction(mainThread = true)
    public final String getTier() { return SensorLogic.TIER_NAMES[tile.tier()]; }

    /** Draconic and Chaotic: the last names found, newest first: {name = "Steve", time = game tick}. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getSeen() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SensorLogic.Seen s : tile.seen()) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", SensorTile.seenName(s.text(), s.literal()).getString());
            m.put("time", s.time());
            out.add(m);
        }
        return out;
    }
}
