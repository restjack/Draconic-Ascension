package dev.restjack.draconicascension.grinder;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.grinder.GrinderLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class GrinderLogicTest {
    private static final Tuning D = Tuning.DEFAULT;

    /**
     * DE's old kill zone (the grinder's own code until #161 moved it here): block corners {minX, minY, minZ, maxX, maxY,
     * maxZ}, inclusive, for a grinder at (x, y, z) facing (stepX, stepZ) with zone size {@code size}. Kept only so the
     * tests can show the box path covers the same blocks as old saves did.
     */
    static int[] oldCube(int x, int y, int z, int stepX, int stepZ, int size) {
        int s = Math.max(1, size), r = s - 1;
        int cx = x + stepX * s, cz = z + stepZ * s;
        return new int[]{cx - r, y - r, cz - r, cx + r, y + r, cz + r};
    }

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
        assertArrayEquals(new int[]{-3, 61, -7, 3, 67, -1}, oldCube(0, 64, 0, 0, -1, 4));
        // facing east, size 1: the single block in front
        assertArrayEquals(new int[]{11, 5, 20, 11, 5, 20}, oldCube(10, 5, 20, 1, 0, 1));
        // the zone never includes the grinder itself
        int[] z = oldCube(0, 0, 0, 0, 1, 11);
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

    /** The guide's full-speed figure (#167): zombies (20 health) at the most kills a second, in OP per tick. */
    @Test
    void fullSpeedZombieDrawMatchesTheGuide() {
        double[] opt = new double[TIERS];
        for (int t = 0; t < TIERS; t++)
            opt[t] = GrinderLogic.killsPerSecond(D.interval()[t], D.perStrike()[t]) * killCost(20F, D.opPerHealth()[t]) / 20.0;
        assertEquals(500, opt[WYVERN], 1e-6);
        assertEquals(2_133, opt[DRACONIC], 1);
        assertEquals(10_240, opt[CHAOTIC], 1e-6); // not ~200k OP/t: that is OP a second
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

    /** #126: an old zone size becomes the shared box (front anchor) and covers exactly the same blocks, every facing. */
    @Test
    void oldSizeIsTheSameZoneAsABox() {
        int[][] steps = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int size = 1; size <= 11; size++) {
            for (int[] st : steps) {
                int[] rel = dev.restjack.draconicascension.ui.BoxPicker.box(radiusFromSize(size), new int[3],
                        dev.restjack.draconicascension.ui.BoxPicker.Anchor.FRONT, dev.restjack.draconicascension.ui.BoxPicker.Face.of(st[0], 0, st[1]));
                int[] old = oldCube(100, 64, -40, st[0], st[1], size);
                int[] abs = {rel[0] + 100, rel[1] + 64, rel[2] - 40, rel[3] + 100, rel[4] + 64, rel[5] - 40};
                assertArrayEquals(old, abs, "size " + size + " facing " + st[0] + "," + st[1]);
            }
        }
        assertArrayEquals(new int[]{0, 0, 0}, radiusFromSize(0));
    }

    /** #160: a new grinder's box (the shape export's zone) is the box path, front of each face, largest radius. */
    @Test
    void newBoxIsTheLargestFrontBox() throws java.io.IOException {
        int max = D.maxSize()[DRACONIC];
        var north = dev.restjack.draconicascension.ui.BoxPicker.Face.of(0, 0, -1);
        int r = max - 1;
        assertArrayEquals(new int[]{-r, -r, -2 * r - 1, r, r, -1}, newBox(max, north), "touches the north face");
        assertArrayEquals(new int[]{0, 0, -1, 0, 0, -1}, newBox(1, north), "size 1: the block in front");
        var east = dev.restjack.draconicascension.ui.BoxPicker.Face.of(1, 0, 0);
        assertArrayEquals(new int[]{1, -r, -r, 2 * r + 1, r, r}, newBox(max, east));
        String shapes = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/dev/restjack/draconicascension/grinder/client/GrinderShapes.java"));
        assertTrue(shapes.contains("GrinderLogic.newBox("), "the shape export draws the grinder's own box");
        assertFalse(shapes.contains("GrinderLogic.zone("), "not the old cube");
    }

    /** #126: the tier's limits keep the largest old zone and allow moving it by up to the same radius. */
    @Test
    void zoneLimitsAreTheOldLargestCube() {
        var l = limits(D.maxSize()[CHAOTIC]);
        assertEquals(10, l.radiusMax());
        assertEquals(10, l.offsetMax());
        assertFalse(l.byReach());
        int[] r = {50, 3, 3}, o = {0, -40, 0};
        dev.restjack.draconicascension.ui.BoxPicker.clamp(r, o, l, dev.restjack.draconicascension.ui.BoxPicker.Anchor.FRONT,
                dev.restjack.draconicascension.ui.BoxPicker.Face.of(0, 0, -1));
        assertArrayEquals(new int[]{10, 3, 3}, r);
        assertArrayEquals(new int[]{0, -10, 0}, o);
        assertEquals(0, limits(1).radiusMax());
    }

    /** #126: drop sides, all on by default and for old saves; one side flips at a time. */
    @Test
    void dropSides() {
        for (int side = 0; side < 6; side++) assertTrue(sideOn(ALL_SIDES, side));
        int m = toggleSide(ALL_SIDES, 5);
        assertFalse(sideOn(m, 5));
        assertTrue(sideOn(m, 4));
        assertEquals(ALL_SIDES, toggleSide(m, 5));
        assertEquals(m, toggleSide(m, 9), "a bad side changes nothing");
        assertFalse(sideOn(ALL_SIDES, -1));
    }

    /** #126: a channel draw asks for the room, at most ten ticks of the tier's input. */
    @Test
    void channelDrawAmount() {
        assertEquals(1_000, channelWant(1_000, 512_000));
        assertEquals(5_120_000, channelWant(4_000_000_000L, 512_000));
        assertEquals(0, channelWant(-5, 512_000));
        assertEquals(0, channelWant(1_000, 0));
    }
}
