package dev.restjack.draconicascension.launchpad;

/**
 * Launch Pad maths (#357), plain Java so {@code LaunchMathTest} can check it: the launch angles, the strength steps and
 * their speed, the redstone mapping, the velocity from facing, angle and strength, the per-tier limits, the cooldown and
 * the fall guard's timeout.
 * <p>
 * Speeds are in blocks per tick, as Minecraft's entity motion is. Tier index: 0 Drake, 1 Wyvern, 2 Draconic,
 * 3 Chaotic; the Creative pad runs on the Chaotic numbers and pays nothing.
 */
public final class LaunchMath {
    private LaunchMath() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, CHAOTIC = 3;

    /** The launch angles above the ground, in degrees, in the order sneak + right-click steps through them. */
    public static final int[] ANGLES = {90, 75, 60, 45, 30};
    /** A new pad's angle: 60 degrees. */
    public static final int DEFAULT_ANGLE = 2;
    /** The highest strength step any tier can have (the block state's range). */
    public static final int MAX_STEPS = 15;
    /** Speed of strength step 1, and what each step above adds (blocks per tick). */
    public static final double BASE_SPEED = 0.4, STEP_SPEED = 0.3;
    /** No launch is faster than this (blocks per tick): what the motion packet carries safely. */
    public static final double SPEED_CAP = 3.9;

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param steps        strength steps per tier (Drake 4 to Chaotic 10)
     * @param cost         energy per launch per tier
     * @param buffer       energy the pad holds per tier
     * @param flingAll     also launch mobs and items, not only players
     * @param guardTicks   longest time the no-fall-damage guard lasts if the player never lands
     * @param cooldown     ticks before the same entity can be launched again
     */
    public record Tuning(int[] steps, long[] cost, long[] buffer, boolean flingAll, int guardTicks, int cooldown) {
        public static final Tuning DEFAULT = new Tuning(new int[]{4, 6, 8, 10}, new long[]{2_000, 4_000, 8_000, 16_000},
                new long[]{100_000, 400_000, 1_600_000, 6_400_000}, false, 200, 10);

        /** The same numbers with the mobs and items switch set to {@code on}. */
        public Tuning withFlingAll(boolean on) {
            return new Tuning(steps, cost, buffer, on, guardTicks, cooldown);
        }
    }

    static int tier(int tier) {
        return Math.max(0, Math.min(CHAOTIC, tier));
    }

    /** Strength steps of a tier (1 to {@link #MAX_STEPS}). */
    public static int steps(Tuning u, int tier) {
        return Math.max(1, Math.min(MAX_STEPS, u.steps()[tier(tier)]));
    }

    /** Energy one launch costs on this tier (0 on Creative). */
    public static long cost(Tuning u, int tier, boolean creative) {
        return creative ? 0 : Math.max(0, u.cost()[tier(tier)]);
    }

    public static long buffer(Tuning u, int tier) {
        return Math.max(1, u.buffer()[tier(tier)]);
    }

    /** A saved strength step held inside the tier's range. */
    public static int clampStep(int step, int steps) {
        return Math.max(1, Math.min(steps, step));
    }

    /** Right-click: the next strength step, back to 1 after the top. */
    public static int nextStep(int step, int steps) {
        int s = clampStep(step, steps);
        return s >= steps ? 1 : s + 1;
    }

    /** Sneak + right-click: the next angle, back to straight up after the lowest. */
    public static int nextAngle(int angle) {
        return (clampAngle(angle) + 1) % ANGLES.length;
    }

    public static int clampAngle(int angle) {
        return Math.max(0, Math.min(ANGLES.length - 1, angle));
    }

    public static int degrees(int angle) {
        return ANGLES[clampAngle(angle)];
    }

    /**
     * The strength step a redstone signal sets: 0 means "no signal, use the set step". Signal 15 is the tier's top step,
     * signal 1 is step 1, evenly between (rounded up, so every signal launches).
     */
    public static int redstoneStep(int signal, int steps) {
        if (signal <= 0) return 0;
        int s = Math.min(15, signal);
        return clampStep((s * steps + 14) / 15, steps);
    }

    /** The step a launch uses: the redstone one when the pad has a signal, else the one set by right-click. */
    public static int effectiveStep(int setStep, int signal, int steps) {
        int r = redstoneStep(signal, steps);
        return r > 0 ? r : clampStep(setStep, steps);
    }

    /** Launch speed of a strength step, in blocks per tick (capped at {@link #SPEED_CAP}). */
    public static double speed(int step) {
        return Math.min(SPEED_CAP, BASE_SPEED + STEP_SPEED * Math.max(1, step));
    }

    /** The fastest launch of a tier. */
    public static double maxSpeed(Tuning u, int tier) {
        return speed(steps(u, tier));
    }

    /**
     * The launch velocity {x, y, z}: {@code (dx, dz)} is the pad's facing (one of the four horizontal unit steps),
     * {@code angle} the angle index and {@code step} the strength step. Straight up has no sideways part.
     */
    public static double[] velocity(int dx, int dz, int angle, int step) {
        double v = speed(step), rad = Math.toRadians(degrees(angle));
        double up = v * Math.sin(rad), flat = degrees(angle) == 90 ? 0 : v * Math.cos(rad);
        return new double[]{dx * flat, up, dz * flat};
    }

    /**
     * How high a launch climbs and how far it lands on flat ground (blocks), with Minecraft's gravity (0.08) and drag
     * (0.98 up and down, 0.91 sideways for a player in the air). For tooltips, the guide and the tests; not exact for
     * mobs (their own drag) or items (0.04 gravity).
     */
    public static double[] flight(int angle, int step) {
        double[] v = velocity(1, 0, angle, step);
        double vx = v[0], vy = v[1], x = 0, y = 0, peak = 0;
        for (int t = 0; t < 2000; t++) {
            x += vx;
            y += vy;
            peak = Math.max(peak, y);
            vy = (vy - 0.08) * 0.98;
            vx *= 0.91;
            if (y < 0) break;
        }
        return new double[]{peak, x};
    }

    /** True while an entity launched at {@code lastLaunch} must wait (same tick or within the cooldown). */
    public static boolean coolingDown(long now, long lastLaunch, int cooldown) {
        return lastLaunch != Long.MIN_VALUE && now - lastLaunch < Math.max(1, cooldown);
    }

    /** The game time a fall guard set now runs out. */
    public static long guardUntil(long now, int guardTicks) {
        return now + Math.max(1, guardTicks);
    }

    /** True while a fall guard that runs out at {@code until} still protects. */
    public static boolean guarded(long now, long until) {
        return until != Long.MIN_VALUE && now <= until;
    }
}
