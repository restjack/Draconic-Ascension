package dev.restjack.draconicascension.chaoscrop;

import dev.restjack.draconicascension.ui.NumberFormat;

/**
 * Chaos crop maths, no Minecraft types (unit tested). One shard = 729 Chaos Essence = 81 Small (DE "medium") Chaos
 * Fragments, made in {@code hoursPerShard} real hours of loaded-chunk growing time per plant.
 * <p>
 * Growth is counted in "scaled ticks": every growing tick adds {@link #SCALE} (729), and one harvest needs
 * {@code shardTicks x essencePerHarvest} of them. So a harvest takes shardTicks x essence / 729 ticks on average
 * (5,333.33 for 6 h and 9 essence), the remainder is kept, and 81 harvests are exactly 6 h.
 */
public final class CropLogic {
    private CropLogic() {}

    public static final int ESSENCE_PER_SHARD = 729;
    /** Scaled ticks added per growing tick (= essence per shard, so the sums stay whole numbers). */
    public static final long SCALE = ESSENCE_PER_SHARD;
    public static final long TICKS_PER_HOUR = 72_000;
    /** Growth stages of the crop (ages 0..7, like wheat and Mystical Agriculture). */
    public static final int MAX_AGE = 7;

    /** What the crux or planter is doing right now (Jade, particles, light). */
    public static final int NO_CROP = 0, GROWING = 1, READY = 2, STARVED = 3, DISABLED = 4;

    /** The config numbers, see {@code CropConfig}. */
    public record Tuning(double hoursPerShard, long opPerTick, long cruxBuffer, long feederBuffer, int essencePerHarvest) {
        public static final Tuning DEFAULT = new Tuning(6.0, 256_000L, 10_000_000L, 10_000_000L, 9);

        public Tuning {
            hoursPerShard = Math.max(0.25, Math.min(720.0, hoursPerShard));
            opPerTick = Math.max(0, opPerTick);
            cruxBuffer = Math.max(1, cruxBuffer);
            feederBuffer = Math.max(1, feederBuffer);
            essencePerHarvest = Math.max(1, Math.min(ESSENCE_PER_SHARD, essencePerHarvest));
        }
    }

    /** Growing ticks for one shard per plant (6 h = 432,000). */
    public static long shardTicks(Tuning u) {
        return Math.max(1, Math.round(u.hoursPerShard() * TICKS_PER_HOUR));
    }

    /** Scaled ticks for one harvest. */
    public static long cycleScaled(Tuning u) {
        return shardTicks(u) * u.essencePerHarvest();
    }

    /** Harvests per shard (81 at 9 essence; 72.9 at 10). */
    public static double harvestsPerShard(Tuning u) {
        return (double) ESSENCE_PER_SHARD / u.essencePerHarvest();
    }

    /** Average growing ticks per harvest (5,333.33 at the defaults). */
    public static double harvestTicks(Tuning u) {
        return (double) cycleScaled(u) / SCALE;
    }

    /** OP for one shard per plant (110.6 billion at the defaults). */
    public static long opPerShard(Tuning u) {
        return u.opPerTick() * shardTicks(u);
    }

    /** OP for one harvest, on average. */
    public static double opPerHarvest(Tuning u) {
        return u.opPerTick() * harvestTicks(u);
    }

    // ------------------------------------------------------------------ crux timer

    /** Crop age for a progress (scaled ticks into this harvest): 0..6 while growing, 7 once ready. */
    public static int stage(long progress, long cycle) {
        if (cycle <= 0 || progress >= cycle) return MAX_AGE;
        if (progress <= 0) return 0;
        return (int) Math.min(MAX_AGE - 1, progress * MAX_AGE / cycle);
    }

    public static boolean ready(long progress, long cycle) {
        return progress >= cycle;
    }

    /**
     * Progress left after a harvest: the part of the last tick past the harvest point (always under one tick, also
     * when the config was made shorter while a crop was waiting).
     */
    public static long afterHarvest(long progress, long cycle) {
        return Math.max(0, Math.min(progress - cycle, SCALE - 1));
    }

    /** Growing ticks left until ready. */
    public static long ticksLeft(long progress, long cycle) {
        long left = cycle - progress;
        return left <= 0 ? 0 : (left + SCALE - 1) / SCALE;
    }

    /** Percent of this harvest grown, 0..100. */
    public static int percent(long progress, long cycle) {
        if (cycle <= 0 || progress >= cycle) return 100;
        return (int) Math.max(0, Math.min(100, progress * 100 / cycle));
    }

    // ------------------------------------------------------------------ planter cycles

    /**
     * Length of the next planter cycle in whole ticks and the carry (scaled ticks past the harvest point, 0..728) it
     * leaves for the one after. Cycles alternate 5,333 / 5,333 / 5,334 ticks so 81 of them are exactly 432,000.
     */
    public record Cycle(int ticks, long carry) {}

    public static Cycle nextCycle(long carry, long cycleScaled) {
        long need = Math.max(0, cycleScaled - Math.max(0, carry));
        long ticks = Math.max(1, (need + SCALE - 1) / SCALE);
        long newCarry = Math.max(0, carry) + ticks * SCALE - cycleScaled;
        return new Cycle((int) Math.min(Integer.MAX_VALUE / 2, ticks), Math.max(0, Math.min(SCALE - 1, newCarry)));
    }

    /**
     * Processing time to hand back to the planter so it finishes exactly when {@code grown} counted ticks reach
     * {@code cycleTicks}: the planter is ready once its own growth ticks reach the time, and it adds one right after
     * the event. Unpowered ticks are not counted, so the time moves out by one each such tick.
     */
    public static int planterTime(int planterTicks, long grown, int cycleTicks) {
        long left = Math.max(0, cycleTicks - grown);
        return (int) Math.min(Integer.MAX_VALUE - 1, (long) Math.max(0, planterTicks) + 1 + left);
    }

    // ------------------------------------------------------------------ power, display

    public static boolean hasPower(long stored, long opPerTick) {
        return stored >= opPerTick;
    }

    /** #266: game ticks the Crux / Feeder light stays on after it last had power (so it doesn't flap near the threshold). */
    public static final int LIGHT_HOLD = 40;

    /**
     * #266: whether the Crux / Feeder light is on: it has power now, or had it less than {@link #LIGHT_HOLD} ticks ago
     * ({@code lastPowered}: game time it last had power, {@link Long#MIN_VALUE} for never since load).
     */
    public static boolean lightOn(boolean hasPower, long now, long lastPowered) {
        return hasPower || (lastPowered != Long.MIN_VALUE && now - lastPowered < LIGHT_HOLD);
    }

    /** Comparator: 0 empty, 1..15 by buffer fill. */
    public static int comparator(long stored, long cap) {
        if (stored <= 0 || cap <= 0) return 0;
        return (int) Math.min(15, 1 + 14 * stored / cap);
    }

    /** Growing time of one shard as shown text: "6 h", "15 min", "1 h 30 min" (NumberFormat.duration, #146). */
    public static String shardTime(double hours) {
        return NumberFormat.duration(Math.round(hours * 3600));
    }
}
