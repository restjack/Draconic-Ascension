package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.ui.XpMath.*;
import static org.junit.jupiter.api.Assertions.*;

/** #125: the shared XP maths (moved here from the Mob Grinder; the Rift Magnet uses the same now). */
class XpMathTest {
    @Test
    void xpTankMaths() {
        assertEquals(20, mb(1));
        assertEquals(30_000_000, mb(1_500_000));
        assertEquals(Integer.MAX_VALUE, mb(Long.MAX_VALUE / 40));
        assertEquals(0, mb(-5));
        assertEquals(0, comparator(0, 50_000));
        assertEquals(1, comparator(1, 50_000));
        assertEquals(15, comparator(50_000, 50_000));
        assertEquals(8, comparator(25_000, 50_000));
        assertEquals(0, comparator(5, 0));
    }

    @Test
    void vanillaLevelMaths() {
        assertEquals(7, xpForNext(0));
        assertEquals(37, xpForNext(15));
        assertEquals(112, xpForNext(30));
        assertEquals(1_395, totalXp(30));
        assertEquals(30.0, levelOf(1_395), 1e-9);
        assertEquals(3 / 7.0, levelOf(3), 1e-9);
        // take 1 level at level 0 with nothing: 7 points; all = everything stored
        assertEquals(7, takeLevels(0, 0F, 1, 1_000));
        assertEquals(3, takeLevels(0, 0F, 1, 3));
        assertEquals(1_000, takeLevels(5, 0.5F, 0, 1_000));
        assertEquals(1_395, takeLevels(0, 0F, 30, 1_000_000));
        // store: from level 30 exactly, 10 levels = totalXp(30) - totalXp(20)
        assertEquals(totalXp(30) - totalXp(20), storeLevels(30, 0F, 10, 1_000_000));
        // a partial level counts as one: level 30 + half, store 1 = only the half level
        assertEquals(Math.round(0.5F * xpForNext(30)), storeLevels(30, 0.5F, 1, 1_000_000));
        // all, limited by the space left
        assertEquals(100, storeLevels(30, 0F, 0, 100));
        assertEquals(totalXp(30), storeLevels(30, 0F, 0, 1_000_000));
    }

    /** The old loop, kept here as the reference for the closed form. */
    private static long loopTotal(int level) {
        long t = 0;
        for (int i = 0; i < level; i++) t += xpForNext(i);
        return t;
    }

    @Test
    void closedFormMatchesTheOldLoop() {
        long t = 0;
        for (int level = 0; level <= 20_000; level++) {
            assertEquals(t, totalXp(level), "level " + level);
            t += xpForNext(level);
        }
        assertEquals(loopTotal(5_000), totalXp(5_000));
    }

    @Test
    void levelOfInvertsTotalXp() {
        for (int level = 0; level <= 20_000; level++) {
            long xp = totalXp(level);
            assertEquals(level, levelOf(xp), 1e-9, "level " + level);
            if (level > 0) {
                double below = levelOf(xp - 1);
                assertTrue(below < level && below >= level - 1, "just below level " + level + ": " + below);
            }
        }
        assertEquals(30.5, levelOf(totalXp(30) + xpForNext(30) / 2), 0.01);
    }

    @Test
    void hugeRequestsReturnAtOnce() {
        assertTimeoutPreemptively(java.time.Duration.ofMillis(500), () -> {
            assertEquals(1_000L, takeLevels(0, 0F, Integer.MAX_VALUE, 1_000));
            assertEquals(0L, takeLevels(Integer.MAX_VALUE, 0.9F, Integer.MAX_VALUE, 1_000)); // past the exact range: saturates, gives nothing
            assertEquals(0L, takeLevels(Integer.MAX_VALUE, 0F, 5, 1_000));
            assertEquals(1_000L, storeLevels(Integer.MAX_VALUE, 0.5F, Integer.MAX_VALUE, 1_000));
            assertEquals(Long.MAX_VALUE, totalXp(Integer.MAX_VALUE));
            assertTrue(levelOf(Long.MAX_VALUE) > 0);
            assertTrue(levelOf(Integer.MAX_VALUE) > 0);
        });
    }

