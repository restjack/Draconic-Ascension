package dev.restjack.draconicascension.celestial;

/**
 * Celestial Manipulator look (#72): the pure rules, no Minecraft classes (unit-tested). The default look is the
 * spinning crystal pendant floating over the tier slab; the older ring-and-orb model stays as a second look, picked in
 * the client config ({@code LookConfig}), so both can be compared in game.
 * <p>
 * The pendant's spin shows what the block is doing: a slow turn when idle, fast while a time skip runs, still while the
 * weather lock holds, and with the time speed on it turns at the world's day speed (0 = still, 8x = as fast as a skip).
 */
public final class CelestialLook {
    private CelestialLook() {}

    /** The two looks. Saved by name in the client config; never rename. */
    public enum Look { PENDANT, CLASSIC }

    /** The look a new client config gets: the pendant (owner, 2026-12-08). */
    public static final Look DEFAULT = Look.PENDANT;

    /** Idle turn, degrees per tick: one turn every 12 seconds. */
    public static final float IDLE = 1.5F;
    /** Turn while a time skip runs, degrees per tick: one turn every 1.5 seconds. */
    public static final float FAST = 12F;
    /** Share of the gap to the new speed closed per tick, so the pendant speeds up and slows down over about a second. */
    public static final float EASE = 0.1F;

    /**
     * Spin speed in degrees per tick for the block's state. First match wins: a running skip, then the weather lock,
     * then the time speed, then idle.
     *
     * @param skipping      a time skip is running
     * @param weatherLocked the weather lock is holding the weather (not paused for power or by another block)
     * @param speedOn       the time speed is set and holding the day speed
     * @param speedIndex    the time speed choice, an index into {@link CelestialLogic#RATES}
     */
    public static float degreesPerTick(boolean skipping, boolean weatherLocked, boolean speedOn, int speedIndex) {
        if (skipping) return FAST;
        if (weatherLocked) return 0F;
        if (speedOn) {
            float rate = CelestialLogic.RATES[CelestialLogic.clamp(speedIndex, 0, CelestialLogic.RATES.length - 1)];
            return Math.min(FAST, IDLE * rate);
        }
        return IDLE;
    }

    /** Moves {@code current} toward {@code target} for {@code ticks} ticks of easing (no overshoot). */
    public static float ease(float current, float target, float ticks) {
        if (ticks <= 0) return current;
        return current + (target - current) * Math.min(1F, ticks * EASE);
    }
}
