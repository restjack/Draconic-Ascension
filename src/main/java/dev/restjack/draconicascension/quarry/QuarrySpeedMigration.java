package dev.restjack.draconicascension.quarry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * #572: the one-time update of an existing {@code draconicascension-server.toml}'s Crystal Quarry speeds, counted by
 * {@code crystalQuarry.configVersion} (a file from before has none, read as 0), like the common file's
 * {@code FeatureMigration}.
 * <p>
 * Version 1 (the owner's decision): the quarry was far too fast, so the default blocks a second per tier went from
 * {@link #OLD} to {@link #NEW}. A file written before that still holds the old numbers, so each tier whose value is
 * still exactly the old default gets the new one, once; a number an admin changed stays as it is. A new file already
 * has the new ones. No Minecraft, NeoForge or night-config types, so unit tests can run it on a map.
 */
public final class QuarrySpeedMigration {
    private QuarrySpeedMigration() {}

    /** The key, in [crystalQuarry], that holds the version. */
    public static final String VERSION_KEY = "configVersion";
    /** The version a file has once every update below has run. */
    public static final int CURRENT = 1;
    /** Blocks a second by tier (Drake to Creative) before #572, and after. */
    public static final double[] OLD = {2, 4, 16, 64, 128}, NEW = {1, 2, 6, 16, 48};

    /** What an update did: the file's new version and the tiers whose speed it changed. */
    public record Result(int version, List<String> changed) {}

    /**
     * The pure rule: {@code speeds} maps each tier's name ({@link QuarryMath#TIER_NAMES}) to its blocksPerSecond value.
     * For a file older than version 1, every value that is a number equal to that tier's old default is set to the new
     * one in the map. Missing values and other numbers are left alone. A file at {@link #CURRENT} or newer is not touched.
     */
    public static Result migrate(int version, Map<String, Object> speeds) {
        if (version >= CURRENT) return new Result(version, List.of());
        List<String> changed = new ArrayList<>();
        for (int t = 0; t < OLD.length && t < QuarryMath.TIER_NAMES.length; t++) {
            String tier = QuarryMath.TIER_NAMES[t];
            if (speeds.get(tier) instanceof Number n && n.doubleValue() == OLD[t]) {
                speeds.put(tier, NEW[t]);
                changed.add(tier);
            }
        }
        return new Result(CURRENT, List.copyOf(changed));
    }

    /**
     * The stored version: 0 when the key is missing or not a number. #673: a stored number counts as at least 1. DA
     * writes 1 the moment it updates a file, so a 0 in a file only comes from the config screen's Reset before #673 (the
     * mark's default was 0 then) and the update already ran there.
     */
    public static int version(Object stored) {
        return stored instanceof Number n ? Math.max(1, n.intValue()) : 0;
    }

    /** The log line after an update that changed speeds. */
    public static String logLine(Result r) {
        return "Config: Crystal Quarry blocksPerSecond moved from the old defaults to the new ones for " + String.join(", ", r.changed())
                + " (#572, the owner's decision; this runs once; values you had changed are kept). Set them in [crystalQuarry] of "
                + "draconicascension-server.toml.";
    }
}
