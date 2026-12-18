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
 * or when allowChunkLoading is off, and the chunks over maxLoadedChunksServer (#165; a lowered cap is also met within a
 * second while the server runs). The crystal reconciles its set once its chunk is loaded again.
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
        int cap = Config.ward().serverLoadedCap();
        for (var e : new ArrayList<>(helper.getBlockTickets().entrySet())) {
            BlockPos owner = e.getKey();
            boolean ownChunk = e.getValue().normal().contains(ChunkPos.pack(owner)) || e.getValue().naturalSpawning().contains(ChunkPos.pack(owner));
            if (!allowed || !ownChunk) {
                helper.removeAllTickets(owner);
                DraconicAscension.LOG.info("Ward Crystal at {}: dropped saved chunk tickets ({})", owner, allowed ? "own chunk not loaded" : "chunk loading off in config");
                continue;
            }
            LongSet saved = new LongOpenHashSet(e.getValue().normal());
            saved.addAll(e.getValue().naturalSpawning());
            // #165: within maxLoadedChunksServer (it may have been lowered since the save); the own chunk first
            LongSet keep = keepWithinCap(ChunkPos.pack(owner), saved, serverUsed(), cap);
            for (long c : saved.toLongArray()) {
                if (keep.contains(c)) continue;
                helper.removeTicket(owner, c, false);
                helper.removeTicket(owner, c, true);
            }
            if (keep.size() < saved.size())
                DraconicAscension.LOG.info("Ward Crystal at {}: let go of {} saved chunk(s) over the server cap of {}", owner, saved.size() - keep.size(), cap);
            if (!keep.isEmpty()) HELD.computeIfAbsent(level, l -> new HashMap<>()).put(owner.immutable(), keep);
        }
    }

    /**
     * #165: which of a crystal's saved chunks it may keep when {@code used} chunks are already held server-wide: its own
     * chunk first, then the rest (in a fixed order), until the server cap is reached.
     */
    public static LongSet keepWithinCap(long own, LongSet saved, int used, int cap) {
        LongSet keep = new LongOpenHashSet();
        if (saved.contains(own) && used < cap) keep.add(own);
        long[] rest = saved.toLongArray();
        java.util.Arrays.sort(rest);
        for (long c : rest) {
            if (used + keep.size() >= cap) break;
            keep.add(c);
        }
        return keep;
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
        return sync(level, owner, wanted, Config.ward().serverLoadedCap());
    }

    /** {@link #sync(ServerLevel, BlockPos, long[])} with the server cap given (GameTests). */
    public static int sync(ServerLevel level, BlockPos owner, long[] wanted, int cap) {
        var perLevel = HELD.computeIfAbsent(level, l -> new HashMap<>());
        LongSet held = perLevel.computeIfAbsent(owner.immutable(), p -> new LongOpenHashSet());
        LongSet want = new LongOpenHashSet(wanted);
        for (long c : held.toLongArray()) {
            if (want.contains(c)) continue;
            CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), false, false);
            held.remove(c);
        }
        // #165: the cap was lowered under what wards hold: this crystal lets go of its chunks, extra ones first (wanted
        // lists the own chunk first), until the server is back at the cap. Each crystal does this on its next second.
        for (int i = wanted.length - 1; i >= 0 && serverUsed() > cap; i--) {
            long c = wanted[i];
            if (!held.remove(c)) continue;
            CONTROLLER.forceChunk(level, owner, ChunkPos.getX(c), ChunkPos.getZ(c), false, false);
        }
        int refused = 0;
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

    /** #544 ({@code /da chunks}): every Ward Crystal in this level that holds chunks, and how many (a copy). */
    public static Map<BlockPos, Integer> holders(ServerLevel level) {
        Map<BlockPos, Integer> out = new HashMap<>();
        var m = HELD.get(level);
        if (m != null) m.forEach((pos, s) -> out.put(pos, s.size()));
        return out;
    }

    public static void clear() {
        HELD.clear();
    }
}
