package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #511 part 3: the frame animation's maths ({@link QuarryFrame}) and the client setting's default. */
class QuarryFrameTest {
    @Test
    void settingDefaultsToFull() throws IOException {
        assertEquals(QuarryFrame.Look.FULL, QuarryFrame.Look.DEFAULT);
        String look = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/LookConfig.java"));
        assertTrue(look.contains(".defineEnum(\"frameAnimation\", QuarryFrame.Look.DEFAULT)"), "the client setting starts at the default");
        assertTrue(look.contains("? QUARRY_FRAME.get() : QuarryFrame.Look.DEFAULT"), "FULL while the file is not loaded");
    }

    @Test
    void looksShowWhatTheySay() {
        assertTrue(QuarryFrame.Look.FULL.frame() && QuarryFrame.Look.FULL.extras());
        assertTrue(QuarryFrame.Look.LIGHT.frame() && !QuarryFrame.Look.LIGHT.extras(), "Light: the frame, no moving extras");
        assertTrue(!QuarryFrame.Look.OFF.frame() && !QuarryFrame.Look.OFF.extras(), "Off: the laser only");
    }

    @Test
    void pylonFillFollowsTheLayers() {
        // a piece from y 10 down to y 1 (10 layers), 256 cells a layer
        assertEquals(0, QuarryFrame.fillStep(10, 1, 10, 0, 256), "nothing mined yet");
        assertEquals(8, QuarryFrame.fillStep(10, 1, 5, 0, 256), "half the layers");
        assertEquals(QuarryFrame.FILL_STEPS - 1, QuarryFrame.fillStep(10, 1, 1, 200, 256), "nearly done");
        assertEquals(QuarryFrame.FILL_STEPS, QuarryFrame.fillStep(10, 1, 0, 0, 256), "past the floor: full");
        assertEquals(0, QuarryFrame.fillStep(0, 1, 0, 0, 256), "nothing above the floor");
        int last = -1;
        for (int y = 10; y >= 1; y--)
            for (int cell = 0; cell < 256; cell += 64) {
                int f = QuarryFrame.fillStep(10, 1, y, cell, 256);
                assertTrue(f >= last, "the fill never goes back");
                last = f;
            }
    }

    @Test
    void pylonColourGoesPurpleToOrange() {
        assertEquals(QuarryFrame.PURPLE, QuarryFrame.fillRgb(0));
        assertEquals(QuarryFrame.ORANGE, QuarryFrame.fillRgb(QuarryFrame.FILL_STEPS));
        assertEquals(QuarryFrame.ORANGE, QuarryFrame.fillRgb(99), "clamped");
        int mid = QuarryFrame.fillRgb(QuarryFrame.FILL_STEPS / 2);
        assertTrue((mid >> 16 & 255) > (QuarryFrame.PURPLE >> 16 & 255) && (mid & 255) < (QuarryFrame.PURPLE & 255), "half way between");
    }

    @Test
    void gantryGoesBackAndForth() {
        assertEquals(0, QuarryFrame.gantry(0, false), 1e-6);
        int span = QuarryFrame.GANTRY_TICKS * QuarryFrame.HEAD_RATIO;
        assertEquals(1, QuarryFrame.gantry(span, false), 1e-6, "at the far end");
        assertEquals(0.5, QuarryFrame.gantry(span / 2.0, false), 1e-6);
        assertEquals(0.5, QuarryFrame.gantry(span * 1.5, false), 1e-6, "on the way back");
        assertEquals(0, QuarryFrame.gantry(span * 2, false), 1e-6, "home again");
        assertEquals(1, QuarryFrame.head(QuarryFrame.GANTRY_TICKS, false), 1e-6, "the head crosses faster");
        for (double t = 0; t < 5000; t += 7) {
            float g = QuarryFrame.gantry(t, false);
            assertTrue(g >= 0 && g <= 1);
        }
    }

    @Test
    void scanSlowsOnLowPower() {
        assertEquals(1F, QuarryFrame.scanSpeed(false));
        assertTrue(QuarryFrame.scanSpeed(true) < 1F);
        double t = QuarryFrame.SCAN_ROUND_TICKS / 4.0;
        assertEquals(0.25, QuarryFrame.scanLight(t, false), 1e-6);
        assertEquals(0.25 * QuarryFrame.scanSpeed(true), QuarryFrame.scanLight(t, true), 1e-6, "a quarter as far on low power");
        assertEquals(0.5, QuarryFrame.scanLine(QuarryFrame.SCAN_DOWN_TICKS / 2.0, false), 1e-6);
        assertTrue(QuarryFrame.scanLine(QuarryFrame.SCAN_DOWN_TICKS / 2.0, true) < 0.5);
        assertEquals(QuarryFrame.gantry(100 * QuarryFrame.scanSpeed(true), false), QuarryFrame.gantry(100, true), 1e-6, "the gantry slows too");
    }

