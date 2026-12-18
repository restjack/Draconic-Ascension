package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #578: the build helper's spots and how long it shows. */
class QuarryGhostPartsTest {
    @Test
    void eightCasingsRoundAndTheCrystalOnTop() {
        Set<String> seen = new HashSet<>();
        int casings = 0, crystals = 0;
        for (QuarryGhostParts.Spot s : QuarryGhostParts.SPOTS) {
            assertTrue(seen.add(s.dx() + "," + s.dy() + "," + s.dz()), "one part a spot");
            assertFalse(s.dx() == 0 && s.dy() == 0 && s.dz() == 0, "not on the controller");
            if (s.crystal()) {
                crystals++;
                assertEquals(1, s.dy());
                assertEquals(0, s.dx());
                assertEquals(0, s.dz());
            } else {
                casings++;
                assertEquals(0, s.dy());
                assertTrue(Math.abs(s.dx()) <= 1 && Math.abs(s.dz()) <= 1);
            }
        }
        assertEquals(8, casings);
        assertEquals(1, crystals);
    }

    @Test
    void showsForAWhileAfterAUse() {
        assertFalse(QuarryGhostParts.showing(Long.MIN_VALUE, 100));
        assertTrue(QuarryGhostParts.showing(100, 100));
        assertTrue(QuarryGhostParts.showing(100, 100 + QuarryGhostParts.SHOW_TICKS - 1));
        assertFalse(QuarryGhostParts.showing(100, 100 + QuarryGhostParts.SHOW_TICKS));
        assertFalse(QuarryGhostParts.showing(100, 50), "a clock that went back");
    }
}
