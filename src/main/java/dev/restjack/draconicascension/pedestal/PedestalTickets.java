package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Loads a portal's destination (NeoForge tickets, one owner UUID per opening, {@code ticketRadius} chunks around the
 * point) while it loads and stays open, and {@code ticketLinger} ticks after it closes so arrivals find the chunk
 * ready. Portals close on a restart, so every saved ticket is dropped when a world loads.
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

    public static void load(ServerLevel level, UUID owner, int chunkX, int chunkZ, int radius, boolean on) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) CONTROLLER.forceChunk(level, owner, chunkX + x, chunkZ + z, on, true);
    }

    /** Tickets kept a little after their portal closed. */
    private record Linger(ServerLevel level, UUID owner, int x, int z, int radius, long until) {}

    private static final List<Linger> LINGER = new ArrayList<>();

    /** Releases the tickets {@code ticks} from now (0 = at once). */
    public static void release(ServerLevel level, UUID owner, int chunkX, int chunkZ, int radius, int ticks) {
        if (ticks <= 0) load(level, owner, chunkX, chunkZ, radius, false);
        else LINGER.add(new Linger(level, owner, chunkX, chunkZ, radius, level.getGameTime() + ticks));
    }

    /** Server tick: lets go of lingering tickets whose time is up. */
    static void tick() {
        if (LINGER.isEmpty()) return;
        for (Iterator<Linger> it = LINGER.iterator(); it.hasNext(); ) {
            Linger l = it.next();
            if (l.level.getGameTime() < l.until) continue;
            load(l.level, l.owner, l.x, l.z, l.radius, false);
            it.remove();
        }
    }

    static void clear() {
        LINGER.clear();
    }
}
