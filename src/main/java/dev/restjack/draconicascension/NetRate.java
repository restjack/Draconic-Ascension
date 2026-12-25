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
    /** Real screen edits: at most {@link #EDITS} per player and block in each {@link #EDIT_WINDOW} ticks (20 a second). */
    public static final int EDITS = 20, EDIT_WINDOW = 20;
    /** Past this many keys a player's old entries are swept. */
    private static final int SWEEP_AT = 64;

    public static final NetRate SERVER = new NetRate();

    private final Map<UUID, Map<String, Long>> last = new HashMap<>();
    /** Per player and key: {window start, count}. */
    private final Map<UUID, Map<String, long[]>> counts = new HashMap<>();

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

    /** True (and counted) while {@code key} was allowed fewer than {@code max} times for this player in the current window. */
    public synchronized boolean allowCount(UUID player, String key, long now, int window, int max) {
        Map<String, long[]> m = counts.computeIfAbsent(player, p -> new HashMap<>());
        long[] c = m.get(key);
        if (c == null || now - c[0] >= window || now < c[0]) { // a new window (now < start: the clock went back)
            if (c == null && m.size() >= SWEEP_AT) m.values().removeIf(v -> now - v[0] >= window || now < v[0]);
            m.put(key, new long[]{now, 1});
            return true;
        }
        if (c[1] >= max) return false;
        c[1]++;
        return true;
    }

    /** What a screen request gets: dropped, answered with the state only, or handled and answered. */
    public enum Step { DROP, ANSWER, ACT }

    /**
     * A screen request: a "get" is handled when the read limit allows it; an action the screen does not know is dropped;
     * one from a player who may not change the block changes nothing and is answered only as a "get" would be; a real
     * edit is handled within the edit limit.
     */
    public static Step step(boolean get, boolean known, boolean mayChange, java.util.function.BooleanSupplier getOk, java.util.function.BooleanSupplier editOk) {
        if (get) return getOk.getAsBoolean() ? Step.ACT : Step.DROP;
        if (!known) return Step.DROP;
        if (!mayChange) return getOk.getAsBoolean() ? Step.ANSWER : Step.DROP;
        return editOk.getAsBoolean() ? Step.ACT : Step.DROP;
    }

    public synchronized void forget(UUID player) {
        last.remove(player);
        counts.remove(player);
    }

    public synchronized void clear() {
        last.clear();
        counts.clear();
    }

    synchronized int keys(UUID player) {
        Map<String, Long> m = last.get(player);
        return m == null ? 0 : m.size();
    }
}
