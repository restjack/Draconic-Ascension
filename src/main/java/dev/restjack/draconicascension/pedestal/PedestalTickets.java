package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Loads a portal's destination (NeoForge tickets, one owner UUID per opening, {@code ticketRadius} chunks around the
 * point) while it loads and stays open, and {@code ticketLinger} ticks after it closes so arrivals find the chunk
 * ready. Portals close on a restart, so every saved ticket is dropped when a world loads.
 * <p>
 * Audit M7: every ticket is counted in a {@link ChunkLedger} per owner (the player who opened it, else the pedestal's
 * owner) and server-wide, lingering ones included, and a new portal over {@code maxLoadedChunksPerPlayer} or
 * {@code maxLoadedChunksServer} is refused ({@link #capWhy}). A ticket leaves the count when it is really let go (at
 * once, or when its linger ends), and the count is emptied with the saved tickets on server stop, so it can't drift.
 */
public final class PedestalTickets {
    private PedestalTickets() {}

    public static final TicketController CONTROLLER = new TicketController(
            Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "dislocator_pedestal"), PedestalTickets::validate);

    static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static void validate(ServerLevel level, TicketHelper helper) {
        for (UUID owner : new ArrayList<>(helper.getEntityTickets().keySet())) helper.removeAllTickets(owner);
        for (var pos : new ArrayList<>(helper.getBlockTickets().keySet())) helper.removeAllTickets(pos);
    }

    private static final ChunkLedger LEDGER = new ChunkLedger();

    /**
     * Loads the chunks around a portal's destination under {@code ticket}, counted for {@code owner} (the player who
     * opened it, else the pedestal's owner; null = nobody). Check {@link #capWhy} first.
     */
    public static void hold(ServerLevel level, UUID ticket, @Nullable UUID owner, int chunkX, int chunkZ, int radius) {
        LEDGER.add(ticket, owner, PedestalLogic.chunksFor(radius));
        force(level, ticket, chunkX, chunkZ, radius, true);
    }

    /** Null when {@code owner} may load one more portal's chunks, else "chunk_cap" (audit M7). */
    public static @Nullable String capWhy(@Nullable UUID owner, int radius) {
        String why = PedestalLogic.chunkCap(LEDGER.owner(owner), LEDGER.total(), PedestalLogic.chunksFor(radius),
                PedestalConfig.maxChunksPerPlayer(), PedestalConfig.maxChunksServer());
        if (why != null) DraconicAscension.LOG.info("Portal refused: chunk cap ({} held by that player, {} server-wide; caps {} and {})",
                LEDGER.owner(owner), LEDGER.total(), PedestalConfig.maxChunksPerPlayer(), PedestalConfig.maxChunksServer());
        return why;
    }

    /** Chunks held now: for one owner, and server-wide (lingering tickets included). */
    public static int heldBy(@Nullable UUID owner) {
        return LEDGER.owner(owner);
    }

    /** Stops counting a ticket without touching chunks (its level is gone). */
    public static void forget(UUID ticket) {
        LEDGER.remove(ticket);
    }

    public static long heldTotal() {
        return LEDGER.total();
    }

    private static void force(ServerLevel level, UUID ticket, int chunkX, int chunkZ, int radius, boolean on) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) CONTROLLER.forceChunk(level, ticket, chunkX + x, chunkZ + z, on, true);
    }

    /** Tickets kept a little after their portal closed. */
    private record Linger(ServerLevel level, UUID owner, int x, int z, int radius, long until) {}

    private static final List<Linger> LINGER = new ArrayList<>();

    /** Releases the tickets {@code ticks} from now (0 = at once). */
    public static void release(ServerLevel level, UUID owner, int chunkX, int chunkZ, int radius, int ticks) {
        if (ticks <= 0) {
            force(level, owner, chunkX, chunkZ, radius, false);
            LEDGER.remove(owner);
        } else LINGER.add(new Linger(level, owner, chunkX, chunkZ, radius, level.getGameTime() + ticks));
    }

    /** Server tick: lets go of lingering tickets whose time is up. */
    static void tick() {
        if (LINGER.isEmpty()) return;
        for (Iterator<Linger> it = LINGER.iterator(); it.hasNext(); ) {
            Linger l = it.next();
            if (l.level.getGameTime() < l.until) continue;
            force(l.level, l.owner, l.x, l.z, l.radius, false);
            LEDGER.remove(l.owner);
            it.remove();
        }
    }

    /** Server stop: the saved tickets are dropped at the next load, so the counts start again from nothing. */
    static void clear() {
        LINGER.clear();
        LEDGER.clear();
    }
}
