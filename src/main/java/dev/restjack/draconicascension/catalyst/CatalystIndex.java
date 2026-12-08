package dev.restjack.draconicascension.catalyst;

import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Every loaded Crystal Network Monitor on the server (#10), for the Network Map. Tiles add themselves when they load and
 * remove themselves when their chunk unloads or they break (the {@code WardIndex} pattern), so nothing ever scans the
 * world and a Monitor in an unloaded chunk is not listed. Server thread only; cleared when the server stops.
 */
public final class CatalystIndex {
    private CatalystIndex() {}

    private static final Set<CatalystTile> TILES = Collections.newSetFromMap(new IdentityHashMap<>());

    static void add(CatalystTile tile) {
        if (tile.getLevel() instanceof ServerLevel) TILES.add(tile);
    }

    static void remove(CatalystTile tile) {
        TILES.remove(tile);
    }

    /** A copy of every indexed Monitor (any level). */
    public static List<CatalystTile> all() {
        return new ArrayList<>(TILES);
    }

    public static int size() {
        return TILES.size();
    }

    public static void clear() {
        TILES.clear();
    }
}
