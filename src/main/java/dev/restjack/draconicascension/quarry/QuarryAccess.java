package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.team.TeamRules;

/**
 * #584: who may use a Crystal Quarry: open its screen, change the job, the setup, the modules and the settings, start
 * and stop it, and take modules out. Owner only, Team (the default, as before: the owner and the owner's team, in
 * the same team source as the other DA blocks) or Anyone. Operators always pass, as before. A quarry nobody owns yet
 * is open to all (the first player who changes it claims it). Only the owner (or an op) changes the level. Admin
 * commands ({@code /da quarry}, {@code /da owner}) do not ask. Plain Java, so unit tests need no server.
 */
public final class QuarryAccess {
    private QuarryAccess() {}

    public static final int OWNER = 0, TEAM = 1, ANYONE = 2;
    public static final int DEFAULT = TEAM;
    /** Lang key ends, in level order ({@code screen.draconicascension.quarry.access.<key>}). */
    public static final String[] KEYS = {"owner", "team", "anyone"};

    /** A saved level, out of range as the default. */
    public static int load(int v) {
        return v >= OWNER && v <= ANYONE ? v : DEFAULT;
    }

    /** The shared scope a level stands for (Owner only is Personal, Anyone is Public). */
    public static TeamRules.Scope scope(int level) {
        return TeamRules.Scope.of(load(level));
    }

    /** May this player use the quarry at {@code level}? */
    public static boolean allows(TeamRules.Who who, int level) {
        return who.allows(scope(level), true);
    }

    /** May this player change the access level? The owner or an op; anyone while nobody owns it (and claims it). */
    public static boolean mayChangeLevel(TeamRules.Who who) {
        return who.unowned() || who.op() || who.owner();
    }
}
