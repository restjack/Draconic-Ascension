package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #596: the kept Compact Core rings' table (long keys, bounded, stale values make room). */
class LongKeyCacheTest {
    @Test
    void keepsAndFindsByKey() {
        LongKeyCache<String> c = new LongKeyCache<>(4, 10, null);
        assertNull(c.get(7, 0));
        assertTrue(c.put(7, "a", 0));
        assertTrue(c.put(-7, "b", 0));
        assertEquals("a", c.get(7, 1));
        assertEquals("b", c.get(-7, 1));
        assertTrue(c.put(7, "c", 1)); // replaces, does not grow
        assertEquals("c", c.get(7, 1));
        assertEquals(2, c.size());
    }

    @Test
    void refusesWhenFullOfFreshValues() {
        List<String> dropped = new ArrayList<>();
        LongKeyCache<String> c = new LongKeyCache<>(3, 10, dropped::add);
        for (int i = 0; i < 3; i++) assertTrue(c.put(i, "v" + i, 0));
        assertFalse(c.room(5));
        assertFalse(c.put(99, "x", 5));
        assertNull(c.get(99, 5));
        assertEquals(3, c.size());
        assertTrue(dropped.isEmpty());
        for (int i = 0; i < 3; i++) assertEquals("v" + i, c.get(i, 5));
    }

    @Test
    void staleValuesMakeRoomAndAreHandedBack() {
        List<String> dropped = new ArrayList<>();
        LongKeyCache<String> c = new LongKeyCache<>(3, 10, dropped::add);
        c.put(1, "one", 0);
        c.put(2, "two", 0);
        c.put(3, "three", 0);
        c.get(2, 15); // still in use
        assertTrue(c.room(15)); // 1 and 3 last used 15 ticks ago (> 10)
        assertEquals(Set.of("one", "three"), new HashSet<>(dropped));
        assertEquals(1, c.size());
        assertEquals("two", c.get(2, 15));
        assertTrue(c.put(4, "four", 15));
        assertEquals("four", c.get(4, 15));
        assertNull(c.get(1, 15));
    }

    @Test
    void aFullTableIsSweptOnceATick() {
        int[] sweeps = {0};
        LongKeyCache<String> c = new LongKeyCache<>(2, 10, v -> sweeps[0]++);
        c.put(1, "a", 0);
        c.put(2, "b", 0);
        assertFalse(c.room(3));
        assertFalse(c.room(3)); // same tick: no new sweep, still no room
        assertTrue(c.room(20)); // a later tick: both are stale now
        assertEquals(2, sweeps[0]);
    }

    @Test
    void manyKeysAfterManySweeps() {
        LongKeyCache<Long> c = new LongKeyCache<>(64, 2, null);
        long tick = 0;
        for (int round = 0; round < 50; round++, tick += 5) {
            for (int i = 0; i < 64; i++) {
                long key = CompactCoreLogic.ringKey(4, i % 3, 0.18F + (round * 64 + i) * 1e-5F);
                if (c.get(key, tick) == null) assertTrue(c.put(key, key, tick), "round " + round + " key " + i);
            }
            assertEquals(64, c.size());
            for (int i = 0; i < 64; i++) {
                long key = CompactCoreLogic.ringKey(4, i % 3, 0.18F + (round * 64 + i) * 1e-5F);
                assertEquals(key, c.get(key, tick));
            }
        }
    }

    @Test
    void clearHandsEverythingBack() {
        List<String> dropped = new ArrayList<>();
        LongKeyCache<String> c = new LongKeyCache<>(8, 10, dropped::add);
        c.put(1, "a", 0);
        c.put(2, "b", 0);
        c.clear();
        assertEquals(0, c.size());
        assertEquals(2, dropped.size());
        assertNull(c.get(1, 0));
    }

    /** #596: cores at the same fill (every Creative core sits at half) share their rings; another fill gets its own. */
    @Test
    void ringKeysFollowTheExactRadius() {
        float half = 0.10F + 0.14F * 0.5F;
        for (int k = 0; k < 3; k++) {
            float rr = half + 0.08F + k * 0.05F;
            assertEquals(CompactCoreLogic.ringKey(4, k, rr), CompactCoreLogic.ringKey(4, k, half + 0.08F + k * 0.05F));
            float other = 0.10F + 0.14F * 0.5001F + 0.08F + k * 0.05F;
            assertNotEquals(CompactCoreLogic.ringKey(4, k, rr), CompactCoreLogic.ringKey(4, k, other));
        }
    }
}
