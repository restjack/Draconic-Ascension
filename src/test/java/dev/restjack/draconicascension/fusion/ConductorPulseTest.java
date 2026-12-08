package dev.restjack.draconicascension.fusion;

import static org.junit.jupiter.api.Assertions.*;

import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** #70: the Fusion Conductor's own crystal pulses between 0.82 and 1.0 in a few fixed steps (one cached copy each). */
class ConductorPulseTest {
    @Test
    void pulseStaysInRangeAndUsesFewSteps() {
        TreeSet<Float> seen = new TreeSet<>();
        for (int t = 0; t < 2000; t++) {
            float f = ConductorPulse.of(t * 0.37F);
            assertTrue(f >= 0.82F - 1e-6F && f <= 1.0F + 1e-6F, "out of range: " + f);
            seen.add(f);
        }
        assertEquals(ConductorPulse.STEPS, seen.size());
        assertEquals(0.82F, seen.first(), 1e-6F);
        assertEquals(1.0F, seen.last(), 1e-6F);
    }
}
