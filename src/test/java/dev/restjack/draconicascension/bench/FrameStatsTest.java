package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** #223: the FPS bench's numbers on known frame times. */
class FrameStatsTest {
    @Test
    void steadyFrames() {
        double[] t = new double[600];
        Arrays.fill(t, 10);
        FrameStats f = FrameStats.of(t);
        assertEquals(600, f.frames());
        assertEquals(6, f.seconds(), 1e-9);
        assertEquals(100, f.avgFps(), 1e-9);
        assertEquals(100, f.low1Fps(), 1e-9);
        assertEquals(10, f.medianMs(), 1e-9);
        assertEquals(10, f.p99Ms(), 1e-9);
        assertEquals(10, f.maxMs(), 1e-9);
    }

    @Test
    void slowFramesPullTheLowAndP99() {
        // 1 .. 100 ms, shuffled: 5050 ms in all
        double[] t = new double[100];
        for (int i = 0; i < 100; i++) t[i] = (i * 37) % 100 + 1;
        FrameStats f = FrameStats.of(t);
        assertEquals(100, f.frames());
        assertEquals(1000.0 * 100 / 5050, f.avgFps(), 1e-9);
        assertEquals(50.5, f.medianMs(), 1e-9); // (50 + 51) / 2
        assertEquals(99, f.p99Ms(), 1e-9); // rank ceil(99) = 99
        assertEquals(10, f.low1Fps(), 1e-9); // slowest 1% = one frame of 100 ms
        assertEquals(100, f.maxMs(), 1e-9);
    }

    @Test
    void lowIsTheMeanOfTheSlowestOnePercent() {
        // 1000 frames: 980 at 5 ms, 10 at 20 ms, 10 at 30 ms; the slowest 1% is the ten 30 ms frames
        double[] t = new double[1000];
        Arrays.fill(t, 5);
        for (int i = 0; i < 10; i++) {
            t[100 * i] = 20;
            t[100 * i + 1] = 30;
        }
        FrameStats f = FrameStats.of(t);
        assertEquals(1000.0 / 30, f.low1Fps(), 1e-9);
        assertEquals(20, f.p99Ms(), 1e-9); // rank 990 of 1000: the last 20 ms frame
        assertEquals(5, f.medianMs(), 1e-9);
        assertEquals(1000.0 * 1000 / (980 * 5 + 10 * 20 + 10 * 30), f.avgFps(), 1e-9);
    }

    @Test
    void oddCountMedianAndOnlyTheCountedFrames() {
        double[] t = {4, 1, 3, 2, 5, 999, 999}; // the last two are past count
        FrameStats f = FrameStats.of(t, 5);
        assertEquals(5, f.frames());
        assertEquals(3, f.medianMs(), 1e-9);
        assertEquals(5, f.p99Ms(), 1e-9);
        assertEquals(200, f.low1Fps(), 1e-9);
        assertEquals(1000.0 * 5 / 15, f.avgFps(), 1e-9);
    }

    @Test
    void noFrames() {
        assertEquals(FrameStats.EMPTY, FrameStats.of(new double[0]));
        assertEquals(0, FrameStats.of(new double[]{1, 2}, 0).frames());
    }
}
