package dev.restjack.draconicascension.team;

import java.util.Locale;
import java.util.UUID;

/**
 * Issue #14: the pure half of {@link TeamAccess}, with no Minecraft classes, so the features' logic classes and the
 * unit tests can use it without a server. Who is on a team is worked out by the caller ({@link TeamAccess} on a server).
 */
public final class TeamRules {
    private TeamRules() {}

    /** Who may use a block, in the order the Rift Charger, Dislocator Pedestal and Rift channels already save (0, 1, 2). */
    public enum Scope {
        PERSONAL, TEAM, PUBLIC;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Lang key of the scope's one-word name: Personal, Team, Public. */
        public String key() {
            return "access.draconicascension.scope." + id();
        }

        /** A saved index (0 Personal, 1 Team, 2 Public); out of range is clamped, like the features did before. */
        public static Scope of(int index) {
            return values()[Math.max(0, Math.min(values().length - 1, index))];
        }
    }

    /** Settings: an op, a block nobody owns, the owner or the owner's team. */
    public static boolean mayEdit(boolean op, UUID owner, UUID player, boolean sameTeam) {
        return op || owner == null || owner.equals(player) || sameTeam;
    }

    /** Use under a scope: the owner always; Team adds the owner's team; Public is anyone. {@code op} passes all. */
    public static boolean allows(Scope scope, boolean op, boolean isOwner, boolean sameTeam) {
        if (op || isOwner) return true;
        return switch (scope) {
            case PUBLIC -> true;
            case TEAM -> sameTeam;
            case PERSONAL -> false;
        };
    }
}
