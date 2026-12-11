package dev.restjack.draconicascension.elevator;

/**
 * Elevator Crystal maths (#358), plain Java so {@code ElevatorMathTest} can check it: the target search up or down a
 * column, the per-tier numbers and the cooldown.
 * <p>
 * Tier index: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic; the Creative Elevator Crystal runs on the Chaotic numbers and
 * pays nothing.
 */
public final class ElevatorMath {
    private ElevatorMath() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, CHAOTIC = 3;
    /** Free blocks a target needs above it, so the player fits. */
    public static final int HEADROOM = 2;
    /** The most blocks a search may look through (a whole 1.18+ world is 384 high). */
    public static final int MAX_RANGE = 384;

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param range    how far up or down each tier looks, in blocks (the target's distance)
     * @param floor    the most solid blocks allowed between two elevators (the same for every tier)
     * @param cost     energy per use per tier
     * @param buffer   energy the crystal holds per tier
     * @param cooldown ticks before the same player can use an elevator again
     */
    public record Tuning(int[] range, int floor, long[] cost, long[] buffer, int cooldown) {
        public static final Tuning DEFAULT = new Tuning(new int[]{24, 48, 96, 256}, 16,
                new long[]{500, 1_000, 2_000, 4_000}, new long[]{50_000, 200_000, 800_000, 3_200_000}, 10);
    }

    static int tier(int tier) {
        return Math.max(0, Math.min(CHAOTIC, tier));
    }

    /** How far a tier looks (1 to {@link #MAX_RANGE}). */
    public static int range(Tuning u, int tier) {
        return Math.max(1, Math.min(MAX_RANGE, u.range()[tier(tier)]));
    }

    /** Energy one use costs on this tier (0 on Creative). */
    public static long cost(Tuning u, int tier, boolean creative) {
        return creative ? 0 : Math.max(0, u.cost()[tier(tier)]);
    }

    public static long buffer(Tuning u, int tier) {
        return Math.max(1, u.buffer()[tier(tier)]);
    }

    /** True while {@code now} is within {@code cooldown} ticks of {@code last} (a clock that went back is free). */
    public static boolean coolingDown(long now, long last, int cooldown) {
        return last != Long.MIN_VALUE && now >= last && now - last < cooldown;
    }

    /** What the search sees at one height of the column. */
    public enum Cell {
        /** Nothing the player bumps into (air, flowers, torches): free headroom, not floor. */
        OPEN,
        /** A block with a collision shape: floor between two elevators, and no headroom. */
        SOLID,
        /** An Elevator Crystal (any tier). */
        ELEVATOR
    }

    /** The column above and below the start, read one height at a time. */
    @FunctionalInterface
    public interface Column {
        Cell at(int y);
    }

    /** Why a search found nothing, or {@link #FOUND}. */
    public enum Outcome {
        FOUND,
        /** No elevator within range (or the floor limit or the world's edge came first). */
        NONE,
        /** An elevator was in reach but had no room above it, and no other was found. */
        BLOCKED
    }

    /** A search result: {@code y} is the target's height when {@link Outcome#FOUND}. */
    public record Target(Outcome outcome, int y) {
        static final Target NONE = new Target(Outcome.NONE, 0), BLOCKED = new Target(Outcome.BLOCKED, 0);

        public boolean found() {
            return outcome == Outcome.FOUND;
        }
    }

    /**
     * The nearest elevator straight above ({@code up}) or below the one at {@code fromY}, at most {@code range} blocks
     * away and with at most {@code maxFloor} solid blocks between. An elevator without {@link #HEADROOM} free blocks
     * above it is skipped (and counts as floor); if nothing else is found the result says {@link Outcome#BLOCKED}.
     * {@code minY} and {@code maxY} are the world's lowest and highest block.
     */
    public static Target find(int fromY, boolean up, int range, int maxFloor, int minY, int maxY, Column column) {
        int dir = up ? 1 : -1, floor = 0;
        boolean blocked = false;
        for (int d = 1; d <= range; d++) {
            int y = fromY + dir * d;
            if (y < minY || y > maxY) break;
            Cell c = column.at(y);
            if (c == Cell.ELEVATOR) {
                if (room(y, maxY, column)) return new Target(Outcome.FOUND, y);
                blocked = true;
            }
            if (c != Cell.OPEN && ++floor > maxFloor) break;
        }
        return blocked ? Target.BLOCKED : Target.NONE;
    }

    /** True when the {@link #HEADROOM} blocks above {@code y} are open (above the world's top counts as open). */
    static boolean room(int y, int maxY, Column column) {
        for (int k = 1; k <= HEADROOM; k++)
            if (y + k <= maxY && column.at(y + k) != Cell.OPEN) return false;
        return true;
    }
}
