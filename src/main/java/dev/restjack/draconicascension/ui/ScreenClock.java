package dev.restjack.draconicascension.ui;

/**
 * The one clock for screen animations and timers (#282). Screen code (the {@code ui} package, every {@code client}
 * package, the {@code *Gui} and {@code *Screen} classes) reads the time here, never from the raw sources
 * ({@code System.currentTimeMillis}, {@code Util.getMillis}, Brandon's Core's {@code TimeKeeper}, a level's game time,
 * the delta tracker's partial tick). {@code ScreenClockTest} checks this.
 * <p>
 * In normal play it is the real time, so nothing looks different. While the dev screen export runs (export mode: a
 * request file in the game folder, the same rule as {@code export.ExportWindow}), the export calls {@link #fix} and
 * every reading is a fixed value: pulses, flowing dots, energy-bar shimmer and spins stand still at the same phase, so
 * two runs of one build give byte-identical shots. Plain Java (no Minecraft classes), so it is unit tested.
 */
public final class ScreenClock {
    /** The fixed wall time in export mode (ms): 2026-01-01 00:00 UTC. */
    public static final long FIXED_MILLIS = 1_767_225_600_000L;
    /** The fixed tick count (client ticks or level game time) in export mode. */
    public static final int FIXED_TICKS = 1200;

    private static volatile boolean fixed;

    private ScreenClock() {}

    /** Export mode on or off. Only the screen export calls this, and only once it has found its request file. */
    public static void fix(boolean on) {
        fixed = on;
    }

    /** True while the clock stands still (export mode). */
    public static boolean fixed() {
        return fixed;
    }

    /** Wall time in ms: {@code System.currentTimeMillis()}, or {@link #FIXED_MILLIS} in export mode. */
    public static long millis() {
        return fixed ? FIXED_MILLIS : System.currentTimeMillis();
    }

    /**
     * A tick count: {@code live} (pass {@code TimeKeeper.getClientTick()} or {@code level.getGameTime()}), or
     * {@link #FIXED_TICKS} in export mode.
     */
    public static long ticks(long live) {
        return fixed ? FIXED_TICKS : live;
    }

    /** The int form of {@link #ticks(long)}, for client tick counters. */
    public static int ticks(int live) {
        return fixed ? FIXED_TICKS : live;
    }

    /** The part of a tick since the last one: {@code live}, or 0 in export mode. */
    public static float partialTick(float live) {
        return fixed ? 0F : live;
    }

    /**
     * #376: the value of vanilla's {@code GameTime} shader uniform (what turns the End-portal starfield, so the Rift
     * crystal's portal disc), worked out the way {@code GlobalSettingsUniform} does it but from this clock: the live
     * value in normal play, one fixed value in export mode.
     */
    public static float shaderTime(long liveGameTime, float livePartialTick) {
        return ((float) (ticks(liveGameTime) % 24000L) + partialTick(livePartialTick)) / 24000.0F;
    }
}
