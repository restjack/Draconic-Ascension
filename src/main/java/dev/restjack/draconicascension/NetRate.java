package dev.restjack.draconicascension;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player rate limit for screen reads (audit L7): one answer per player and key per interval of server ticks.
 * A key names the request and the block (for example {@code "ward_map@<pos>"}), so two Catalysts in view are not
 * limited against each other. Screens poll every 10 ticks, so a dropped read is answered by the next poll.
 * No Minecraft types, so the unit test can load it. {@link #SERVER} is the server's table (cleared on logout and stop).
 */
public final class NetRate {
    /** Screen state ("get"): once per 5 ticks. */
    public static final int GET = 5;
    /** The Ward Crystal's chunk map (up to 400 KB): once per 40 ticks. */
    public static final int MAP = 40;
    /** Past this many keys a player's old entries are swept. */
    private static final int SWEEP_AT = 64;

    public static final NetRate SERVER = new NetRate();

    private final Map<UUID, Map<String, Long>> last = new HashMap<>();

    /** True (and stamped) when {@code key} was not answered for this player in the last {@code interval} ticks. */
    public synchronized boolean allow(UUID player, String key, long now, int interval) {
        Map<String, Long> m = last.computeIfAbsent(player, p -> new HashMap<>());
        Long t = m.get(key);
        if (t != null && now - t < interval && now >= t) return false; // now < t: the clock went back (new server), allow
        if (m.size() >= SWEEP_AT) {
            for (Iterator<Long> it = m.values().iterator(); it.hasNext(); ) {
                long v = it.next();
                if (now - v >= MAP || now < v) it.remove();
            }
        }
        m.put(key, now);
        return true;
    }

    public synchronized void forget(UUID player) {
        last.remove(player);
    }

    public synchronized void clear() {
        last.clear();
    }

    synchronized int keys(UUID player) {
        Map<String, Long> m = last.get(player);
        return m == null ? 0 : m.size();
    }
}
