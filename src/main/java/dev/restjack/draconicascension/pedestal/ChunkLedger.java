package dev.restjack.draconicascension.pedestal;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Audit M7: how many chunks the portal tickets ({@link PedestalTickets}) hold, per owner and server-wide. Pure Java so the
 * counting has a unit test (PedestalLogicTest). Kept per ticket, so adding or removing the same ticket twice changes
 * nothing and the counts can't drift. A lingering ticket (its portal closed, the chunks still loaded for a moment)
 * stays counted until it is really let go.
 */
public final class ChunkLedger {
    /** The owner bucket for a ticket nobody owns (a pedestal with no owner, opened by nobody). */
    public static final UUID NOBODY = new UUID(0, 0);

    private record Held(UUID owner, int chunks) {}

    private final Map<UUID, Held> held = new HashMap<>();
    private final Map<UUID, Integer> perOwner = new HashMap<>();
    private long total;

    /** Counts a ticket. False (and nothing counted) when the ticket is already counted or holds no chunks. */
    public boolean add(UUID ticket, UUID owner, int chunks) {
        if (ticket == null || chunks <= 0 || held.containsKey(ticket)) return false;
        UUID o = owner == null ? NOBODY : owner;
        held.put(ticket, new Held(o, chunks));
        perOwner.merge(o, chunks, Integer::sum);
        total += chunks;
        return true;
    }

    /** Stops counting a ticket. False when it wasn't counted. */
    public boolean remove(UUID ticket) {
        Held h = ticket == null ? null : held.remove(ticket);
        if (h == null) return false;
        int left = perOwner.getOrDefault(h.owner, 0) - h.chunks;
        if (left <= 0) perOwner.remove(h.owner);
        else perOwner.put(h.owner, left);
        total -= h.chunks;
        return true;
    }

    /** Chunks held for this owner (null = {@link #NOBODY}). */
    public int owner(UUID owner) {
        return perOwner.getOrDefault(owner == null ? NOBODY : owner, 0);
    }

    public long total() {
        return total;
    }

    public int tickets() {
        return held.size();
    }

    public void clear() {
        held.clear();
        perOwner.clear();
        total = 0;
    }
}
