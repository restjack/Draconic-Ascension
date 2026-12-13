package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.blocks.TileBCore;

/**
 * Signal recheck (#488): Brandon's Core reads a machine's redstone signal only when a neighbour changes. A machine
 * placed next to a lit lever or a redstone block (or one whose item still carried the signal it had when it was
 * broken) kept the wrong signal until the next neighbour change: it ran while its Control tab and panel said "Waiting
 * for redstone", or the other way round. The Brandon's Core machines with the shared Control (Compact Generator, Mob
 * Grinder, Repair Station, Enchanter, Soul Spawner) read it again on their first server tick and then once a second,
 * through {@link #tick}. The Fusion Conductor keeps its own signal and reads it the same way.
 */
public final class SignalRecheck {
    private SignalRecheck() {}

    /** Ticks between two reads of the signal. */
    public static final int EVERY = 20;

    /**
     * Call from the tile's server tick with its "read once" flag: on the first tick, then every {@link #EVERY}
     * ticks, it runs Brandon's Core's own neighbour check (which only acts when the signal changed).
     * Returns the new flag (always true).
     */
    public static boolean tick(TileBCore tile, boolean done) {
        if (!done || tile.onInterval(EVERY)) tile.onNeighborChange(tile.getBlockPos());
        return true;
    }
}
