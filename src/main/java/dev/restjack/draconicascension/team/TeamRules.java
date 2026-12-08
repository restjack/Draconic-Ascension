package dev.restjack.draconicascension.team;

import java.util.Locale;
import java.util.UUID;

/**
 * Issue #14: the pure half of {@link TeamAccess}, with no Minecraft classes, so the features' logic classes and the
 * unit tests can use it without a server. Who is on a team is worked out by the caller ({@link TeamAccess} on a server).
 */
public final class TeamRules {
    private TeamRules() {}

    /** Who may use a block, in the order the Rift Charger, Portal Pedestal and Rift channels already save (0, 1, 2). */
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

    /**
     * Issue #135: who one player is to one owner, worked out once by {@link TeamAccess#who} and then asked the same way
     * everywhere. {@code team} is the same player or the same team (FTB Teams, scoreboard team, /rift party);
     * {@code ally} is an FTB Teams ally of the owner's team (never set without FTB Teams). {@code op} is whatever the
     * caller counts as an operator (offline players are never ops).
     */
    public record Who(boolean unowned, boolean owner, boolean team, boolean ally, boolean op) {
        /** A block or thing with no owner yet (placed by a machine, a command or an old save). */
        public static Who nobody(boolean op) {
            return new Who(true, false, false, false, op);
        }

        /** The same as this, with the op flag set to {@code op} (the Celestial Manipulator also counts the single-player host). */
        public Who withOp(boolean op) {
            return new Who(unowned, owner, team, ally, op);
        }

        /** The owner or the owner's team. Ops and allies do not count. */
        public boolean member() {
            return owner || team;
        }

        /** Settings ({@link #mayEdit(boolean, UUID, UUID, boolean)}): an op, nobody owns it, the owner or the owner's team. */
        public boolean mayEdit() {
            return op || unowned || member();
        }

        /** Use under a scope; with no owner it is open. Ops pass only when {@code opsPass} (see {@link TeamRules#allows}). */
        public boolean allows(Scope scope, boolean opsPass) {
            return unowned || TeamRules.allows(scope, opsPass && op, owner, team);
        }

        /**
         * Friendly at a claim or a ward: the owner, the owner's team, or an FTB ally of the owner's team. With no owner,
         * nobody is friendly; ops get no pass. Used where a block keeps others out of a place (portals into a ward).
         */
        public boolean friend() {
            return !unowned && (member() || ally);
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
