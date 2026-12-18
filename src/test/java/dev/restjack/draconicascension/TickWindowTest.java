package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #587: the game-tick power meter: averaged over the last second of game ticks, however often its machine ticks. */
class TickWindowTest {
    @Test
    void steadyDrawReadsAsItsRate() {
        TickWindow io = new TickWindow();
        for (int t = 100; t < 130; t++) io.add(24, t);
        assertEquals(24, io.average(130));
        assertEquals(0, new TickWindow().average(130), "nothing came in");
    }

    @Test
    void manyMachineTicksInOneGameTickAddUp() {
        TickWindow io = new TickWindow();
        // a machine sped up 16x: its tick (and its draw) runs 16 times each game tick
        for (int t = 0; t < 40; t++) for (int k = 0; k < 16; k++) io.add(100, t);
        assertEquals(1600, io.average(40));
    }

    @Test
    void theTickInProgressIsLeftOut() {
        TickWindow io = new TickWindow();
        for (int t = 0; t < 20; t++) io.add(20, t);
        io.add(1_000_000, 20);
        assertEquals(20, io.average(20), "the tick in progress does not count yet");
        assertEquals(20 * 19 / 20 + 1_000_000 / 20, io.average(21), "once it is over, it does");
    }

    @Test
    void fallsToZeroASecondAfterItStops() {
        TickWindow io = new TickWindow();
        for (int t = 0; t < 20; t++) io.add(40, t);
        assertEquals(40, io.average(20));
        assertEquals(20, io.average(30), "half the second had power");
        assertEquals(0, io.average(41));
        assertEquals(0, io.average(5000), "a long pause clears it");
    }

    @Test
    void neverOverflows() {
        TickWindow io = new TickWindow();
        for (int t = 0; t < 25; t++) {
            io.add(Long.MAX_VALUE, t);
            io.add(Long.MAX_VALUE, t);
        }
        assertEquals(Long.MAX_VALUE / TickWindow.SPAN, io.average(25));
    }

    @Test
    void aTickCounterThatGoesBackStartsAgain() {
        TickWindow io = new TickWindow();
        for (int t = 1000; t < 1020; t++) io.add(10, t);
        io.add(10, 5); // the server tick was reset (a new world)
        assertEquals(0, io.average(5));
        assertEquals(10 / TickWindow.SPAN, io.average(6));
    }
}
