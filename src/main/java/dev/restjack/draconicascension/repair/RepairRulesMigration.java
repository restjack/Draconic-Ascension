package dev.restjack.draconicascension.repair;

import java.util.List;

/**
 * #602: the one-time update of an existing {@code draconicascension-server.toml}'s Repair Station tier rules, counted
 * by {@code repairStation.configVersion} (a file from before has none, read as 0), like the Crystal Quarry's
 * {@code QuarrySpeedMigration}.
 * <p>
 * Version 1 (the owner's decision): the Drake Repair Station came below Wyvern, and the default tier rules gave it the
 * vanilla items below diamond. NeoForge keeps an old file's values, so a file that still holds exactly the old default
 * ({@link RepairLogic.Tuning#OLD_DEFAULT_RULES}) would leave the Drake station repairing nothing. Such a file gets the
 * new default ({@link RepairLogic.Tuning#DEFAULT_RULES}) once; rules an admin changed stay as they are. No Minecraft,
 * NeoForge or night-config types, so unit tests can run it on a list.
 */
public final class RepairRulesMigration {
    private RepairRulesMigration() {}

    /** The key, in [repairStation], that holds the version. */
    public static final String VERSION_KEY = "configVersion";
    /** The version a file has once every update below has run. */
    public static final int CURRENT = 1;

    /** What an update did: the file's new version and the rules to write, or null when the rules stay. */
    public record Result(int version, List<String> newRules) {
        public boolean changed() {
            return newRules != null;
        }
    }

    /**
     * The pure rule: for a file older than version 1 whose {@code rules} are exactly the old default (same lines, same
     * order; spaces around a line ignored), the new default; any other value is left alone. A file at {@link #CURRENT}
     * or newer is not touched.
     */
    public static Result migrate(int version, Object rules) {
        if (version >= CURRENT) return new Result(version, null);
        return new Result(CURRENT, isOldDefault(rules) ? RepairLogic.Tuning.DEFAULT_RULES : null);
    }

    static boolean isOldDefault(Object rules) {
        if (!(rules instanceof List<?> list) || list.size() != RepairLogic.Tuning.OLD_DEFAULT_RULES.size()) return false;
        for (int i = 0; i < list.size(); i++)
            if (!(list.get(i) instanceof String line) || !line.trim().equals(RepairLogic.Tuning.OLD_DEFAULT_RULES.get(i))) return false;
        return true;
    }

    /**
     * The stored version: 0 when the key is missing or not a number. #673: a stored number counts as at least 1. DA
     * writes 1 the moment it updates a file, so a 0 in a file only comes from the config screen's Reset before #673 (the
     * mark's default was 0 then) and the update already ran there.
     */
    public static int version(Object stored) {
        return stored instanceof Number n ? Math.max(1, n.intValue()) : 0;
    }

    /** The one log line after an update that changed the rules. */
    public static String logLine() {
        return "Config: Repair Station tierRules were still the old default, so they moved to the new one with the Drake tier "
                + "(#602; this runs once; rules you had changed are kept): " + String.join(", ", RepairLogic.Tuning.DEFAULT_RULES)
                + ". Set them in [repairStation] of draconicascension-server.toml.";
    }
}
