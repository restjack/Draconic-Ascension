package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #511 part 3: the quarry animation's shared numbers ({@link QuarryFrame}) and the client setting's default. */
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

    /** #557: a head's break effect rides in its heads update (on the block the beams aim at), once a BREAK_GAP. */
    @Test
    void breaksRideWithTheHeads() {
        long n = QuarryFrame.NO_HEAD, never = Long.MIN_VALUE;
        long[] at = {11L, 22L, n};
        int[] state = {5, 7, 9};
        assertArrayEquals(new int[]{5, 7, 0}, QuarryFrame.breaksWith(at, state, new long[]{never, never, never}, 100), "no block: no effect");
        assertArrayEquals(new int[]{0, 7, 0}, QuarryFrame.breaksWith(at, state, new long[]{100 - QuarryFrame.BREAK_GAP + 1, 100 - QuarryFrame.BREAK_GAP, never}, 100),
                "the first had one too lately");
        assertArrayEquals(new int[]{5, 0, 0}, QuarryFrame.breaksWith(at, new int[]{5, 0, 9}, new long[]{never, never, never}, 100), "nothing mined yet: none");
        assertEquals(0, QuarryFrame.breaksWith(new long[0], state, new long[0], 100).length);
    }

    /** #557: the beam point glides to its block and is on it (within a tenth of a block) before the next heads update. */
    @Test
    void aimReachesItsBlockBeforeTheNextUpdate() {
        double x = 0;
        for (int i = 0; i < QuarryFrame.HEAD_GAP; i++) {
            double next = QuarryFrame.aimStep(x, 8);
            assertTrue(next > x && next <= 8, "goes toward it");
            x = next;
        }
        assertTrue(8 - x < 0.1, "on the block by the next update: " + x);
        assertTrue(QuarryFrame.aimStep(0, 8) < 8, "a glide, not a jump");
        assertEquals(8.0, QuarryFrame.aimStep(7.97, 8), "snaps on when close");
        assertEquals(-3.0, QuarryFrame.aimStep(-3, -3));
    }

    /** #574: a head putting land back is teal; low power and done keep amber and green; Restore counts as at work. */
    @Test
    void restoreColour() {
        assertEquals(QuarryFrame.TEAL, QuarryFrame.headRgb(QuarryFrame.PURPLE, true, false, false));
        assertEquals(QuarryFrame.PURPLE, QuarryFrame.headRgb(QuarryFrame.PURPLE, false, false, false), "mining stays purple");
        assertEquals(QuarryFrame.ORANGE, QuarryFrame.headRgb(QuarryFrame.ORANGE, true, true, false), "low power wins");
        assertEquals(QuarryFrame.GREEN, QuarryFrame.headRgb(QuarryFrame.GREEN, true, false, true), "done wins");
        assertEquals(QuarryFrame.TEAL, QuarryFrame.laserRgb(true));
        assertEquals(QuarryFrame.LASER, QuarryFrame.laserRgb(false));
        for (int c : new int[]{QuarryFrame.PURPLE, QuarryFrame.ORANGE, QuarryFrame.GREEN, QuarryFrame.LASER, QuarryFrame.RED})
            assertNotEquals(c, QuarryFrame.TEAL, "teal reads apart");
        assertTrue(QuarryFrame.working(QuarryMath.State.RUNNING));
        assertTrue(QuarryFrame.working(QuarryMath.State.RESTORING));
        assertFalse(QuarryFrame.working(QuarryMath.State.NO_BLOCKS), "waiting for blocks: no beams");
        assertFalse(QuarryFrame.working(QuarryMath.State.FINISHED));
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
        assertTrue(QuarryFrame.Look.FULL.extras());
        assertFalse(QuarryFrame.Look.LIGHT.extras(), "Light: no sparks");
        assertFalse(QuarryFrame.Look.OFF.extras(), "Off: each head's beam only");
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
}
