package dev.restjack.draconicascension.monitor;


import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * eli.8 Core Monitor (Round C): CC: Tweaked peripheral "draconic_monitor". Values are the monitor's last copy of the
 * core (updated every second while the core's chunk is loaded); isLoaded() says whether they are live. Energy is in OP
 * (= RF = FE). setActive needs the core loaded and works like the core's own button; computers skip the Monitor's
 * owner check, but #648: the Monitor's owner must still have access to the core (its claim).
 */
public class PeripheralCoreMonitor implements IPeripheral {
    private final TileCoreMonitor tile;

    public PeripheralCoreMonitor(TileCoreMonitor tile) {
        this.tile = tile;
    }

    @Override
    public String getType() {
        return "draconic_monitor";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PeripheralCoreMonitor o && o.tile == tile;
    }

    /** The panel that polls the core (only it has live numbers); a computer may touch any panel of the screen. */
    private TileCoreMonitor t() {
        return tile.getLevel() == null ? tile : tile.originPanel();
    }

    private void check() throws LuaException {
        if (t().switchedOff()) throw new LuaException("Energy Core watching is disabled in the server config");
        if (!t().isLinked()) throw new LuaException(t().watchesRift() ? "Monitor has no Rift channel" : (t().watchesReactor() ? "Monitor is not linked to a reactor" : "Monitor is not linked to a core"));
    }

    /** What the monitor watches (#107): "energy_core", "compact_core", "rift" or (#15) "reactor". */
    @LuaFunction(mainThread = true)
    public final String getWatch() {
        return CoreMonitorLogic.WATCH_IDS[t().watch()];
    }

    /** The Rift channel's name on a monitor set to Rift (#107), else nil. */
    @LuaFunction(mainThread = true)
    public final String getChannel() {
        return t().watchesRift() && t().isLinked() ? t().riftName.get() : null;
    }

    /**
     * #15: a monitor set to Reactor: its last reading (state, temperature in C, field, saturation and fuel conversion in
     * percent, generation and field input in OP/t), else nil.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getReactor() {
        if (!t().watchesReactor() || !t().isLinked()) return null;
        ReactorReading r = t().reactorNow();
        Map<String, Object> m = new HashMap<>();
        m.put("status", r.state().name().toLowerCase(Locale.ROOT));
        m.put("temperature", r.temperature());
        m.put("field", r.fieldPct());
        m.put("saturation", r.saturationPct());
        m.put("fuelConversion", r.fuelPct());
        m.put("generation", (long) r.generation());
        m.put("fieldInput", (long) r.fieldInput());
        m.put("loaded", t().loaded.get());
        return m;
    }

    @LuaFunction(mainThread = true)
    public final boolean isLinked() {
        return t().isLinked();
    }

    @LuaFunction(mainThread = true)
    public final boolean isLoaded() {
        return t().loaded.get();
    }

    @LuaFunction(mainThread = true)
    public final long getStored() throws LuaException { check(); return t().stored.get(); }

    @LuaFunction(mainThread = true)
    public final long getCapacity() throws LuaException { check(); return t().unlimited.get() ? -1 : t().capacity.get(); }

    @LuaFunction(mainThread = true)
    public final double getPercent() throws LuaException { check(); return t().fillPercent(); }

    @LuaFunction(mainThread = true)
    public final long getInput() throws LuaException { check(); return t().input.get(); }

    @LuaFunction(mainThread = true)
    public final long getOutput() throws LuaException { check(); return t().output.get(); }

    @LuaFunction(mainThread = true)
    public final long getNet() throws LuaException { check(); return t().input.get() - t().output.get(); }

    @LuaFunction(mainThread = true)
    public final int getTier() throws LuaException { check(); return t().tier.get(); }

    @LuaFunction(mainThread = true)
    public final boolean isActive() throws LuaException { check(); return t().coreActive.get(); }

    @LuaFunction(mainThread = true)
    public final boolean stabilizersValid() throws LuaException { check(); return t().stabilizersOk.get(); }

    /** Seconds until full (net > 0) or empty (net < 0); -1 if not changing, unlimited, or on a reactor monitor (#653). */
    @LuaFunction(mainThread = true)
    public final double getEta() throws LuaException {
        check();
        TileCoreMonitor m = t();
        return CoreMonitorLogic.eta(m.watch(), m.unlimited.get(), m.stored.get(), m.capacity.get(), m.input.get() - m.output.get());
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getLimits() throws LuaException {
        check();
        Map<String, Object> m = new HashMap<>();
        m.put("maxInput", t().limIn.get());
        m.put("maxOutput", t().limOut.get());
        m.put("reserve", (int) t().limReserve.get());
        return m;
    }

    /** Turns the core on or off. Returns true if it is now in the requested state. */
    @LuaFunction(mainThread = true)
    public final boolean setActive(boolean active) throws LuaException {
        check();
        TileEnergyCore core = t().findCore();
        if (core == null) throw new LuaException("Core is not loaded");
        // #648: a computer acts for the Monitor's owner, who must still have access to the core (its claim)
        if (!MonitorAccess.ownerMayChangeTarget(t())) throw new LuaException("The Monitor's owner has no access to this core");
        if (core.active.get() != active) core.toggleActivation();
        return core.active.get() == active;
    }
}