    @Test
    void lowPowerHasAGap() {
        long cost = 1000;
        double speed = 4; // 4000 OP a second; low under 5 s (20000), normal again over 10 s (40000)
        assertFalse(QuarryFrame.lowPower(false, 30_000, cost, speed));
        assertTrue(QuarryFrame.lowPower(false, 19_999, cost, speed));
        assertTrue(QuarryFrame.lowPower(true, 30_000, cost, speed), "stays low until twice the line");
        assertFalse(QuarryFrame.lowPower(true, 40_000, cost, speed));
        assertFalse(QuarryFrame.lowPower(false, 0, 0, speed), "free (Creative) is never low");
    }

    @Test
    void foldWalkUnfoldTiming() {
        int walk = QuarryFrame.walkTicks(16);
        assertEquals(12, walk, "a chunk over: 16 x 0.75 ticks");
        assertEquals(QuarryFrame.WALK_MIN, QuarryFrame.walkTicks(1));
        assertEquals(QuarryFrame.WALK_MAX, QuarryFrame.walkTicks(1000));
        assertEquals(QuarryFrame.Phase.FOLD, QuarryFrame.walk(0, walk).phase());
        assertEquals(1, QuarryFrame.walk(0, walk).size(), 1e-6, "starts open");
        assertEquals(0.5, QuarryFrame.walk(QuarryFrame.FOLD_TICKS / 2.0, walk).size(), 1e-6);
        QuarryFrame.Step w = QuarryFrame.walk(QuarryFrame.FOLD_TICKS + walk / 2.0, walk);
        assertEquals(QuarryFrame.Phase.WALK, w.phase());
        assertEquals(0.5, w.amount(), 1e-6);
        assertEquals(0, w.size(), 1e-6, "folded while it walks");
        QuarryFrame.Step u = QuarryFrame.walk(QuarryFrame.FOLD_TICKS + walk + QuarryFrame.FOLD_TICKS / 4.0, walk);
        assertEquals(QuarryFrame.Phase.UNFOLD, u.phase());
        assertEquals(0.25, u.size(), 1e-6);
        assertEquals(QuarryFrame.Phase.STAND, QuarryFrame.walk(QuarryFrame.moveTicks(walk), walk).phase());
        assertEquals(1, QuarryFrame.walk(QuarryFrame.moveTicks(walk) + 500, walk).size(), 1e-6);
    }

    @Test
    void scanLightRunsRoundTheRails() {
        double[] a = QuarryFrame.round(0, 0, 10, 10, 0);
        assertArrayEquals(new double[]{0, 0}, a, 1e-9);
        assertArrayEquals(new double[]{10, 0}, QuarryFrame.round(0, 0, 10, 10, 0.25F), 1e-5);
        assertArrayEquals(new double[]{10, 10}, QuarryFrame.round(0, 0, 10, 10, 0.5F), 1e-5);
        assertArrayEquals(new double[]{0, 10}, QuarryFrame.round(0, 0, 10, 10, 0.75F), 1e-5);
        assertArrayEquals(new double[]{0, 0}, QuarryFrame.round(0, 0, 10, 10, 1F), 1e-5, "round once");
    }

    @Test
    void eventsAreRateLimited() {
        assertTrue(QuarryFrame.due(100, Long.MIN_VALUE, QuarryFrame.ORE_GAP), "the first is due");
        assertFalse(QuarryFrame.due(105, 100, QuarryFrame.ORE_GAP));
        assertTrue(QuarryFrame.due(110, 100, QuarryFrame.ORE_GAP));
        assertTrue(QuarryFrame.due(50, 100, QuarryFrame.ORE_GAP), "the clock went back (time set): due again");
        int sent = 0;
        long last = Long.MIN_VALUE;
        for (long t = 0; t < 200; t++) // an ore every tick for 10 s
            if (QuarryFrame.due(t, last, QuarryFrame.ORE_GAP)) {
                sent++;
                last = t;
            }
        assertEquals(200 / QuarryFrame.ORE_GAP, sent, "two flashes a second at most");
    }

    @Test
    void mufflerHookTurnsTheSoundDown() {
        assertTrue(QuarryFrame.walkVolume(false) <= 0.5F, "quiet");
        assertTrue(QuarryFrame.walkVolume(true) < QuarryFrame.walkVolume(false));
    }
}
