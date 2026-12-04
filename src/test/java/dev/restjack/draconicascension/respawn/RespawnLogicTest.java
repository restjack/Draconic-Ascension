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

    /** M5: a grid point needs real island under it: enough End Stone columns among about 81 within 32 blocks. */
    @Test
    void islandEvidenceThreshold() {
        List<int[]> cols = evidenceColumns();
        assertEquals(81, cols.size());
        assertArrayEquals(new int[]{0, 0}, cols.get(0), "the centre column first");
        for (int[] c : cols) assertTrue(Math.abs(c[0]) <= EVIDENCE_RADIUS && Math.abs(c[1]) <= EVIDENCE_RADIUS);
        assertEquals(81, cols.stream().map(c -> c[0] + "," + c[1]).distinct().count(), "no column twice");
        assertTrue(EVIDENCE_DEPTH >= 40, "deep enough for Draconic's island (40 below the centre)");
        assertFalse(islandEvidence(cols, (dx, dz) -> false), "empty space");
        assertFalse(islandEvidence(cols, (dx, dz) -> dx == 0 && dz == 0), "one placed block under the centre is not an island");
        // exactly the threshold passes, one less fails
        int[] n = {0};
        java.util.Set<String> some = new java.util.HashSet<>();
        for (int[] c : cols) if (some.size() < EVIDENCE_MIN_COLUMNS) some.add(c[0] + "," + c[1]);
        assertTrue(islandEvidence(cols, (dx, dz) -> some.contains(dx + "," + dz)));
        some.remove(some.iterator().next());
        assertFalse(islandEvidence(cols, (dx, dz) -> some.contains(dx + "," + dz)));
        // a small build: a 16 x 16 platform under the centre covers 9 columns, still refused
        assertFalse(islandEvidence(cols, (dx, dz) -> Math.abs(dx) <= 8 && Math.abs(dz) <= 8));
        // a real island (End Stone within about 30 blocks) passes and stops early
        assertTrue(islandEvidence(cols, (dx, dz) -> {
            n[0]++;
            return dx * dx + dz * dz <= 30 * 30;
        }));
        assertTrue(n[0] < cols.size(), "stops once the answer is known: " + n[0]);
    }

    /** M5: a centre with no crystal that was never recorded (or recorded without a time) starts on cooldown. */
    @Test
    void firstSeenStartsCooldown() {
        long hour = 3_600_000L, now = 5_000_000_000L;
        assertTrue(stampFirstSeen(false, 0), "never recorded");
        assertTrue(stampFirstSeen(true, 0), "recorded without a break time (a ritual island whose crystal vanished, older data)");
        assertFalse(stampFirstSeen(true, now - hour), "a real break time is kept");
        // what the ritual does with it: stamp now, then read the cooldown
        IslandStore s = new IslandStore();
        IslandStore.Island i = s.get(10, 60, 20);
        assertNull(i);
        if (stampFirstSeen(false, 0)) i = s.recordBroken(10, 60, 20, now);
        assertEquals(24 * hour, cooldownLeft(i.brokenAt, now, 24), "full cooldown from first sight");
        assertEquals(0, cooldownLeft(i.brokenAt, now + 24 * hour, 24));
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
