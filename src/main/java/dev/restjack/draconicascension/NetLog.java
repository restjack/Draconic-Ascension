package dev.restjack.draconicascension;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One warning per player per 10 s for a screen packet the server could not use, with the payload's length only (audit
 * 2026-11-28 #17): a client sending bad packets in a loop cannot flood the log.
 */
public final class NetLog {
    private NetLog() {}

    private static final long QUIET_MS = 10_000;
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    public static void bad(String what, ServerPlayer player, String payload, Exception e) {
        long now = System.currentTimeMillis();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < QUIET_MS) return;
        LAST.put(player.getUUID(), now);
        DraconicAscension.LOG.warn("{} from {} failed ({} chars): {}", what, player.getGameProfile().name(), payload.length(), String.valueOf(e));
    }
}
