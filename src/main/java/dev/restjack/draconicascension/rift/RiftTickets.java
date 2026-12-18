package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ward.WardTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

import java.util.ArrayList;

/**
 * Chunk loading for Rift crystals (#56): NeoForge tickets, owner = the crystal's position, its own chunk only, natural
 * spawning not forced. NeoForge saves the tickets, and on world load a crystal's ticket for its own chunk is KEPT (while
 * chunk loading is allowed in the config): an unloaded crystal never ticks, so it could not ask again after a restart.
 * Once its chunk is loaded the crystal re-checks payment and its owner's cap within a second, and lets go when it may
 * not keep it (broken, switched off, unpaid). Other saved tickets are dropped. A chunk a Ward Crystal already loads
 * costs nothing. The per-owner count ({@code HELD}) is rebuilt by the crystals and emptied when the server stops.
 */
public final class RiftTickets {
    private RiftTickets() {}

    public static final TicketController CONTROLLER = new TicketController(
            Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_crystal"), RiftTickets::validate);

    static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static void validate(ServerLevel level, TicketHelper helper) {
        // keep the crystal's own chunk only while it is still allowed; the crystal re-checks payment within a second
        for (var e : new ArrayList<>(helper.getBlockTickets().entrySet()))
            if (!RiftConfig.get().chunkLoading() || !e.getValue().normal().contains(ChunkPos.pack(e.getKey()))) helper.removeAllTickets(e.getKey());
    }

    public static void set(ServerLevel level, BlockPos owner, boolean on) {
        if (!on) release(level, owner);
        CONTROLLER.forceChunk(level, owner, owner.getX() >> 4, owner.getZ() >> 4, on, false);
    }

    /** Loaded chunks per crystal owner: owner -> (crystal "dim|pos" -> chunk "dim|chunk"). Rebuilt by the crystals each second. */
    private static final java.util.Map<java.util.UUID, java.util.Map<String, String>> HELD = new java.util.HashMap<>();

    /**
     * May the crystal at {@code pos} (owned by {@code owner}) keep its chunk loaded under the per-player cap (audit #10)?
     * Records it when yes; asked every second while the crystal wants its chunk.
     */
    public static boolean claim(java.util.UUID owner, ServerLevel level, BlockPos pos) {
        String dim = level.dimension().identifier().toString(), crystal = dim + "|" + pos.asLong(), chunk = dim + "|" + ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
        var mine = HELD.computeIfAbsent(owner == null ? new java.util.UUID(0, 0) : owner, k -> new java.util.HashMap<>());
        if (mine.containsKey(crystal)) return true;
        java.util.Set<String> chunks = new java.util.HashSet<>(mine.values());
        if (!RiftLogic.mayLoadChunk(chunks.size(), chunks.contains(chunk), RiftConfig.chunksPerPlayer())) return false;
        mine.put(crystal, chunk);
        return true;
    }

    /** The crystal at {@code pos} no longer holds its chunk (switched off, broken, unloaded). */
    public static void release(ServerLevel level, BlockPos pos) {
        String crystal = level.dimension().identifier().toString() + "|" + pos.asLong();
        for (var m : HELD.values()) m.remove(crystal);
    }

    /** #544 ({@code /da chunks}): a crystal that holds its chunk; {@code owner} null when nobody owns it. */
    public record Holder(@org.jetbrains.annotations.Nullable java.util.UUID owner, String dim, BlockPos pos) {}

    /** #544: every crystal that holds its chunk now, every level. */
    public static java.util.List<Holder> holders() {
        java.util.List<Holder> out = new java.util.ArrayList<>();
        java.util.UUID nobody = new java.util.UUID(0, 0);
        for (var e : HELD.entrySet())
            for (String crystal : e.getValue().keySet()) {
                int bar = crystal.lastIndexOf('|');
                if (bar < 0) continue;
                try {
                    out.add(new Holder(nobody.equals(e.getKey()) ? null : e.getKey(), crystal.substring(0, bar), BlockPos.of(Long.parseLong(crystal.substring(bar + 1)))));
                } catch (NumberFormatException ignored) {
                    // not a key claim() made
                }
            }
        return out;
    }

    /** Server stopped: the counts belong to that server (audit L28). */
    static void clear() {
        HELD.clear();
    }

    public static boolean wardHolds(ServerLevel level, BlockPos pos) {
        return WardTickets.holds(level, ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
    }
}
