package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.DraconicAscension;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The ONLY way a ward keeps chunks loaded: NeoForge's ticket controller, owner = the crystal's block position, natural
 * spawning NOT forced (a loaded chunk without a player stays spawn-free). Tickets are saved by NeoForge; on world load
 * the callback drops every owner that is not loading its own chunk (the crystal is gone or loading was switched off)
 * or when allowChunkLoading is off. The crystal reconciles its set once its chunk is loaded again.
 */
public final class WardTickets {
    private WardTickets() {}

    public static final TicketController CONTROLLER = new TicketController(
            Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "ward_crystal"), WardTickets::validate);

    /** Chunks each crystal holds right now, per level (server cap counts all of them). */
    private static final Map<ServerLevel, Map<BlockPos, LongSet>> HELD = new IdentityHashMap<>();

    static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static void validate(ServerLevel level, TicketHelper helper) {
        boolean allowed = Config.ward().loadingAllowed();
        for (var e : new ArrayList<>(helper.getBlockTickets().entrySet())) {
            BlockPos owner = e.getKey();
            boolean ownChunk = e.getValue().normal().contains(ChunkPos.pack(owner)) || e.getValue().naturalSpawning().contains(ChunkPos.pack(owner));
            if (!allowed || !ownChunk) {
                helper.removeAllTickets(owner);
                DraconicAscension.LOG.info("Ward Crystal at {}: dropped saved chunk tickets ({})", owner, allowed ? "own chunk not loaded" : "chunk loading off in config");
            } else {
                LongSet held = new LongOpenHashSet(e.getValue().normal());
                held.addAll(e.getValue().naturalSpawning());
                HELD.computeIfAbsent(level, l -> new HashMap<>()).put(owner.immutable(), held);
            }
        }
    }

    /** Chunks all wards hold, every level. */
    public static int serverUsed() {
        int n = 0;
        for (var m : HELD.values()) for (LongSet s : m.values()) n += s.size();
        return n;
    }

    public static int heldBy(ServerLevel level, BlockPos owner) {
        var m = HELD.get(level);
        LongSet s = m == null ? null : m.get(owner);
        return s == null ? 0 : s.size();
    }

    /**
     * Make the crystal hold exactly {@code wanted} (absolute chunk keys, own chunk first), within the server cap.
     * Returns how many wanted chunks could not be loaded because of the cap.
     */
    public static int sync(ServerLevel level, BlockPos owner, long[] wanted) {
        var perLevel = HELD.computeIfAbsent(level, l -> new HashMap<>());
        LongSet held = perLevel.computeIfAbsent(owner.immutable(), p -> new LongOpenHashSet());
        LongSet want = new LongOpenHashSet(wanted);
        for (long c : held.toLongArray()) {
            if (want.contains(c)) continue;
            CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), false, false);
            held.remove(c);
        }
        int refused = 0, cap = Config.ward().serverLoadedCap();
        for (long c : wanted) {
            if (held.contains(c)) continue;
            if (serverUsed() >= cap) {
                refused++;
                continue;
            }
            CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), true, false);
            held.add(c);
        }
        if (held.isEmpty()) perLevel.remove(owner);
        return refused;
    }

    /** Does any Ward Crystal keep this chunk loaded? (Rift crystals then load it for free, DA 1.4.0.) */
    public static boolean holds(ServerLevel level, long chunk) {
        var m = HELD.get(level);
        if (m != null) for (LongSet s : m.values()) if (s.contains(chunk)) return true;
        return false;
    }

    public static void releaseAll(ServerLevel level, BlockPos owner) {
        sync(level, owner, new long[0]);
    }

    public static void clear() {
        HELD.clear();
    }
}
