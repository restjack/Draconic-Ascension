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
 * Chaotic -1) gets the new default, 0 (no limit), once. A number an admin changed stays as it is, except a -1 on a
 * tier that did not have it by default: before, -1 meant "any dimension" (with the fee), so it becomes 0 and that tier's
 * {@code linkDimensions} becomes ANY_WITH_FEE, keeping what the admin asked for. No Minecraft, NeoForge or night-config
 * types, so unit tests can run it on maps.
 */
public final class LaserLinkMigration {
    private LaserLinkMigration() {}

    /** The key, in [laserDrill], that holds the version. */
    public static final String VERSION_KEY = "configVersion";
    /** The version a file has once every update below has run. */
    public static final int CURRENT = 1;

    /** What an update did: the file's new version, the tiers whose range it changed, and those whose dimensions it set. */
    public record Result(int version, List<String> ranges, List<String> dimensions) {
        public boolean changed() {
            return !ranges.isEmpty() || !dimensions.isEmpty();
        }
    }

    /**
     * The pure rule: {@code ranges} maps each tier's name ({@link LaserDrillMath#TIER_NAMES}) to its linkRange value, and
     * {@code dimensions} to its linkDimensions value (written as the enum's name). For a file older than version 1,
     * a range equal to the tier's old default becomes 0; a -1 that was not the default becomes 0 with ANY_WITH_FEE.
     * Missing values and other numbers are left alone. A file at {@link #CURRENT} or newer is not touched.
     */
    public static Result migrate(int version, Map<String, Object> ranges, Map<String, Object> dimensions) {
        if (version >= CURRENT) return new Result(version, List.of(), List.of());
        List<String> changed = new ArrayList<>(), dims = new ArrayList<>();
        int[] old = LaserDrillMath.Extras.OLD_LINK_RANGE, now = LaserDrillMath.Extras.LINK_RANGE;
        for (int t = 0; t < old.length && t < LaserDrillMath.TIER_NAMES.length; t++) {
            String tier = LaserDrillMath.TIER_NAMES[t];
            if (!(ranges.get(tier) instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue())) continue;
            long v = n.longValue();
            if (v == old[t]) {
                if (v != now[t]) {
                    ranges.put(tier, now[t]);
                    changed.add(tier);
                }
            } else if (v == -1) {
                ranges.put(tier, 0);
                changed.add(tier);
                dimensions.put(tier, LaserDrillMath.LinkDimensions.ANY_WITH_FEE.name());
                dims.add(tier);
            }
        }
        return new Result(CURRENT, List.copyOf(changed), List.copyOf(dims));
    }

    /** The stored version: 0 when the key is missing or not a number. */
    public static int version(Object stored) {
        return stored instanceof Number n ? n.intValue() : 0;
    }

    /** The log line after an update that changed something. */
    public static String logLine(Result r) {
        String s = "Config: Laser Drill linkRange set to 0 (no distance limit) for " + String.join(", ", r.ranges())
                + " (it was the old default, or -1)";
        if (!r.dimensions().isEmpty())
            s += "; linkRange -1 (any dimension) became linkDimensions = ANY_WITH_FEE for " + String.join(", ", r.dimensions());
        return s + " (#608, the owner's decision; this runs once; values you had changed are kept). Set them in [laserDrill.<tier>] of "
                + "draconicascension-server.toml.";
    }
}