    @Test
    void requestClamp() {
        assertEquals(0, clampLevels(-5));
        assertEquals(0, clampLevels(Integer.MIN_VALUE));
        assertEquals(0, clampLevels(0));
        assertEquals(10, clampLevels(10));
        assertEquals(10_000, clampLevels(10_000));
        assertEquals(10_000, clampLevels(10_001));
        assertEquals(10_000, clampLevels(Integer.MAX_VALUE));
    }

    @Test
    void stepsAreTheSameEverywhere() {
        assertEquals(1, levelsFor(false, false));
        assertEquals(10, levelsFor(true, false));
        assertEquals(ALL, levelsFor(false, true));
        assertEquals(ALL, levelsFor(true, true)); // Ctrl+Shift is still "all"
    }

    @Test
    void liquidXpIs20MbAPoint() {
        assertEquals(20, MB_PER_POINT);
        assertEquals(200, mb(10));
        assertEquals(Integer.MAX_VALUE, mb(Long.MAX_VALUE));
        assertEquals(10, pointsIn(200));
        assertEquals(10, pointsIn(219)); // a part point stays
        assertEquals(0, pointsIn(-20));
    }

    @Test
    void tankFillAndComparator() {
        assertEquals(0.5, fill(25_000, 50_000), 1e-9);
        assertEquals(1.0, fill(60_000, 50_000), 1e-9); // a config made the tank smaller
        assertEquals(0.0, fill(5, 0), 1e-9);
        assertEquals(15, comparator(60_000, 50_000));
        assertEquals(14, comparator(49_999, 50_000));
    }

    @Test
    void playerPointsAndWholeLevels() {
        assertEquals(0, playerPoints(0, 0F));
        assertEquals(totalXp(30) + 56, playerPoints(30, 0.5F));
        assertEquals(totalXp(5), playerPoints(5, Float.NaN));
        assertEquals(30, wholeLevels(totalXp(30)));
        assertEquals(29, wholeLevels(totalXp(30) - 1));
    }

    @Test
    void takeNeverGivesMoreThanTheTankHas() {
        assertEquals(0, takeLevels(10, 0F, 1, 0));
        assertEquals(0, takeLevels(10, 0F, ALL, -5));
        // one level from level 10 exactly: 10 -> 11
        assertEquals(xpForNext(10), takeLevels(10, 0F, 1, 1_000_000));
        // half way into level 10: only the rest of it
        assertEquals(xpForNext(10) - Math.round(0.5F * xpForNext(10)), takeLevels(10, 0.5F, 1, 1_000_000));
        // ten levels from 20
        assertEquals(totalXp(30) - totalXp(20), takeLevels(20, 0F, 10, 1_000_000));
    }

    @Test
    void storeAndWhereThePlayerEndsUp() {
        assertEquals(0, storeLevels(30, 0F, 1, 0)); // a full tank takes nothing
        assertEquals(0, storeLevels(0, 0F, ALL, 1_000)); // nothing to store
        long moved = storeLevels(30, 0F, 10, 1_000_000);
        assertEquals(new After(20, 0F), afterStore(30, 0F, moved));
        // all of it
        assertEquals(new After(0, 0F), afterStore(30, 0.25F, storeLevels(30, 0.25F, ALL, 1_000_000)));
        // a part level counts as one: 30 + half, store 1, ends on 30 exactly
        assertEquals(new After(30, 0F), afterStore(30, 0.5F, storeLevels(30, 0.5F, 1, 1_000_000)));
        // float dust left by giving points is not a part level: store 1 still moves a whole level
        assertEquals(xpForNext(10), storeLevels(11, 1e-8F, 1, 1_000_000));
        // limited by the space: 100 points from level 30 leaves level 29 and a part
        After a = afterStore(30, 0F, storeLevels(30, 0F, ALL, 100));
        assertEquals(29, a.level());
        assertEquals(totalXp(30) - 100, totalXp(29) + Math.round(a.progress() * xpForNext(29)));
    }

    @Test
    void takeThenStoreGivesTheSamePointsBack() {
        for (int level : new int[]{0, 3, 15, 16, 30, 31, 100}) {
            long took = takeLevels(level, 0F, 10, Long.MAX_VALUE);
            assertEquals(totalXp(level + 10L) - totalXp(level), took, "level " + level);
            assertEquals(took, storeLevels(level + 10, 0F, 10, Long.MAX_VALUE), "level " + level);
        }
    }
}
