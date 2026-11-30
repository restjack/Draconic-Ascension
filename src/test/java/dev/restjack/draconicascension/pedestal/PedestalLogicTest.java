package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.pedestal.PedestalLogic.Spot;
import dev.restjack.draconicascension.pedestal.PedestalLogic.Tuning;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PedestalLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    // ------------------------------------------------------------------ costs

    @Test
    void openingCostIsBasePlusPerBlock() {
        assertEquals(50_000, PedestalLogic.openCost(T, 0, false));
        assertEquals(50_000 + 25 * 1_000, PedestalLogic.openCost(T, 1_000, false));
    }

    @Test
    void anotherDimensionCostsFourTimes() {
        assertEquals(4 * (50_000 + 25 * 100), PedestalLogic.openCost(T, 100, true));
    }

    @Test
    void distanceRoundsUp() {
        assertEquals(0, PedestalLogic.distance(0, 0, 0, 0, 0, 0));
        assertEquals(5, PedestalLogic.distance(0, 0, 0, 3, 0, 4));
        assertEquals(2, PedestalLogic.distance(0, 0, 0, 1, 1, 1)); // 1.73
    }

    @Test
    void costNeverNegative() {
        assertEquals(50_000, PedestalLogic.openCost(T, -10, false));
    }

    @Test
    void nextOpeningEstimate() {
        assertEquals(0, PedestalLogic.secondsUntil(50_000, 60_000, 0, 10_000_000));
        assertEquals(-1, PedestalLogic.secondsUntil(50_000, 0, 0, 10_000_000), "nothing coming in");
        assertEquals(-1, PedestalLogic.secondsUntil(20_000_000, 0, 1_000, 10_000_000), "more than the buffer holds");
        // 40,000 missing at 1,000 OP/t = 40 ticks = 2 s
        assertEquals(2, PedestalLogic.secondsUntil(50_000, 10_000, 1_000, 10_000_000));
        assertEquals(1, PedestalLogic.secondsUntil(50_000, 49_999, 1_000, 10_000_000));
    }

    @Test
    void holdOpenClosesAfterThreeSecondsUnpaid() {
        int u = 0;
        for (int i = 0; i < PedestalLogic.HOLD_WARNING_TICKS - 1; i++) u = PedestalLogic.holdStep(u, false);
        assertFalse(PedestalLogic.holdExpired(u));
        assertEquals(0, PedestalLogic.holdStep(u, true), "paying again resets the warning");
        assertTrue(PedestalLogic.holdExpired(PedestalLogic.holdStep(u, false)));
        assertEquals(60, PedestalLogic.HOLD_WARNING_TICKS);
    }

    @Test
    void crossDimensionFromDraconic() {
        assertFalse(PedestalLogic.crossDimAllowed(T, PedestalLogic.DRAKE));
        assertFalse(PedestalLogic.crossDimAllowed(T, PedestalLogic.WYVERN));
        assertTrue(PedestalLogic.crossDimAllowed(T, PedestalLogic.DRACONIC));
        assertTrue(PedestalLogic.crossDimAllowed(T, PedestalLogic.CHAOTIC));
    }

    // ------------------------------------------------------------------ spot layout

    private static List<Integer> widths(List<Spot> spots) {
        return spots.stream().map(s -> s.cells().length).toList();
    }

    private static int[] perSideOf(List<Spot> spots, int radius) {
        int[] n = new int[4];
        for (Spot s : spots) {
            int[] c = s.middle();
            if (c[1] == radius) n[0]++;
            else if (c[0] == radius) n[1]++;
            else if (c[1] == -radius) n[2]++;
            else n[3]++;
        }
        return n;
    }

    @Test
    void drakeIsOneThreeWideInFront() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.DRAKE, false);
        assertEquals(1, s.size());
        assertArrayEquals(new int[][]{{-1, 3}, {0, 3}, {1, 3}}, s.get(0).cells());
        assertTrue(s.get(0).alongRight());
    }

    @Test
    void wyvernIsOneThreeWidePerSide() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.WYVERN, false);
        assertEquals(List.of(3, 3, 3, 3), widths(s));
        assertArrayEquals(new int[]{1, 1, 1, 1}, perSideOf(s, 3));
        assertArrayEquals(new int[][]{{3, 1}, {3, 0}, {3, -1}}, s.get(1).cells(), "right side, clockwise");
        assertFalse(s.get(1).alongRight());
    }

    @Test
    void draconicIsTwoTwoWidePerSideWithAGap() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.DRACONIC, false);
        assertEquals(8, s.size());
        assertEquals(List.of(2, 2, 2, 2, 2, 2, 2, 2), widths(s));
        assertArrayEquals(new int[][]{{-2, 3}, {-1, 3}}, s.get(0).cells());
        assertArrayEquals(new int[][]{{1, 3}, {2, 3}}, s.get(1).cells());
    }

    @Test
    void chaoticIsTenOneWideSpread3232() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.CHAOTIC, false);
        assertEquals(10, s.size());
        assertArrayEquals(new int[]{3, 2, 3, 2}, perSideOf(s, 3));
        assertArrayEquals(new int[]{-2, 3}, s.get(0).cells()[0]);
        assertArrayEquals(new int[]{0, 3}, s.get(1).cells()[0]);
        assertArrayEquals(new int[]{2, 3}, s.get(2).cells()[0]);
        assertArrayEquals(new int[]{3, 1}, s.get(3).cells()[0]);
        assertArrayEquals(new int[]{3, -1}, s.get(4).cells()[0]);
    }

    @Test
    void everyLayoutStaysOnTheRingWithoutOverlapOrCorners() {
        for (int spots = 1; spots <= PedestalLogic.MAX_SPOTS; spots++)
            for (int w = 1; w <= 5; w++) {
                List<Spot> s = PedestalLogic.layout(spots, w, 3);
                assertEquals(spots, s.size(), spots + " spots, width " + w);
                Set<String> seen = new HashSet<>();
                for (Spot sp : s)
                    for (int[] c : sp.cells()) {
                        assertTrue(Math.max(Math.abs(c[0]), Math.abs(c[1])) == 3, "on the ring: " + Arrays.toString(c));
                        assertTrue(Math.min(Math.abs(c[0]), Math.abs(c[1])) <= 2, "corners stay open: " + Arrays.toString(c));
                        assertTrue(seen.add(c[0] + "," + c[1]), "no overlap: " + Arrays.toString(c));
                    }
            }
    }

    @Test
    void onePortalIsRightInFront() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.CHAOTIC, true);
        assertEquals(1, s.size());
        assertArrayEquals(new int[][]{{0, 1}}, s.get(0).cells());
    }

    @Test
    void frameTurnsWithTheFacing() {
        // facing north (0, -1): front is -z, right is +x (east)
        assertArrayEquals(new int[]{0, -3}, PedestalLogic.toWorld(0, 3, 0, -1));
        assertArrayEquals(new int[]{3, 0}, PedestalLogic.toWorld(3, 0, 0, -1));
        // facing east (1, 0): front is +x, right is +z (south)
        assertArrayEquals(new int[]{3, 0}, PedestalLogic.toWorld(0, 3, 1, 0));
        assertArrayEquals(new int[]{0, 3}, PedestalLogic.toWorld(3, 0, 1, 0));
    }

    // ------------------------------------------------------------------ rules

    @Test
    void blockedRule() {
        assertFalse(PedestalLogic.blocked(true, false, true, false));
        assertTrue(PedestalLogic.blocked(true, true, true, false), "another team's claim");
        assertTrue(PedestalLogic.blocked(true, false, true, true), "a foreign ward with the player lock");
        assertFalse(PedestalLogic.blocked(false, true, true, false), "claims switched off");
        assertFalse(PedestalLogic.blocked(true, false, false, true), "wards switched off");
    }

    @Test
    void access() {
        assertTrue(PedestalLogic.mayUse(PedestalLogic.PRIVATE, true, false));
        assertFalse(PedestalLogic.mayUse(PedestalLogic.PRIVATE, false, true));
        assertTrue(PedestalLogic.mayUse(PedestalLogic.TEAM, false, true));
        assertFalse(PedestalLogic.mayUse(PedestalLogic.TEAM, false, false));
        assertTrue(PedestalLogic.mayUse(PedestalLogic.PUBLIC, false, false));
        assertEquals(PedestalLogic.TEAM, T.defaultAccess());
    }

    @Test
    void redstoneAndComparator() {
        assertEquals(0, PedestalLogic.comparator(false, false));
        assertEquals(8, PedestalLogic.comparator(true, false));
        assertEquals(15, PedestalLogic.comparator(false, true));
        assertEquals(15, PedestalLogic.comparator(true, true));
        assertEquals(0, PedestalLogic.redstone(false, false));
        assertEquals(15, PedestalLogic.redstone(true, false));
        assertEquals(15, PedestalLogic.redstone(false, true));
    }

    // ------------------------------------------------------------------ landing

    /** A small fake world: solid below y=0 unless listed, some cells made solid or dangerous. */
    private static final class Grid implements PedestalLogic.Cells {
        final Set<String> solid = new HashSet<>(), holes = new HashSet<>(), bad = new HashSet<>();
        int ground = -1;

        static String k(int x, int y, int z) {
            return x + "," + y + "," + z;
        }

        boolean isSolid(int x, int y, int z) {
            if (holes.contains(k(x, y, z))) return false;
            return y <= ground || solid.contains(k(x, y, z));
        }

        @Override
        public boolean open(int x, int y, int z) {
            return !isSolid(x, y, z) && !bad.contains(k(x, y, z));
        }

        @Override
        public boolean floor(int x, int y, int z) {
            return isSolid(x, y, z) && !bad.contains(k(x, y, z));
        }
    }

    @Test
    void landsRightOnTheSpotWhenItIsSafe() {
        assertArrayEquals(new int[]{0, 0, 0}, PedestalLogic.findLanding(new Grid(), 4, 3));
    }

    @Test
    void stepsAsideFromAWall() {
        Grid g = new Grid();
        g.solid.add(Grid.k(0, 0, 0));
        g.solid.add(Grid.k(0, 1, 0));
        g.solid.add(Grid.k(0, 2, 0));
        g.solid.add(Grid.k(0, 3, 0));
        g.solid.add(Grid.k(0, 4, 0));
        int[] hit = PedestalLogic.findLanding(g, 4, 3);
        assertNotNull(hit);
        assertEquals(1, Math.abs(hit[0]) + Math.abs(hit[2]), "nearest column next to it");
        assertEquals(0, hit[1]);
    }

    @Test
    void dropsOntoAFloorWithinTheSafeFall() {
        Grid g = new Grid();
        g.ground = -4; // point floats 3 blocks above the ground
        assertArrayEquals(new int[]{0, -3, 0}, PedestalLogic.findLanding(g, 0, 3));
    }

    @Test
    void neverOverAFallTooHigh() {
        Grid g = new Grid();
        g.ground = -10;
        assertNull(PedestalLogic.findLanding(g, 0, 3));
        // with a search radius it can still find something lower in the same column (dy -4 .. ) only if within reach
        assertNull(PedestalLogic.findLanding(g, 2, 3));
    }

    @Test
    void avoidsLavaAndFire() {
        Grid g = new Grid();
        g.bad.add(Grid.k(0, -1, 0)); // magma / lava floor under the point
        int[] hit = PedestalLogic.findLanding(g, 4, 3);
        assertNotNull(hit);
        assertFalse(hit[0] == 0 && hit[2] == 0 && hit[1] == 0);
        Grid fire = new Grid();
        fire.bad.add(Grid.k(0, 0, 0)); // fire in the feet cell
        hit = PedestalLogic.findLanding(fire, 4, 3);
        assertNotNull(hit);
        assertNotEquals(0, Math.abs(hit[0]) + Math.abs(hit[2]));
    }

    @Test
    void needsHeadRoom() {
        Grid g = new Grid();
        g.solid.add(Grid.k(0, 1, 0)); // a one-block gap
        int[] hit = PedestalLogic.findLanding(g, 0, 3);
        assertNull(hit, "no room for the head in this column, radius 0");
    }

    @Test
    void climbsOutOfAFloorItIsBuriedIn() {
        Grid g = new Grid();
        g.ground = 2; // the point is inside the ground: first open cell with head room is y 3
        int[] hit = PedestalLogic.findLanding(g, 4, 3);
        assertArrayEquals(new int[]{0, 3, 0}, hit);
    }

    @Test
    void nothingSafeAnywhere() {
        Grid g = new Grid();
        g.ground = 100;
        assertNull(PedestalLogic.findLanding(g, 2, 3));
    }

    // ------------------------------------------------------------------ points

    private static PedestalPoint pt(String name, double x, double y, double z) {
        return new PedestalPoint(UUID.randomUUID(), name, x, y, z, "minecraft:overworld", 0, 0);
    }

    @Test
    void addingSkipsTheSamePlaceAndKeepsTheCap() {
        List<PedestalPoint> list = new ArrayList<>(List.of(pt("Home", 10.5, 64, 10.5)));
        int n = PedestalPoint.addAll(list, List.of(pt("Home again", 10.2, 64.0, 10.9), pt("Mine", 100, 12, 100), pt("Farm", 50, 70, 50)), 0);
        assertEquals(2, n);
        assertEquals(3, list.size());
        n = PedestalPoint.addAll(list, List.of(pt("A", 1, 1, 1), pt("B", 2, 2, 2)), 4);
        assertEquals(1, n, "max 4 points");
        PedestalPoint other = pt("Nether", 10.5, 64, 10.5);
        other.dim = "minecraft:the_nether";
        assertFalse(PedestalPoint.contains(list, other), "same block, other dimension");
    }

    @Test
    void pedestalPointsMatchByLink() {
        UUID ped = UUID.randomUUID();
        PedestalPoint a = pt("Base", 0, 64, 2), b = pt("Base moved", 500, 64, 500);
        a.pedestal = ped;
        b.pedestal = ped;
        assertTrue(a.samePlace(b));
        assertFalse(a.samePlace(pt("Plain", 0, 64, 2)));
    }

    @Test
    void namesStayUnique() {
        List<PedestalPoint> list = new ArrayList<>(List.of(pt("Home", 0, 0, 0), pt("Home 2", 1, 0, 0)));
        assertEquals("home 3", PedestalPoint.uniqueName(list, "home"));
        assertEquals("Mine", PedestalPoint.uniqueName(list, "Mine"));
        assertEquals("Point", PedestalPoint.uniqueName(list, "  "));
        assertSame(list.get(0), PedestalPoint.byName(list, "HOME"));
    }

    @Test
    void roomForPoints() {
        assertTrue(PedestalLogic.roomForPoint(1_000_000, 0));
        assertTrue(PedestalLogic.roomForPoint(9, 10));
        assertFalse(PedestalLogic.roomForPoint(10, 10));
    }

    // ------------------------------------------------------------------ Back point (job 06)

    @Test
    void backOpensOnTheFirstFreeSpot() {
        assertEquals(0, PedestalLogic.backSpot(false, new boolean[]{false, false, false, false}));
        assertEquals(2, PedestalLogic.backSpot(false, new boolean[]{true, true, false, false}));
        assertEquals(-1, PedestalLogic.backSpot(false, new boolean[]{true, true, true, true}));
        assertEquals(-1, PedestalLogic.backSpot(false, new boolean[0]));
    }

    @Test
    void backInOnePortalModeUsesTheSinglePortal() {
        assertEquals(0, PedestalLogic.backSpot(true, new boolean[]{false}));
        assertEquals(-1, PedestalLogic.backSpot(true, new boolean[]{true}));
    }

    @Test
    void backIsNotWorthOpeningWhereYouStand() {
        assertFalse(PedestalLogic.backUseful(false, "minecraft:overworld", 1, 2, 3, "minecraft:overworld", 9, 9, 9));
        assertFalse(PedestalLogic.backUseful(true, "minecraft:overworld", 1, 2, 3, "minecraft:overworld", 1, 2, 3));
        assertTrue(PedestalLogic.backUseful(true, "minecraft:overworld", 1, 2, 3, "minecraft:the_nether", 1, 2, 3));
        assertTrue(PedestalLogic.backUseful(true, "minecraft:overworld", 1, 2, 3, "minecraft:overworld", 1, 2, 4));
    }

    @Test
    void petsNeedTheServerAndThePedestal() {
        assertTrue(PedestalLogic.petsGo(true, true));
        assertFalse(PedestalLogic.petsGo(true, false));
        assertFalse(PedestalLogic.petsGo(false, true));
    }
}
