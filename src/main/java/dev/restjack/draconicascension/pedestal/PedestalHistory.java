package dev.restjack.draconicascension.pedestal;

/**
 * The Power page's graph: the last 60 seconds, one sample per second (average OP in per tick, buffer %). Fed once a
 * tick; a sample is kept every 20 ticks. Plain Java for the tests.
 */
public final class PedestalHistory {
    public static final int SECONDS = 60, TICKS = 20;
    private final long[] in = new long[SECONDS];
    private final int[] pct = new int[SECONDS];
    private int at, filled, ticks;
    private long sum;

    /** One tick: OP that came in this tick, and the buffer. */
    public void tick(long inThisTick, long stored, long max) {
        sum += Math.max(0, inThisTick);
        if (++ticks < TICKS) return;
        in[at] = sum / TICKS;
        pct[at] = percent(stored, max);
        at = (at + 1) % SECONDS;
        filled = Math.min(SECONDS, filled + 1);
        ticks = 0;
        sum = 0;
    }

    public static int percent(long stored, long max) {
        if (max <= 0) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(stored * 100.0 / max)));
    }

    /** How many seconds have a sample (up to 60). */
    public int filled() {
        return filled;
    }

    /** Average OP/t per second, oldest first, always 60 long (zeros before the first samples). */
    public long[] inputs() {
        long[] out = new long[SECONDS];
        for (int k = 0; k < SECONDS; k++) out[k] = in[(at + k) % SECONDS];
        return out;
    }

    /** Buffer % per second, oldest first, always 60 long. */
    public int[] percents() {
        int[] out = new int[SECONDS];
        for (int k = 0; k < SECONDS; k++) out[k] = pct[(at + k) % SECONDS];
        return out;
    }
}
