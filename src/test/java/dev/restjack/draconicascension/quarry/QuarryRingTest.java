package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #585: the progress ring's colours and pieces, the crystal pulse's speed and the hum. */
class QuarryRingTest {
    @Test
    void colours() {
        assertEquals(QuarryFrame.PURPLE, QuarryRing.rgb(QuarryMath.State.RUNNING, true));
        assertEquals(QuarryFrame.TEAL, QuarryRing.rgb(QuarryMath.State.RESTORING, true));
        assertEquals(QuarryFrame.ORANGE, QuarryRing.rgb(QuarryMath.State.NO_POWER, true));
        assertEquals(QuarryFrame.ORANGE, QuarryRing.rgb(QuarryMath.State.STOPPED, true));
        assertEquals(QuarryFrame.ORANGE, QuarryRing.rgb(QuarryMath.State.NO_BLOCKS, true));
        assertEquals(QuarryFrame.GREEN, QuarryRing.rgb(QuarryMath.State.FINISHED, false));
        assertEquals(QuarryRing.NONE, QuarryRing.rgb(QuarryMath.State.IDLE, false));
    }

    @Test
    void piecesByLook() {
        assertEquals(QuarryRing.SEGMENTS_FULL, QuarryRing.segments(QuarryFrame.Look.FULL));
        assertEquals(QuarryRing.SEGMENTS_LIGHT, QuarryRing.segments(QuarryFrame.Look.LIGHT));
        assertEquals(0, QuarryRing.segments(QuarryFrame.Look.OFF));
        assertEquals(0, QuarryRing.lit(0, 48));
        assertEquals(1, QuarryRing.lit(0.001, 48), "any start shows");
        assertEquals(24, QuarryRing.lit(0.5, 48));
        assertEquals(48, QuarryRing.lit(1, 48));
        assertEquals(48, QuarryRing.lit(2, 48));
        assertEquals(0, QuarryRing.lit(Double.NaN, 48));
    }

    @Test
    void pulseFollowsSpeed() {
        assertEquals(1, QuarryRing.pulseRate(1, 1, 50), 1e-9);
        assertEquals(2, QuarryRing.pulseRate(1, 3, 50), 1e-9);
        assertEquals(3, QuarryRing.pulseRate(5, 1, 50), 1e-9, "at most three times");
        assertEquals(0.5, QuarryRing.pulseRate(0.1, 1, 50), 1e-9, "at least half");
        assertTrue(QuarryRing.pulseRate(1.5, 1, 50) > QuarryRing.pulseRate(1, 1, 50));
    }

    @Test
    void humFollowsTheSoundVolume() {
        assertEquals(QuarryRing.HUM_VOLUME, QuarryRing.humVolume(QuarryVolume.FULL), 1e-6);
        assertEquals(0, QuarryRing.humVolume(0), 1e-6);
        assertTrue(QuarryRing.humPitch(true) < QuarryRing.humPitch(false), "restoring a little lower");
    }
}
