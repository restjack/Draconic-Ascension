package dev.restjack.draconicascension.pedestal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #429: the pedestal's idle look (no portal open or loading) and the half-second fade to and from the full look. */
class PedestalLookTest {
    private static final int F = PedestalLook.FADE_TICKS;

    @Test
    void settledLookFollowsTheFlagsAtOnce() {
        assertEquals(0, PedestalLook.amount(false, PedestalLook.SETTLED, 1000));
        assertEquals(1, PedestalLook.amount(true, PedestalLook.SETTLED, 1000));
    }

    /** The first sync after a chunk loads never fades: an open pedestal shows the full look at once, an idle one idles. */
    @Test
    void firstSyncIsSettled() {
        assertEquals(PedestalLook.SETTLED, PedestalLook.start(true, false, true, PedestalLook.SETTLED, 500));
        assertEquals(PedestalLook.SETTLED, PedestalLook.start(true, false, false, 123, 500));
    }

    @Test
    void noChangeKeepsTheFade() {
        assertEquals(PedestalLook.SETTLED, PedestalLook.start(false, false, false, PedestalLook.SETTLED, 500));
        assertEquals(480, PedestalLook.start(false, true, true, 480, 500));
    }

    @Test
    void openingFadesInOverHalfASecond() {
        double s = PedestalLook.start(false, false, true, PedestalLook.SETTLED, 100);
        assertEquals(100, s);
        assertEquals(0, PedestalLook.amount(true, s, 100));
        assertEquals(0.5F, PedestalLook.amount(true, s, 100 + F / 2.0), 1e-6);
        assertEquals(1, PedestalLook.amount(true, s, 100 + F));
        assertEquals(1, PedestalLook.amount(true, s, 100 + 10 * F));
        assertEquals(10, F, "half a second");
    }

    @Test
    void closingFadesOut() {
        double s = PedestalLook.start(false, true, false, PedestalLook.SETTLED, 200);
        assertEquals(1, PedestalLook.amount(false, s, 200));
        assertEquals(0.3F, PedestalLook.amount(false, s, 207), 1e-6);
        assertEquals(0, PedestalLook.amount(false, s, 200 + F));
    }

    /** Closing halfway through the fade-in goes back down from where it was: no jump. */
    @Test
    void aChangeMidFadeNeverJumps() {
        double in = PedestalLook.start(false, false, true, PedestalLook.SETTLED, 100);
        float mid = PedestalLook.amount(true, in, 104);
        double out = PedestalLook.start(false, true, false, in, 104);
        assertEquals(mid, PedestalLook.amount(false, out, 104), 1e-6);
        assertTrue(PedestalLook.amount(false, out, 106) < mid);
        assertEquals(0, PedestalLook.amount(false, out, 104 + F));
        // and back up again
        double again = PedestalLook.start(false, false, true, out, 106);
        assertEquals(PedestalLook.amount(false, out, 106), PedestalLook.amount(true, again, 106), 1e-6);
    }

    @Test
    void amountStaysInRangeEvenIfTimeRunsBack() {
        double s = PedestalLook.start(false, false, true, PedestalLook.SETTLED, 100);
        assertEquals(0, PedestalLook.amount(true, s, 50));
        assertEquals(1, PedestalLook.amount(false, s, 50));
    }

    @Test
    void easeIsSmoothAndClamped() {
        assertEquals(0, PedestalLook.ease(0));
        assertEquals(1, PedestalLook.ease(1));
        assertEquals(0.5F, PedestalLook.ease(0.5F), 1e-6);
        assertEquals(0, PedestalLook.ease(-1));
        assertEquals(1, PedestalLook.ease(2));
        float last = 0;
        for (int i = 1; i <= 20; i++) {
            float e = PedestalLook.ease(i / 20F);
            assertTrue(e >= last);
            last = e;
        }
    }
}
