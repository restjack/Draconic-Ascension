package dev.restjack.draconicascension.bench;

import java.util.Arrays;

/**
 * Dev tool (#223): the numbers of one bench step from its frame times (ms), no Minecraft classes.
 * <ul>
 *   <li>{@code avgFps}: frames / seconds recorded (1000 / the mean frame time).</li>
 *   <li>{@code low1Fps}: the "1% low": 1000 / the mean of the slowest 1% of frames (at least one frame).</li>
 *   <li>{@code medianMs}: the middle frame time (the mean of the two middle ones for an even count).</li>
 *   <li>{@code p99Ms}: the 99th percentile frame time, nearest rank (the frame at rank ceil(0.99 n) of n, slowest last).</li>
 * </ul>
 */
public record FrameStats(int frames, double seconds, double avgFps, double low1Fps, double medianMs, double p99Ms, double maxMs) {
    public static final FrameStats EMPTY = new FrameStats(0, 0, 0, 0, 0, 0, 0);

    public static FrameStats of(double[] frameMs, int count) {
        if (count <= 0) return EMPTY;
        double[] t = Arrays.copyOf(frameMs, count);
        Arrays.sort(t);
        double sum = 0;
        for (double v : t) sum += v;
        int n = t.length;
        double median = n % 2 == 1 ? t[n / 2] : (t[n / 2 - 1] + t[n / 2]) / 2;
        double p99 = t[Math.max(0, (int) Math.ceil(0.99 * n) - 1)];
        int worst = Math.max(1, (int) Math.ceil(n / 100.0));
        double worstSum = 0;
        for (int i = n - worst; i < n; i++) worstSum += t[i];
        return new FrameStats(n, sum / 1000, sum > 0 ? 1000.0 * n / sum : 0, worstSum > 0 ? 1000.0 * worst / worstSum : 0,
                median, p99, t[n - 1]);
    }

    public static FrameStats of(double... frameMs) {
        return of(frameMs, frameMs.length);
    }
}
