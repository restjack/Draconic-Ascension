package dev.restjack.draconicascension.respawn;

import java.util.Collection;
import java.util.EnumSet;

/**
 * Pure rules for the Chaos Guardian respawn ritual (no Minecraft classes, so the unit tests can run them).
 * Positions are offsets from an island's centre (the block its Chaos Crystal stood on).
 */
public final class RespawnLogic {
    private RespawnLogic() {}

    /** A summoning crystal must be this far out from the centre, horizontally (inclusive). */
    public static final int MIN_DIST = 3, MAX_DIST = 12;
    /** How far off the N/E/S/W line through the centre a crystal may sit. */
    public static final int AXIS_TOLERANCE = 1;
    /** How far above or below the centre a crystal may sit. */
    public static final int MAX_DY = 16;
    /** Ritual length in ticks, from the 4th crystal to the Chaos Crystal regrowing. */
    public static final int RITUAL_TICKS = 100;

    public enum Point { NORTH, EAST, SOUTH, WEST }

    /**
     * Which compass point an offset from the centre sits on, or null if it is not on one.
     * North is -Z, east is +X (Minecraft's axes).
     */
    public static Point compassPoint(int dx, int dy, int dz) {
        if (Math.abs(dy) > MAX_DY) return null;
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (az <= AXIS_TOLERANCE && ax >= MIN_DIST && ax <= MAX_DIST) return dx > 0 ? Point.EAST : Point.WEST;
        if (ax <= AXIS_TOLERANCE && az >= MIN_DIST && az <= MAX_DIST) return dz > 0 ? Point.SOUTH : Point.NORTH;
        return null;
    }

    /** True when the points cover all four directions. */
    public static boolean allFour(Collection<Point> points) {
        return points.size() >= 4 && EnumSet.copyOf(points).size() == 4;
    }

    /** How many different compass points are covered (0 to 4). */
    public static int covered(Collection<Point> points) {
        return points.isEmpty() ? 0 : EnumSet.copyOf(points).size();
    }

    /**
     * Milliseconds left before the island can be summoned again; 0 when it is ready.
     * {@code readySince} 0 means "never recorded" (an island beaten before this feature): no cooldown.
     */
    public static long cooldownLeft(long readySince, long now, int cooldownHours) {
        if (readySince <= 0 || cooldownHours <= 0) return 0;
        long end = readySince + cooldownHours * 3_600_000L;
        return Math.max(0, end - now);
    }

    /** "3 h 12 min", "12 min", "under 1 min". */
    public static String formatLeft(long millis) {
        long min = millis / 60_000L;
        if (min <= 0) return "under 1 min";
        long h = min / 60, m = min % 60;
        return h > 0 ? h + " h " + m + " min" : m + " min";
    }

    /**
     * Extra health and shield, in percent, for fight number {@code fight} on an island (1 = the island's first fight).
     * Each repeat adds {@code stepPercent}, up to {@code capPercent}. 0 while scaling is off.
     */
    public static int bonusPercent(boolean scaling, int fight, int stepPercent, int capPercent) {
        if (!scaling || fight <= 1) return 0;
        long bonus = (long) (fight - 1) * Math.max(0, stepPercent);
        return (int) Math.min(Math.max(0, capPercent), bonus);
    }

    /** 1.0 for no bonus, 1.25 for +25%, and so on. */
    public static double multiplier(int bonusPercent) {
        return 1.0 + bonusPercent / 100.0;
    }
}
