package dev.restjack.draconicascension.nexus;

import dev.restjack.draconicascension.ui.StatusState;

import java.util.UUID;

/**
 * Chaotic Rift Nexus rules (#12, plan {@code docs/plans/chaotic-capstone.md}): which state it is in, what upkeep it pays
 * and whose networks it covers. Plain Java (no Minecraft classes), so {@code NexusLogicTest} checks it.
 */
public final class NexusLogic {
    private NexusLogic() {}

    /** States, saved nowhere (decided again once a second). */
    public static final int OFF = 0, LINKED = 1, NO_POWER = 2, STANDBY = 3, DISABLED = 4, NO_OWNER = 5;
    /** Lang key part per state: {@code screen.draconicascension.rift_nexus.state.<key>}. */
    public static final String[] STATE_KEYS = {"off", "linked", "no_power", "standby", "disabled", "no_owner"};

    /** Ticks in a second: the upkeep is paid once a second. */
    public static final int SECOND = 20;

    /**
     * The server numbers ({@code [riftNexus]} in the server config): OP per tick while linked, the buffer, and how many
     * seconds of upkeep a paused Nexus needs in its buffer before it starts again.
     */
    public record Tuning(long upkeep, long buffer, int resumeSeconds) {
        public static final Tuning DEFAULT = new Tuning(250_000L, 300_000_000L, 5);
    }

    /** OP taken each second while linked (never overflows). */
    public static long perSecond(Tuning t) {
        long u = Math.max(0, t.upkeep());
        return u > Long.MAX_VALUE / SECOND ? Long.MAX_VALUE : u * SECOND;
    }

    /** OP the buffer must hold to (re)start: one second while it runs, {@code resumeSeconds} after a pause. */
    public static long needed(Tuning t, boolean wasLinked) {
        long s = perSecond(t);
        int k = wasLinked ? 1 : Math.max(1, t.resumeSeconds());
        return s > Long.MAX_VALUE / k ? Long.MAX_VALUE : s * k;
    }

    /**
     * The state for the coming second. Checked in this order: the feature switch, an owner, the Link switch, another
     * working Nexus of the same owner (this one waits), then the buffer.
     */
    public static int decide(boolean featureOn, boolean hasOwner, boolean linkOn, boolean otherWorking, boolean wasLinked, long stored, Tuning t) {
        if (!featureOn) return DISABLED;
        if (!hasOwner) return NO_OWNER;
        if (!linkOn) return OFF;
        if (otherWorking) return STANDBY;
        return stored >= needed(t, wasLinked) ? LINKED : NO_POWER;
    }

    /** OP to take this second: the upkeep while linked, nothing in every other state. */
    public static long drain(int state, Tuning t) {
        return state == LINKED ? perSecond(t) : 0;
    }

    /** Whole seconds the buffer pays for ({@code Long.MAX_VALUE} with no upkeep). */
    public static long secondsLeft(long stored, Tuning t) {
        long s = perSecond(t);
        return s <= 0 ? Long.MAX_VALUE : Math.max(0, stored) / s;
    }

    /** Status colour: linked works, standby and no power wait (they start by themselves), the rest are stopped. */
    public static StatusState statusState(int state) {
        return switch (state) {
            case LINKED -> StatusState.WORKING;
            case STANDBY, NO_POWER -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    public static String stateKey(int state) {
        return STATE_KEYS[Math.clamp(state, 0, STATE_KEYS.length - 1)];
    }

    /** Comparator: 15 while linked, else 0. */
    public static int comparator(int state) {
        return state == LINKED ? 15 : 0;
    }

    /**
     * Does a link of {@code linkOwner} (with team {@code linkTeam}, may be null) cover a network owned by {@code owner}
     * (or by team {@code team})? The owner's own networks and the owner's team's networks; nothing else.
     */
    public static boolean covers(UUID linkOwner, UUID linkTeam, UUID owner, UUID team) {
        return owner != null && owner.equals(linkOwner) || team != null && team.equals(linkTeam);
    }
}
