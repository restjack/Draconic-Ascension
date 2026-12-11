package dev.restjack.draconicascension.elevator;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #358: the Elevator Crystal target search (up, down, the floor limit, headroom, the nearest wins) and the tier numbers. */
class ElevatorMathTest {
    private static final ElevatorMath.Tuning U = ElevatorMath.Tuning.DEFAULT;
    private static final int MIN = -64, MAX = 319;

    /** A column: open air except the heights set. */
    static final class Col implements ElevatorMath.Column {
        final Map<Integer, ElevatorMath.Cell> cells = new HashMap<>();

        Col el(int... ys) {
            for (int y : ys) cells.put(y, ElevatorMath.Cell.ELEVATOR);
            return this;
        }

        Col solid(int from, int to) {
            for (int y = from; y <= to; y++) cells.put(y, ElevatorMath.Cell.SOLID);
            return this;
        }

        @Override
        public ElevatorMath.Cell at(int y) {
            return cells.getOrDefault(y, ElevatorMath.Cell.OPEN);
        }
    }

    static ElevatorMath.Target find(Col c, int from, boolean up, int range, int floor) {
        return ElevatorMath.find(from, up, range, floor, MIN, MAX, c);
    }

    static void found(int y, ElevatorMath.Target t) {
        assertEquals(ElevatorMath.Outcome.FOUND, t.outcome());
        assertEquals(y, t.y());
    }

    @Test
    void upAndDown() {
        Col c = new Col().el(0, 5, 12);
        found(5, find(c, 0, true, 24, 16));
        found(12, find(c, 5, true, 24, 16));
        found(5, find(c, 12, false, 24, 16));
        found(0, find(c, 5, false, 24, 16));
        assertEquals(ElevatorMath.Outcome.NONE, find(c, 12, true, 24, 16).outcome(), "nothing above the top one");
        assertEquals(ElevatorMath.Outcome.NONE, find(c, 0, false, 24, 16).outcome(), "nothing below the bottom one");
    }

    @Test
    void nearestWins() {
        Col c = new Col().el(0, 4, 8, 20);
        found(4, find(c, 0, true, 24, 16));
        found(8, find(c, 20, false, 24, 16));
    }

    @Test
    void floorLimit() {
        // 16 solid blocks between: allowed; 17: too many
        Col ok = new Col().el(0, 19).solid(3, 18);
        found(19, find(ok, 0, true, 24, 16));
        found(0, find(ok, 19, false, 24, 16));
        Col thick = new Col().el(0, 20).solid(3, 19);
        assertEquals(ElevatorMath.Outcome.NONE, find(thick, 0, true, 24, 16).outcome(), "17 blocks of floor");
        assertEquals(ElevatorMath.Outcome.NONE, find(thick, 20, false, 24, 16).outcome(), "17 blocks of floor, down");
        found(20, find(thick, 0, true, 24, 17));
        // air does not count as floor, only solid blocks
        Col tall = new Col().el(0, 23).solid(5, 6).solid(14, 15);
        found(23, find(tall, 0, true, 24, 4));
        assertEquals(ElevatorMath.Outcome.NONE, find(tall, 0, true, 24, 3).outcome());
        found(0, find(new Col().el(0, 3), 3, false, 24, 0)); // no floor between at all
    }

    @Test
    void blockedHeadroomIsSkipped() {
        // the one at 5 has a block on top of it: skipped (it counts as floor), the next one is found
        Col c = new Col().el(0, 5, 10).solid(6, 6);
        found(10, find(c, 0, true, 24, 16));
        // a block 2 above blocks it too
        found(10, find(new Col().el(0, 5, 10).solid(7, 7), 0, true, 24, 16));
        // the only one is blocked: the result says so
        Col only = new Col().el(0, 5).solid(7, 7);
        assertEquals(ElevatorMath.Outcome.BLOCKED, find(only, 0, true, 24, 16).outcome());
        // going down onto one right under the start: the start itself is its "ceiling"
        assertEquals(ElevatorMath.Outcome.BLOCKED, find(new Col().el(0, 1), 1, false, 24, 16).outcome());
        found(-3, find(new Col().el(-3, 0), 0, false, 24, 16));
        // a skipped one counts as floor: one block of floor allowed, the blocked crystal and its lid are two
        assertEquals(ElevatorMath.Outcome.BLOCKED, find(c, 0, true, 24, 1).outcome());
        // the world's top is open headroom
        found(MAX, find(new Col().el(MAX - 3, MAX), MAX - 3, true, 24, 16));
    }

    @Test
    void rangeAndWorldEdge() {
        Col c = new Col().el(0, 30);
        assertEquals(ElevatorMath.Outcome.NONE, find(c, 0, true, 24, 16).outcome(), "30 is past 24");
        found(30, find(c, 0, true, 30, 16));
        found(0, find(c, 30, false, 30, 16));
        assertEquals(ElevatorMath.Outcome.NONE, ElevatorMath.find(MIN + 2, false, 24, 16, MIN, MAX, new Col().el(MIN + 2)).outcome(),
                "stops at the bottom of the world");
    }

    @Test
    void tiersRaiseRange() {
        assertEquals(24, ElevatorMath.range(U, 0));
        assertEquals(48, ElevatorMath.range(U, 1));
        assertEquals(96, ElevatorMath.range(U, 2));
        assertEquals(256, ElevatorMath.range(U, 3));
        assertEquals(16, U.floor(), "the issue's 16 blocks of floor");
        for (int t = 1; t < ElevatorMath.TIERS; t++) {
            assertTrue(ElevatorMath.range(U, t) > ElevatorMath.range(U, t - 1), "tier " + t + " looks farther");
            assertTrue(ElevatorMath.cost(U, t, false) > ElevatorMath.cost(U, t - 1, false), "tier " + t + " costs more");
            assertTrue(ElevatorMath.buffer(U, t) > ElevatorMath.buffer(U, t - 1), "tier " + t + " holds more");
        }
        assertEquals(0, ElevatorMath.cost(U, 3, true), "Creative pays nothing");
        assertEquals(ElevatorMath.range(U, 3), ElevatorMath.range(U, 9), "out-of-range tiers are held in range");
        // a Drake crystal misses one 30 blocks up that a Wyvern one reaches
        Col c = new Col().el(0, 30);
        assertFalse(find(c, 0, true, ElevatorMath.range(U, 0), U.floor()).found());
        assertTrue(find(c, 0, true, ElevatorMath.range(U, 1), U.floor()).found());
        ElevatorMath.Tuning silly = new ElevatorMath.Tuning(new int[]{0, 0, 9999, 0}, 16, U.cost(), U.buffer(), 10);
        assertEquals(1, ElevatorMath.range(silly, 0));
        assertEquals(ElevatorMath.MAX_RANGE, ElevatorMath.range(silly, 2));
    }

    @Test
    void cooldown() {
        assertFalse(ElevatorMath.coolingDown(100, Long.MIN_VALUE, 10), "never used");
        assertTrue(ElevatorMath.coolingDown(100, 100, 10));
        assertTrue(ElevatorMath.coolingDown(109, 100, 10));
        assertFalse(ElevatorMath.coolingDown(110, 100, 10));
        assertFalse(ElevatorMath.coolingDown(5, 100, 10), "a clock that went back is free");
    }
}
