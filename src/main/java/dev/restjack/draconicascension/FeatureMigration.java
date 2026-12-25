package dev.restjack.draconicascension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One-time updates of an existing {@code config/draconicascension-common.toml}, counted by its top-level
 * {@code configVersion} (a file from before 1.11.0 has none, read as 0).
 * <p>
 * Version 1 (the owner's decision, 1.11.0): the 14 features that were off by default are on by default now. A file
 * written before that still says {@code false} for them, so they are switched on once. The version is saved with them,
 * so a switch an admin turns off afterwards stays off. A new file already has them on, so nothing changes there.
 * <p>
 * No Minecraft, NeoForge or night-config types, so unit tests can run it on a map. {@link ConfigFiles#migrateFile} runs
 * it on the loaded toml when the common file loads, before any feature or recipe reads a switch.
 */
public final class FeatureMigration {
    private FeatureMigration() {}

    /** The top-level key that holds the version. */
    public static final String VERSION_KEY = "configVersion";
    /** The version a file has once every update below has run. */
    public static final int CURRENT = 1;

    /** Version 1: the features switched on by default in 1.11.0 (in {@link Features#ALL} order). */
    public static final List<String> ON_IN_V1 = List.of("crystalWeave", "soulSpawner", "riftNexus", "launchPad", "elevator",
            "chaosLance", "laserDrill", "enchanter", "repairStation", "disenchanter", "laserRestore", "shieldGauntlet",
            "crystalQuarry", "chronoCrystal");

    /** What an update did: the file's new version and the switches it turned on (empty when none were off). */
    public record Result(int version, List<String> switchedOn) {}

    /**
     * The pure rule: {@code features} is the [features] section, key to value. For a file older than version 1, every
     * {@link #ON_IN_V1} key whose value is {@code false} is set to {@code true} in the map. Other keys, and values that
     * are missing or not a boolean, are left alone. A file at {@link #CURRENT} or newer is not touched.
     */
    public static Result migrate(int version, Map<String, Object> features) {
        if (version >= CURRENT) return new Result(version, List.of());
        List<String> on = new ArrayList<>();
        for (String key : ON_IN_V1) {
            if (Boolean.FALSE.equals(features.get(key))) {
                features.put(key, Boolean.TRUE);
                on.add(key);
            }
        }
        return new Result(CURRENT, List.copyOf(on));
    }

    /**
     * The stored version: 0 when the key is missing or not a number. #673: a stored number counts as at least 1. DA
     * writes 1 the moment it updates a file, so a 0 in a file only comes from the config screen's Reset before #673 (the
     * mark's default was 0 then) and the update already ran there.
     */
    public static int version(Object stored) {
        return stored instanceof Number n ? Math.max(1, n.intValue()) : 0;
    }

    /** The log line after an update that switched features on. */
    public static String logLine(Result r) {
        return "Config: switched on " + r.switchedOn().size() + " features that were off by default before 1.11.0 (the owner's decision; "
                + "this runs once): " + String.join(", ", r.switchedOn()) + ". Switch any back off in [features] of "
                + "config/draconicascension-common.toml, or with /da feature <key> off and then /reload; it stays off.";
    }
}
