package dev.restjack.draconicascension.respawn;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.respawn.RespawnLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** Chaos Guardian respawn: compass points, cooldown, repeat-fight scaling and the island store. */
class RespawnLogicTest {
    @Test
    void compassPoints() {
        assertEquals(Point.NORTH, compassPoint(0, 0, -5));
        assertEquals(Point.SOUTH, compassPoint(0, 0, 5));
        assertEquals(Point.EAST, compassPoint(5, 0, 0));
        assertEquals(Point.WEST, compassPoint(-5, 0, 0));
        assertEquals(Point.EAST, compassPoint(MIN_DIST, 0, AXIS_TOLERANCE), "1 block off the line is fine");
        assertEquals(Point.NORTH, compassPoint(-AXIS_TOLERANCE, MAX_DY, -MAX_DIST), "edges are inclusive");
        assertEquals(Point.SOUTH, compassPoint(0, -MAX_DY, 7), "below the centre too");
    }

    @Test
    void offCompassPoints() {
        assertNull(compassPoint(0, 0, 0), "the centre itself");
        assertNull(compassPoint(0, 0, MIN_DIST - 1), "too close");
        assertNull(compassPoint(MAX_DIST + 1, 0, 0), "too far");
        assertNull(compassPoint(5, 0, AXIS_TOLERANCE + 1), "too far off the line");
        assertNull(compassPoint(5, 0, 5), "diagonal");
        assertNull(compassPoint(5, MAX_DY + 1, 0), "too high");
    }

    @Test
    void needsAllFour() {
        assertTrue(allFour(List.of(Point.NORTH, Point.EAST, Point.SOUTH, Point.WEST)));
        assertFalse(allFour(List.of(Point.NORTH, Point.EAST, Point.SOUTH)));
        assertFalse(allFour(List.of(Point.NORTH, Point.NORTH, Point.EAST, Point.SOUTH)), "two on one side don't count twice");
        assertEquals(3, covered(List.of(Point.NORTH, Point.NORTH, Point.EAST, Point.SOUTH)));
        assertEquals(0, covered(List.of()));
    }

    @Test
    void cooldown() {
        long hour = 3_600_000L, broken = 1_000_000_000L;
        assertEquals(24 * hour, cooldownLeft(broken, broken, 24), "just broken");
        assertEquals(hour, cooldownLeft(broken, broken + 23 * hour, 24));
        assertEquals(0, cooldownLeft(broken, broken + 24 * hour, 24), "ready on the hour");
        assertEquals(0, cooldownLeft(broken, broken + 100 * hour, 24));
        assertEquals(0, cooldownLeft(0, broken, 24), "never recorded (beaten before this feature): no cooldown");
        assertEquals(0, cooldownLeft(broken, broken, 0), "cooldown 0 = off");
        assertEquals(720 * hour, cooldownLeft(broken, broken, 720), "the config maximum doesn't overflow");
    }

    @Test
    void formatsTimeLeft() {
        assertEquals("under 1 min", formatLeft(59_000));
        assertEquals("12 min", formatLeft(12 * 60_000L));
        assertEquals("3 h 5 min", formatLeft((3 * 60 + 5) * 60_000L));
    }

    @Test
    void scaling() {
        assertEquals(0, bonusPercent(true, 1, 25, 100), "first fight: no bonus");
        assertEquals(25, bonusPercent(true, 2, 25, 100));
        assertEquals(50, bonusPercent(true, 3, 25, 100));
        assertEquals(100, bonusPercent(true, 5, 25, 100), "cap reached on the 5th fight");
        assertEquals(100, bonusPercent(true, 50, 25, 100), "stays at the cap");
        assertEquals(0, bonusPercent(false, 5, 25, 100), "off by default");
        assertEquals(30, bonusPercent(true, 4, 10, 100), "custom step");
        assertEquals(40, bonusPercent(true, 9, 25, 40), "custom cap");
        assertEquals(100, bonusPercent(true, Integer.MAX_VALUE, 1000, 100), "no overflow");
        assertEquals(1.25, multiplier(25), 1e-9);
        assertEquals(2.0, multiplier(100), 1e-9);
    }

    @Test
    void storeSavesAndLoads() {
        IslandStore s = new IslandStore();
        s.recordBroken(2000, 160, -4000, 123_456L);
        IslandStore.Island i = s.getOrAdd(-2000, 160, 2000);
        i.fights = 3;
        IslandStore back = IslandStore.load(s.save());
        IslandStore.Island a = back.get(2000, 160, -4000), b = back.get(-2000, 160, 2000);
        assertNotNull(a);
        assertEquals(123_456L, a.brokenAt);
        assertEquals(1, a.fights, "a recorded island has had its first fight");
        assertNotNull(b);
        assertEquals(0, b.brokenAt);
        assertEquals(3, b.fights);
        assertNull(back.get(2000, 161, -4000), "the height is part of the centre");
        assertEquals(2, back.all().size());
    }

    @Test
    void storeIgnoresBadRowsAndFindsNearby() {
        IslandStore s = IslandStore.load(List.of(new long[]{1, 2}, new long[]{100, 64, 100, 5, 0}));
        assertEquals(1, s.all().size(), "short row skipped");
        assertEquals(1, s.get(100, 64, 100).fights, "fights is at least 1");
        assertEquals(1, s.near(110, 90, 12).size());
        assertEquals(0, s.near(113, 100, 12).size());
        s.recordBroken(100, 64, 100, 77L);
        assertEquals(77L, s.get(100, 64, 100).brokenAt, "breaking again restarts the cooldown");
        assertEquals(1, s.all().size());
    }
}
