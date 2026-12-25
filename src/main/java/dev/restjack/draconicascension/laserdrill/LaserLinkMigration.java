package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * #608 round 2: the one-time update of an existing {@code draconicascension-server.toml}'s Laser Drill Rift Link ranges,
 * counted by {@code laserDrill.configVersion} (a file from before has none, read as 0), like the Crystal Quarry's
 * {@code QuarrySpeedMigration}.
 * <p>
 * Version 1 (the owner's decision): the Rift Link lost its distance limit; tiers differ by dimension
 * ({@code linkDimensions}) and power instead. NeoForge keeps an old file's values, so each tier whose {@code linkRange}
 * is still exactly its old default ({@link LaserDrillMath.Extras#OLD_LINK_RANGE}: Drake 64, Wyvern 256, Draconic 0,
 * Chaotic -1) gets the new default, 0 (no limit), once. What an admin changed keeps its old meaning:
 * <ul>
 *   <li>a -1 on a tier that did not have it by default meant "any dimension" (with the fee), so it becomes 0 and that
 *   tier's {@code linkDimensions} becomes ANY_WITH_FEE;</li>
 *   <li>#640: any other number they set (0 or more, not the old default) meant "this dimension only", so the number stays
 *   and that tier's {@code linkDimensions} becomes SAME;</li>
 *   <li>#641: a tier whose {@code linkVaultAnywhere} is off keeps its old default distance too (the owner meant "a Rift
 *   Vault only within that many blocks"), in its own dimension.</li>
 * </ul>
 * Draconic's old default 0 still moves to ANY_WITH_FEE, the owner's decision. A new file has no version key either
 * (#673), so a file whose ranges are all at the new default (0) is left as it is (an old file with every tier set to 0 by
 * hand reads the same and is taken as new). No Minecraft, NeoForge or night-config
 * types, so unit tests can run it on maps.
 */
public final class LaserLinkMigration {
    private LaserLinkMigration() {}

    /** The key, in [laserDrill], that holds the version. */
    public static final String VERSION_KEY = "configVersion";
    /** The version a file has once every update below has run. */
    public static final int CURRENT = 1;

    /**
     * What an update did: the file's new version, the tiers whose range it changed, those whose dimensions it set, and
     * (#641) those whose old default range it kept because their Rift Vault switch is off.
     */
    public record Result(int version, List<String> ranges, List<String> dimensions, List<String> vaultKept) {
        public Result(int version, List<String> ranges, List<String> dimensions) {
            this(version, ranges, dimensions, List.of());
        }

        public boolean changed() {
            return !ranges.isEmpty() || !dimensions.isEmpty() || !vaultKept.isEmpty();
        }
    }

    /** {@link #migrate(int, Map, Map, Map)} with every tier's {@code linkVaultAnywhere} on (the default). */
    public static Result migrate(int version, Map<String, Object> ranges, Map<String, Object> dimensions) {
        return migrate(version, ranges, dimensions, Map.of());
    }

    /**
     * The pure rule: {@code ranges} maps each tier's name ({@link LaserDrillMath#TIER_NAMES}) to its linkRange value,
     * {@code dimensions} to its linkDimensions value (written as the enum's name) and {@code vaultAnywhere} to its
     * linkVaultAnywhere value (missing: on). For a file older than version 1: a range equal to the tier's old default
     * becomes 0, unless it was a distance (above 0) on a tier whose vault switch is off; a -1 that was not the default
     * becomes 0 with ANY_WITH_FEE; any other whole number stays and the tier is kept to its own dimension (SAME).
     * Missing values and fractions are left alone. A file at {@link #CURRENT} or newer is not touched.
     */
    public static Result migrate(int version, Map<String, Object> ranges, Map<String, Object> dimensions, Map<String, Object> vaultAnywhere) {
        if (version >= CURRENT) return new Result(version, List.of(), List.of(), List.of());
        List<String> changed = new ArrayList<>(), dims = new ArrayList<>(), kept = new ArrayList<>();
        int[] old = LaserDrillMath.Extras.OLD_LINK_RANGE, now = LaserDrillMath.Extras.LINK_RANGE;
        // a new file (no version key either, #673) has every range at the new default: nothing to keep
        boolean fresh = true;
        for (int t = 0; t < now.length && t < LaserDrillMath.TIER_NAMES.length; t++)
            if (!(ranges.get(LaserDrillMath.TIER_NAMES[t]) instanceof Number n) || n.doubleValue() != now[t]) fresh = false;
        if (fresh) return new Result(CURRENT, List.of(), List.of(), List.of());
        for (int t = 0; t < old.length && t < LaserDrillMath.TIER_NAMES.length; t++) {
            String tier = LaserDrillMath.TIER_NAMES[t];
            if (!(ranges.get(tier) instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) continue;
            long v = n.longValue();
            boolean vaultOff = Boolean.FALSE.equals(vaultAnywhere.get(tier)) || "false".equals(String.valueOf(vaultAnywhere.get(tier)));
            if (v == old[t] && !(vaultOff && v > 0)) {
                if (v != now[t]) {
                    ranges.put(tier, now[t]);
                    changed.add(tier);
                }
            } else if (v == -1) {
                ranges.put(tier, 0);
                changed.add(tier);
                dimensions.put(tier, LaserDrillMath.LinkDimensions.ANY_WITH_FEE.name());
                dims.add(tier);
            } else if (v >= 0) {
                // #640 / #641: before round 2 any range of 0 or more meant "this dimension only"; the number stays
                if (v == old[t]) kept.add(tier);
                if (!LaserDrillMath.LinkDimensions.SAME.name().equals(String.valueOf(dimensions.get(tier)))) {
                    dimensions.put(tier, LaserDrillMath.LinkDimensions.SAME.name());
                    dims.add(tier);
                }
            }
        }
        return new Result(CURRENT, List.copyOf(changed), List.copyOf(dims), List.copyOf(kept));
    }

    /**
     * The stored version: 0 when the key is missing or not a number. #673: a stored number counts as at least 1. DA
     * writes 1 the moment it updates a file, so a 0 in a file only comes from the config screen's Reset before #673 (the
     * mark's default was 0 then) and the update already ran there.
     */
    public static int version(Object stored) {
        return stored instanceof Number n ? Math.max(1, n.intValue()) : 0;
    }

    /** The log line after an update that changed something. */
    public static String logLine(Result r) {
        List<String> parts = new ArrayList<>();
        if (!r.ranges().isEmpty())
            parts.add("linkRange set to 0 (no distance limit) for " + String.join(", ", r.ranges()) + " (it was the old default, or -1)");
        if (!r.vaultKept().isEmpty())
            parts.add("linkRange kept for " + String.join(", ", r.vaultKept()) + " (linkVaultAnywhere is false there)");
        if (!r.dimensions().isEmpty())
            parts.add("linkDimensions set for " + String.join(", ", r.dimensions())
                    + " (a range you had set keeps its tier in its own dimension, SAME; -1 meant any dimension, ANY_WITH_FEE)");
        return "Config: Laser Drill " + String.join("; ", parts) + " (#608, the owner's decision; this runs once; values you had changed "
                + "keep their meaning). Set them in [laserDrill.<tier>] of draconicascension-server.toml.";
    }
}
