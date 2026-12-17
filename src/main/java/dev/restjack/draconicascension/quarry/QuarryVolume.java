package dev.restjack.draconicascension.quarry;

/**
 * #530: the Crystal Quarry's Sound volume, a setting on the Modules page in place of the Muffler module: how loud the
 * frame's fold and walk sounds and the quarry's own sounds (forming, the fill, the job done) play. Steps of
 * {@link #STEPS} percent; {@link #MUFFLED} is what the Muffler gave. Plain Java, so the tests read it directly.
 */
public final class QuarryVolume {
    private QuarryVolume() {}

    /** Full, the default. */
    public static final int FULL = 100;
    /** The old Muffler module: a fifth. A save from before #530 with a Muffler in and on loads at this. */
    public static final int MUFFLED = 20;
    /** The steps, loud to off; a click goes to the next (quieter), wrapping round. */
    public static final int[] STEPS = {FULL, 50, MUFFLED, 0};

    /** The step at or just above {@code percent} (a saved number that is not a step is read as the nearest louder one). */
    public static int load(int percent) {
        for (int i = STEPS.length - 1; i >= 0; i--) if (STEPS[i] >= percent) return STEPS[i];
        return FULL;
    }

    /** {@code steps} on from {@code now}: 1 quieter, -1 louder, wrapping round. */
    public static int step(int now, int steps) {
        int at = 0;
        for (int i = 0; i < STEPS.length; i++) if (STEPS[i] == load(now)) at = i;
        return STEPS[Math.floorMod(at + steps, STEPS.length)];
    }

    /** A sound's volume {@code v} at {@code percent}. */
    public static float scale(float v, int percent) {
        return v * Math.max(0, Math.min(FULL, percent)) / FULL;
    }
}
