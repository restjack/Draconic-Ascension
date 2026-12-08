package dev.restjack.draconicascension.grinder;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.grinder.GrinderLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class GrinderLogicTest {
    private static final Tuning D = Tuning.DEFAULT;

    @Test
    void defaultTiersMatchThePlan() {
        assertArrayEquals(new int[]{11, 15, 21}, new int[]{zoneWidth(D.maxSize()[0]), zoneWidth(D.maxSize()[1]), zoneWidth(D.maxSize()[2])});
        assertArrayEquals(new int[]{2, 3, 5}, D.looting());
        assertArrayEquals(new int[]{100, 160, 256}, D.opPerHealth());
        assertArrayEquals(new int[]{50_000, 250_000, 1_500_000}, D.xpTank());
        assertArrayEquals(new long[]{4_000_000L, 16_000_000L, 64_000_000L}, D.buffer());
        assertArrayEquals(new long[]{512_000L, 2_000_000L, 8_000_000L}, D.input());
    }

    @Test
    void zoneIsDEsCubeInFrontOfTheFace() {
        // DE's largest grinder zone: size 4 = 7 wide, centre 4 blocks in front
        assertEquals(7, zoneWidth(4));
        assertEquals(1, zoneWidth(1));
        assertEquals(1, zoneWidth(0)); // never smaller than one block
        // facing north (z - 1) from (0, 64, 0), size 4: x -3..3, y 61..67, z -7..-1
        assertArrayEquals(new int[]{-3, 61, -7, 3, 67, -1}, zone(0, 64, 0, 0, -1, 4));
        // facing east, size 1: the single block in front
        assertArrayEquals(new int[]{11, 5, 20, 11, 5, 20}, zone(10, 5, 20, 1, 0, 1));
        // the zone never includes the grinder itself
        int[] z = zone(0, 0, 0, 0, 1, 11);
        assertTrue(z[2] > 0);
    }

    @Test
    void zoneButtonWraps() {
        assertEquals(2, stepSize(1, 6, false));
        assertEquals(1, stepSize(6, 6, false));
        assertEquals(6, stepSize(1, 6, true));
        assertEquals(5, stepSize(6, 6, true));
        assertEquals(1, stepSize(9, 6, false)); // above max after a config change: clamp, then wrap
        assertEquals(1, stepSize(1, 1, false));
    }

    @Test
    void killsPerSecond() {
        assertEquals(5.0, GrinderLogic.killsPerSecond(D.interval()[WYVERN], D.perStrike()[WYVERN]), 1e-9);
        assertEquals(13.333, GrinderLogic.killsPerSecond(D.interval()[DRACONIC], D.perStrike()[DRACONIC]), 1e-3);
        assertEquals(40.0, GrinderLogic.killsPerSecond(D.interval()[CHAOTIC], D.perStrike()[CHAOTIC]), 1e-9);
        assertEquals(4.0, GrinderLogic.killsPerSecond(5, 1), 1e-9); // DE's grinder
        assertEquals(20.0, GrinderLogic.killsPerSecond(0, 0), 1e-9); // bad config numbers count as 1
        assertEquals("5", rate(5.0));
        assertEquals("13.3", rate(40 / 3.0));
        assertEquals("40", rate(40.0));
    }

    @Test
    void lootingIsTheHigherNotTheSum() {
        assertEquals(3, looting(3, 0));
        assertEquals(3, looting(3, 2));
        assertEquals(4, looting(3, 4));
        assertEquals(0, looting(0, 0));
        assertEquals(0, looting(-1, -2));
        assertEquals("V", roman(5));
        assertEquals("III", roman(3));
        assertEquals("12", roman(12));
    }

    @Test
    void killCostHasDEsFloorOfFivePoints() {
        assertEquals(500, killCost(1F, 100));      // a chicken pays for 5 points
        assertEquals(2_000, killCost(20F, 100));   // a zombie
        assertEquals(5_120, killCost(20F, 256));
        assertEquals(1_601, killCost(10.003F, 160)); // rounds up
        assertEquals(0, killCost(20F, 0));
        assertEquals(5_000, runReserve(100));
        assertEquals(12_800, runReserve(256));
    }

    @Test
    void strikeKillsWhenAffordableElsePartial() {
        long[] full = strike(20F, 100, 10_000);
        assertEquals(2_000, full[0]);
        assertEquals(1, full[1]);
        long[] part = strike(20F, 100, 1_000);
        assertEquals(1_000, part[0]);
        assertEquals(0, part[1]);
        assertEquals(11F, partialDamage(1_000, 100), 1e-4); // 10 points + 10%
        long[] none = strike(20F, 100, 0);
        assertEquals(0, none[0]);
        assertEquals(0F, partialDamage(500, 0));
    }

    @Test
    void orbsFitWhole() {
        assertEquals(7, orbFits(7, 0, 50_000));
        assertEquals(0, orbFits(11, 49_990, 50_000)); // whole orbs only
        assertEquals(10, orbFits(10, 49_990, 50_000));
        assertEquals(0, orbFits(0, 0, 10));
    }

    @Test
    void deGrinderXpFillsTheTankAndTheRestIsLost() {
        // DE's grinder holds at most 8,192, the Wyvern tank 50,000: all of it fits
        assertArrayEquals(new long[]{8_192, 0}, carriedXp(8_192, 50_000));
        assertArrayEquals(new long[]{0, 0}, carriedXp(0, 50_000));
        // a smaller tank from the config keeps what fits, the rest is lost
        assertArrayEquals(new long[]{1_000, 7_192}, carriedXp(8_192, 1_000));
        assertArrayEquals(new long[]{0, 500}, carriedXp(500, 0));
        assertArrayEquals(new long[]{0, 0}, carriedXp(-5, 50_000));
    }
}
