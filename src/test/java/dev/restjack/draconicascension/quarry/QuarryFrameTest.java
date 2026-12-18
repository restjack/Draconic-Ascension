package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #511 part 3: the frame animation's maths ({@link QuarryFrame}) and the client setting's default. */
class QuarryFrameTest {
    /** #535: the Beacon in #521's status colours: violet works, amber waits, red for a problem, green done. */
    @Test
    void beaconColours() {
        assertEquals(QuarryFrame.PURPLE, QuarryFrame.beaconRgb(QuarryMath.State.RUNNING, false));
        assertEquals(QuarryFrame.ORANGE, QuarryFrame.beaconRgb(QuarryMath.State.RUNNING, true), "low power: amber");
        for (QuarryMath.State s : new QuarryMath.State[]{QuarryMath.State.NO_POWER, QuarryMath.State.NO_BLOCKS, QuarryMath.State.STOPPED, QuarryMath.State.REDSTONE})
            assertEquals(QuarryFrame.ORANGE, QuarryFrame.beaconRgb(s, false), s.key());
        for (QuarryMath.State s : new QuarryMath.State[]{QuarryMath.State.OUTPUT_FULL, QuarryMath.State.PROTECTED, QuarryMath.State.BORDER})
            assertEquals(QuarryFrame.RED, QuarryFrame.beaconRgb(s, false), s.key());
        assertEquals(QuarryFrame.GREEN, QuarryFrame.beaconRgb(QuarryMath.State.FINISHED, false));
    }

    /** #526: a head shows the block it last mined while it mined within HEAD_IDLE ticks; none before or after. */
    @Test
    void headBlocksGoIdle() {
        long a = 12345L, b = 678L, n = QuarryFrame.NO_HEAD;
        long[] at = {a, b, n}, when = {100, 100 - QuarryFrame.HEAD_IDLE - 1, 100};
        assertArrayEquals(new long[]{a, n, n}, QuarryFrame.headBlocks(at, when, 3, 100), "the second went idle, the third never mined");
        assertArrayEquals(new long[]{a, n}, QuarryFrame.headBlocks(at, when, 2, 100), "only the heads at work");
        assertArrayEquals(new long[]{n}, QuarryFrame.headBlocks(at, when, 1, 100 + QuarryFrame.HEAD_IDLE + 1), "idle after HEAD_IDLE ticks");
        assertArrayEquals(new long[]{n}, QuarryFrame.headBlocks(at, when, 1, 50), "a clock that went back: none");
        assertEquals(0, QuarryFrame.headBlocks(at, when, 0, 100).length);
        assertTrue(QuarryFrame.HEAD_GAP >= 2 && QuarryFrame.HEAD_GAP <= 10, "a few packets a second at most");
        assertEquals(dev.restjack.draconicascension.ui.UiSounds.MACHINE_GAP_TICKS, QuarryFrame.BREAK_GAP, "the style guide's repeat gap");
    }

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
    void soundVolumeTurnsTheSoundDown() {
        assertTrue(QuarryFrame.walkVolume(QuarryVolume.FULL) <= 0.5F, "quiet");
        assertTrue(QuarryFrame.walkVolume(QuarryVolume.MUFFLED) < QuarryFrame.walkVolume(QuarryVolume.FULL));
        assertEquals(0F, QuarryFrame.walkVolume(0));
    }

    @Test
    void groundIsReadOnTheRingOutsideThePiece() {
        // #528: a piece x 0..15, z 32..47: its corners in the frame's order, its middle, then 8 spots just outside it
        int[][] at = QuarryFrame.groundSpots(0, 32, 15, 47);
        assertEquals(13, at.length);
        assertArrayEquals(new int[]{0, 32}, at[0]);
        assertArrayEquals(new int[]{15, 32}, at[1]);
        assertArrayEquals(new int[]{15, 47}, at[2]);
        assertArrayEquals(new int[]{0, 47}, at[3]);
        assertArrayEquals(new int[]{7, 39}, at[4]);
        for (int i = 5; i < at.length; i++) {
            boolean outside = at[i][0] < 0 || at[i][0] > 15 || at[i][1] < 32 || at[i][1] > 47;
            boolean touches = at[i][0] >= -1 && at[i][0] <= 16 && at[i][1] >= 31 && at[i][1] <= 48;
            assertTrue(outside && touches, "spot " + i + " is on the ring just outside");
        }
    }

    @Test
    void railsStayAtTheLandAfterThePitIsDug() {
        // #528: resumed after digging, the inside reads the pit floor (y 10) but the ring reads the land (y 70)
        int highest = Math.max(10, 70);
        assertEquals(73, QuarryFrame.railY(highest, 200), 1e-9, "3 over the land, not over the pit");
        assertEquals(53, QuarryFrame.railY(highest, 49), 1e-9, "never over the piece's top + 1");
    }

    @Test
    void feetFollowTheLayerDown() {
        // #525: rails at y 73, corner ground at y 70, piece bottom at y -60
        double rails = 73;
        assertEquals(69, QuarryFrame.foot(70, QuarryFrame.NO_LAYER, -60, rails), 1e-9, "not started: on the ground (4 under the rails)");
        assertEquals(69, QuarryFrame.foot(70, 72, -60, rails), 1e-9, "first layer: still 4 under the rails");
        assertEquals(40, QuarryFrame.foot(70, 40, -60, rails), 1e-9, "down to the layer being mined");
        assertEquals(12, QuarryFrame.foot(70, 12, -60, rails), 1e-9, "and further down as it goes");
        assertEquals(30, QuarryFrame.foot(30, 40, -60, rails), 1e-9, "a corner in a dip: its lower ground");
        assertEquals(-60, QuarryFrame.foot(70, -64, -60, rails), 1e-9, "never under the piece's bottom");
        double last = Double.MAX_VALUE;
        for (int y = 72; y >= -60; y--) {
            double f = QuarryFrame.foot(70, y, -60, rails);
            assertTrue(f <= last, "the foot never goes back up");
            last = f;
        }
    }
}
