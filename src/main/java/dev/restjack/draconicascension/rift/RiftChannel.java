package dev.restjack.draconicascension.rift;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One channel (#8), saved on the server in {@link RiftData}, never in a block. Settings, members and roles (#29), the
 * log (#30), the Key code (#31) and the list of every crystal / device that joined it, loaded or not (#19). Runtime
 * numbers (flow, history, signal) live here too but are not saved.
 */
public final class RiftChannel {
    public final UUID id;
    public String name;
    public int colour, icon;
    public UUID owner;
    public String ownerName;
    /** Owning team id (#8 "owned by a player or a team"); null for a player channel. */
    public UUID team;
    public String teamName = "";
    public int visibility = RiftLogic.VIS_PRIVATE;
    public int balance = RiftLogic.BAL_PRIORITY;
    /** Keys carry this; "revoke all keys" picks a new one (#31). */
    public long keyCode;
    public final Map<UUID, RiftLogic.Role> roles = new LinkedHashMap<>();
    public final Map<UUID, String> names = new LinkedHashMap<>();
    /** Players who joined with a Key (#31); "revoke all keys" removes them with the code. */
    public final java.util.Set<UUID> keyJoined = new java.util.LinkedHashSet<>();
    public final Deque<String> log = new ArrayDeque<>();
    /** Every member block: "dim|x|y|z" to what it is. Online state is the engine's (loaded tiles only). */
    public final Map<String, Member> members = new LinkedHashMap<>();
    public long created;

    // runtime (not saved)
    public long flowIn, flowOut, feesPaid, secIn, secOut, secFee;
    public long[] histIn = new long[60], histOut = new long[60];
    public int rr, idle, signal, nanosAvg;
    public boolean hadSource, hadPower;

    /** A crystal or device on the channel. {@code enabled}: the remote on/off from the network page (#39). */
    public static final class Member {
        public String dim;
        public long pos;
        public int kind, tier, mode;
        public String ownerName = "";
        public UUID ownerId;
        public boolean enabled = true;
        public long lastSeen;

    }

    public static String key(String dim, long pos) {
        return dim + "|" + pos;
    }

    public RiftChannel(UUID id) {
        this.id = id;
    }

    /**
     * Rename: only the label changes. Members, roles and keys are kept by the channel's id, so every crystal stays on it.
     * Returns the cleaned new name.
     */
    public String rename(String newName) {
        name = RiftLogic.cleanName(newName);
        return name;
    }

    public void log(long time, String actor, String what, int max) {
        if (max <= 0) return;
        log.addLast(time + "|" + actor.replace("|", "") + "|" + what);
        while (log.size() > max) log.removeFirst();
    }

    public static UUID uuid(String s) {
        try {
            return s == null || s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
