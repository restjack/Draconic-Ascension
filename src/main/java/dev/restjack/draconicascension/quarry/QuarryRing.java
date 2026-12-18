package dev.restjack.draconicascension.quarry;

/**
 * #585: the Crystal Quarry's progress ring, its crystal pulse and its running sound, the plain rules (unit tested). The
 * client draws them ({@code client.QuarryRingFx}, {@code client.QuarryHum}).
 * <ul>
 *   <li>Ring: a flat ring round the Quarry Crystal, on top of the casings, that fills with the job's progress in the
 *       state colours ({@link #rgb}): purple mining, teal restoring, amber waiting (or stopped), green done. Full: a
 *       faint track and {@value #SEGMENTS_FULL} pieces; Light: {@value #SEGMENTS_LIGHT} pieces, no track; Off: none.
 *       Drawn only within {@value #RANGE} blocks.</li>
 *   <li>Pulse: the floating crystal pulses faster at higher speed ({@link #pulseRate}).</li>
 *   <li>Sound: a soft loop while it mines or restores (restoring a little lower, {@link #humPitch}), at the quarry's
 *       Sound volume ({@link #humVolume}; off at 0), only within {@value #HUM_RANGE} blocks; a start and a stop sound.
 *       The done chime is the server's (the job's end).</li>
 * </ul>
 */
public final class QuarryRing {
    private QuarryRing() {}

    public static final int SEGMENTS_FULL = 48, SEGMENTS_LIGHT = 24;
    /** Camera distance the ring is drawn within, in blocks. */
    public static final int RANGE = 48;
    /** The hum plays within this many blocks of the controller. */
    public static final int HUM_RANGE = 24;
    /** The hum's loudness at Sound volume 100%. */
    public static final float HUM_VOLUME = 0.3F;
    /** The ring's middle radius and its width, in blocks (round the crystal block's middle). */
    public static final double RADIUS = 0.95, WIDTH = 0.14;

    /** No ring in this state. */
    public static final int NONE = -1;

    /**
     * The ring's colour: {@link #NONE} without a job (and not just finished); green done; teal restoring; purple mining;
     * amber for anything else while a job is set (waiting, stopped, no power...).
     */
    public static int rgb(QuarryMath.State s, boolean jobOn) {
        if (s == QuarryMath.State.FINISHED) return QuarryFrame.GREEN;
        if (!jobOn) return NONE;
        if (s == QuarryMath.State.RESTORING) return QuarryFrame.TEAL;
        if (s == QuarryMath.State.RUNNING || s == QuarryMath.State.LOADING) return QuarryFrame.PURPLE;
        return QuarryFrame.ORANGE;
    }

    /** Ring pieces for a look (0: no ring). */
    public static int segments(QuarryFrame.Look look) {
        return switch (look) {
            case FULL -> SEGMENTS_FULL;
            case LIGHT -> SEGMENTS_LIGHT;
            case OFF -> 0;
        };
    }

    /** How many of {@code segments} pieces are lit for {@code progress} (0 to 1; any lit piece shows once started). */
    public static int lit(double progress, int segments) {
        if (Double.isNaN(progress) || progress <= 0 || segments <= 0) return 0;
        return (int) Math.max(1, Math.min(segments, Math.round(progress * segments)));
    }

    /**
     * The crystal pulse's speed against the plain quarry's: the speed it mines at over one head with no modules
     * ({@code speedFactor}: Speed and Efficiency, {@code heads}: heads at work, each past the first adding
     * {@code extraHeadPercent} of one), from half to three times as fast.
     */
    public static double pulseRate(double speedFactor, int heads, int extraHeadPercent) {
        double f = speedFactor * (1 + Math.max(0, heads - 1) * Math.max(0, extraHeadPercent) / 100.0);
        if (Double.isNaN(f)) return 1;
        return Math.max(0.5, Math.min(3, f));
    }

    /** The hum's pitch: restoring a little lower than mining. */
    public static float humPitch(boolean restoring) {
        return restoring ? 0.8F : 1.1F;
    }

    /** The hum's volume at the quarry's Sound volume {@code percent} (0: none). */
    public static float humVolume(int percent) {
        return QuarryVolume.scale(HUM_VOLUME, percent);
    }
}
