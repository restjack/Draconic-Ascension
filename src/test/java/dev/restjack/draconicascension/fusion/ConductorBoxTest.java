package dev.restjack.draconicascension.fusion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #265: the Fusion Conductor's render box is its own block without beams, and spans its beam targets with them. */
class ConductorBoxTest {
    @Test
    void ownBlockWithoutBeams() {
        assertArrayEquals(new double[]{9.75, 63.75, -5.25, 11.25, 65.25, -3.75}, ConductorBox.of(10, 64, -5, new int[0]), 1e-12);
    }

    @Test
    void spansEveryInjectorItPowers() {
        // injectors one block down and up to 8 away on each side
        int[] t = {2, 63, -5, 18, 63, -5, 10, 63, -13, 10, 63, 3};
        assertArrayEquals(new double[]{2, 63, -13, 19, 65.25, 4}, ConductorBox.of(10, 64, -5, t), 1e-12);
    }

    @Test
    void holdsTheCrystalRingAndArcs() {
        double[] b = ConductorBox.of(0, 0, 0, new int[0]);
        // ring radius 0.3 about the middle; arcs end at the core frame's top corners (0.06 / 0.94, y -0.06), jitter 0.18
        assertTrue(b[0] <= 0.5 - 0.3 && b[3] >= 0.5 + 0.3);
        assertTrue(b[1] <= -0.06 - 0.09 && b[0] <= 0.06 - 0.18 && b[3] >= 0.94 + 0.18);
    }
}
