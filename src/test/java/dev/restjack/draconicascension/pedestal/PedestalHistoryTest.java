package dev.restjack.draconicascension.pedestal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PedestalHistoryTest {
    @Test
    void oneSamplePerSecondAveraged() {
        PedestalHistory h = new PedestalHistory();
        for (int t = 0; t < 19; t++) h.tick(100, 50, 100);
        assertEquals(0, h.filled());
        h.tick(2100, 50, 100); // 19 x 100 + 2100 = 4000 over 20 ticks
        assertEquals(1, h.filled());
        assertEquals(200, h.inputs()[59]);
        assertEquals(50, h.percents()[59]);
        assertEquals(0, h.inputs()[58]);
    }

    @Test
    void keepsTheLast60OldestFirst() {
        PedestalHistory h = new PedestalHistory();
        for (int s = 0; s < 75; s++) for (int t = 0; t < 20; t++) h.tick(s, s, 100);
        assertEquals(60, h.filled());
        long[] in = h.inputs();
        assertEquals(15, in[0]);
        assertEquals(74, in[59]);
        assertEquals(74, h.percents()[59]);
        assertEquals(60, in.length);
    }

    @Test
    void negativeInputCountsAsNothing() {
        PedestalHistory h = new PedestalHistory();
        for (int t = 0; t < 20; t++) h.tick(-500, 0, 100);
        assertEquals(0, h.inputs()[59]);
    }

    @Test
    void percent() {
        assertEquals(0, PedestalHistory.percent(5, 0));
        assertEquals(100, PedestalHistory.percent(200, 100));
        assertEquals(33, PedestalHistory.percent(1, 3));
        assertEquals(0, PedestalHistory.percent(-4, 10));
    }
}
