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

    // ------------------------------------------------------------------ square ring (the fallback since job 14)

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
    void squareDrakeIsOneThreeWideInFront() {
        List<Spot> s = PedestalLogic.layout(1, 3, 3);
        assertEquals(1, s.size());
        assertArrayEquals(new int[][]{{-1, 3}, {0, 3}, {1, 3}}, s.get(0).cells());
        assertEquals(0, s.get(0).yaw(), 1e-9);
        assertEquals(46, s.get(0).paneWidthPx());
        assertArrayEquals(new int[]{0, 3}, s.get(0).lead());
    }

    @Test
    void squareWyvernIsOneThreeWidePerSide() {
        List<Spot> s = PedestalLogic.layout(4, 3, 3);
        assertEquals(List.of(3, 3, 3, 3), widths(s));
        assertArrayEquals(new int[]{1, 1, 1, 1}, perSideOf(s, 3));
        assertArrayEquals(new int[][]{{3, 1}, {3, 0}, {3, -1}}, s.get(1).cells(), "right side, clockwise");
        assertEquals(90, s.get(1).yaw(), 1e-9, "the right side's pane faces the pedestal from the right");
    }

    @Test
    void squareDraconicIsTwoTwoWidePerSideWithAGap() {
        List<Spot> s = PedestalLogic.layout(8, 2, 3);
        assertEquals(8, s.size());
        assertEquals(List.of(2, 2, 2, 2, 2, 2, 2, 2), widths(s));
        assertArrayEquals(new int[][]{{-2, 3}, {-1, 3}}, s.get(0).cells());
        assertArrayEquals(new int[][]{{1, 3}, {2, 3}}, s.get(1).cells());
        assertArrayEquals(new int[]{-1, 3}, s.get(0).lead(), "even width: index w/2");
        assertEquals(-1.5, s.get(0).centreR(), 1e-9);
    }

    @Test
    void squareChaoticIsTenOneWideSpread3232() {
        List<Spot> s = PedestalLogic.layout(10, 1, 3);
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

    @Test
    void pointsTurnWithTheFacingToo() {
        // all four facings: a pane centre 1 right and 3 out
        assertArrayEquals(new double[]{1, -3}, PedestalLogic.toWorld(1.0, 3.0, 0, -1), 1e-9); // north
        assertArrayEquals(new double[]{3, 1}, PedestalLogic.toWorld(1.0, 3.0, 1, 0), 1e-9);   // east
        assertArrayEquals(new double[]{-1, 3}, PedestalLogic.toWorld(1.0, 3.0, 0, 1), 1e-9);  // south
        assertArrayEquals(new double[]{-3, -1}, PedestalLogic.toWorld(1.0, 3.0, -1, 0), 1e-9); // west
        for (int[] f : new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}}) {
            int[] i = PedestalLogic.toWorld(2, -3, f[0], f[1]);
            double[] d = PedestalLogic.toWorld(2.0, -3.0, f[0], f[1]);
            assertEquals(i[0], d[0], 1e-9);
            assertEquals(i[1], d[1], 1e-9);
        }
    }

    // ------------------------------------------------------------------ circle layout (job 14)

    /** One row of the design note's table: yaw, pane centre (r, f), pane px, trigger cells, lead. */
    private static void spot(Spot s, double yaw, double r, double f, int px, int[][] cells, int[] lead) {
        String at = "spot " + s.index();
        assertEquals(yaw, s.yaw(), 1e-9, at);
        assertEquals(r, s.centreR(), 0.006, at);
        assertEquals(f, s.centreF(), 0.006, at);
        assertEquals(px, s.paneWidthPx(), at);
        assertArrayEquals(cells, s.cells(), at);
        assertArrayEquals(lead, s.lead(), at);
    }

    @Test
    void circleDrakeTable() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.DRAKE, false);
        assertEquals(1, s.size());
        spot(s.get(0), 0, 0, 3, 46, new int[][]{{-1, 3}, {0, 3}, {1, 3}}, new int[]{0, 3});
    }

    @Test
    void circleWyvernTable() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.WYVERN, false);
        assertEquals(4, s.size());
        spot(s.get(0), 0, 0, 3, 46, new int[][]{{-1, 3}, {0, 3}, {1, 3}}, new int[]{0, 3});
        spot(s.get(1), 90, 3, 0, 46, new int[][]{{3, 1}, {3, 0}, {3, -1}}, new int[]{3, 0});
        spot(s.get(2), 180, 0, -3, 46, new int[][]{{1, -3}, {0, -3}, {-1, -3}}, new int[]{0, -3});
        spot(s.get(3), 270, -3, 0, 46, new int[][]{{-3, -1}, {-3, 0}, {-3, 1}}, new int[]{-3, 0});
    }

    @Test
    void circleDraconicTable() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.DRACONIC, false);
        assertEquals(8, s.size());
        spot(s.get(0), 0, 0, 3, 28, new int[][]{{-1, 3}, {0, 3}, {1, 3}}, new int[]{0, 3});
        spot(s.get(1), 45, 2.12, 2.12, 28, new int[][]{{2, 3}, {2, 2}, {3, 2}}, new int[]{2, 2});
        spot(s.get(2), 90, 3, 0, 28, new int[][]{{3, 1}, {3, 0}, {3, -1}}, new int[]{3, 0});
        spot(s.get(3), 135, 2.12, -2.12, 28, new int[][]{{3, -2}, {2, -2}, {2, -3}}, new int[]{2, -2});
        spot(s.get(4), 180, 0, -3, 28, new int[][]{{1, -3}, {0, -3}, {-1, -3}}, new int[]{0, -3});
        spot(s.get(5), 225, -2.12, -2.12, 28, new int[][]{{-2, -3}, {-2, -2}, {-3, -2}}, new int[]{-2, -2});
        spot(s.get(6), 270, -3, 0, 28, new int[][]{{-3, -1}, {-3, 0}, {-3, 1}}, new int[]{-3, 0});
        spot(s.get(7), 315, -2.12, 2.12, 28, new int[][]{{-3, 2}, {-2, 2}, {-2, 3}}, new int[]{-2, 2});
    }

    @Test
    void circleChaoticTable() {
        List<Spot> s = PedestalLogic.spots(T, PedestalLogic.CHAOTIC, false);
        assertEquals(10, s.size());
        spot(s.get(0), 0, 0, 3, 14, new int[][]{{0, 3}}, new int[]{0, 3});
        spot(s.get(1), 36, 1.76, 2.43, 14, new int[][]{{1, 3}, {2, 3}, {2, 2}}, new int[]{2, 2});
        spot(s.get(2), 72, 2.85, 0.93, 14, new int[][]{{3, 1}}, new int[]{3, 1});
        spot(s.get(3), 108, 2.85, -0.93, 14, new int[][]{{3, -1}}, new int[]{3, -1});
        spot(s.get(4), 144, 1.76, -2.43, 14, new int[][]{{2, -2}, {2, -3}, {1, -3}}, new int[]{2, -2});
        spot(s.get(5), 180, 0, -3, 14, new int[][]{{0, -3}}, new int[]{0, -3});
        spot(s.get(6), 216, -1.76, -2.43, 14, new int[][]{{-1, -3}, {-2, -3}, {-2, -2}}, new int[]{-2, -2});
        spot(s.get(7), 252, -2.85, -0.93, 14, new int[][]{{-3, -1}}, new int[]{-3, -1});
        spot(s.get(8), 288, -2.85, 0.93, 14, new int[][]{{-3, 1}}, new int[]{-3, 1});
        spot(s.get(9), 324, -1.76, 2.43, 14, new int[][]{{-2, 2}, {-2, 3}, {-1, 3}}, new int[]{-2, 2});
    }

    @Test
    void spotAnglesMatchTheWheel() {
        for (int n = 1; n <= PedestalLogic.MAX_SPOTS; n++) {
            if (PedestalLogic.fallsBackToSquare(n, 1, 3)) continue;
            List<Spot> s = PedestalLogic.ringLayout(n, 1, 3);
            for (Spot sp : s) assertEquals(WheelGeo.mid(sp.index(), n), sp.yaw(), 1e-9, n + " spots");
        }
    }

    @Test
    void everyConfigGivesSeparateSpotsOutsideThePedestal() {
        int fellBack = 0, square = 0;
        for (int radius = 2; radius <= 8; radius++)
            for (int n = 1; n <= PedestalLogic.MAX_SPOTS; n++)
                for (int w = 1; w <= 5; w++) {
                    String at = "R " + radius + ", " + n + " spots, width " + w;
                    List<Spot> s = PedestalLogic.ringLayout(n, w, radius);
                    assertEquals(n, s.size(), at);
                    if (s.getFirst().paneWidthPx() != w * 16 - 2) fellBack++;
                    if (PedestalLogic.fallsBackToSquare(n, w, radius)) {
                        square++;
                        continue; // the square ring is checked on its own below
                    }
                    Set<String> seen = new HashSet<>();
                    for (Spot sp : s) {
                        assertTrue(sp.paneWidthPx() > 0, at);
                        boolean leadIn = false;
                        for (int[] c : sp.cells()) {
                            assertFalse(Math.abs(c[0]) <= 1 && Math.abs(c[1]) <= 1, "inside the pedestal's 3x3: " + at);
                            assertTrue(seen.add(c[0] + "," + c[1]), "shared cell " + Arrays.toString(c) + ": " + at);
                            leadIn |= Arrays.equals(c, sp.lead());
                        }
                        assertTrue(leadIn, "the lead is one of the spot's bottom-row cells: " + at);
                        // the pane stays within the trim's limits
                        assertTrue(sp.paneWidthPx() >= (w - 1) * 16 - 2 * PedestalLogic.MAX_TRIM_PX, at);
                    }
                }
        // the fallback chain is used, but most configs keep the circle
        assertTrue(fellBack > 0 && fellBack < 700, "fell back: " + fellBack);
        assertTrue(square < fellBack, "square: " + square);
    }

    @Test
    void theDefaultTiersNeverFallBackToTheSquare() {
        for (int t = 0; t < 4; t++) assertFalse(PedestalLogic.fallsBackToSquare(T.spots()[t], T.width()[t], T.ringRadius()));
        // Draconic needs the 2 px trim, the others 1 px
        assertEquals(28, PedestalLogic.spots(T, PedestalLogic.DRACONIC, false).getFirst().paneWidthPx());
    }

    @Test
    void fallbackStaysValid() {
        // something that can't make a circle at R 3: 20 spots 5 wide
        assertTrue(PedestalLogic.fallsBackToSquare(20, 5, 3));
        List<Spot> s = PedestalLogic.ringLayout(20, 5, 3);
        assertEquals(20, s.size());
        for (int r = 3; r <= 8; r++)
            for (int n = 1; n <= PedestalLogic.MAX_SPOTS; n++) {
                List<Spot> sq = PedestalLogic.layout(n, 3, r);
                Set<String> seen = new HashSet<>();
                for (Spot sp : sq) {
                    assertTrue(Arrays.stream(sp.cells()).anyMatch(c -> Arrays.equals(c, sp.lead())), "lead in the row");
                    assertEquals(sp.cells().length * 16 - 2, sp.paneWidthPx());
                    for (int[] c : sp.cells()) assertTrue(seen.add(c[0] + "," + c[1]));
                }
            }
    }

    @Test
    void onePortalSpot() {
        Spot s = PedestalLogic.onePortal();
        assertArrayEquals(new int[][]{{0, 1}}, s.cells());
        assertArrayEquals(new int[]{0, 1}, s.lead());
        assertEquals(0, s.yaw(), 1e-9);
        assertEquals(14, s.paneWidthPx());
        assertEquals(1, s.centreF(), 1e-9);
    }

    @Test
    void cellsRoundLikeTheMockup() {
        assertEquals(0, PedestalLogic.cellOf(0.49));
        assertEquals(1, PedestalLogic.cellOf(0.5));
        assertEquals(0, PedestalLogic.cellOf(-0.5));
        assertEquals(-1, PedestalLogic.cellOf(-0.51));
    }

    // ------------------------------------------------------------------ power state (job 14)

    @Test
    void powerStateRule() {
        assertEquals(PedestalLogic.NOT_LINKED, PedestalLogic.powerState(false, false, false, false, 9_000_000, 50_000), "no link, channel, battery or cable");
        assertEquals(PedestalLogic.LOW, PedestalLogic.powerState(true, false, false, false, 49_999, 50_000));
        assertEquals(PedestalLogic.FILLING, PedestalLogic.powerState(true, false, false, false, 50_000, 50_000));
        assertEquals(PedestalLogic.FILLING, PedestalLogic.powerState(false, true, false, false, 60_000, 50_000), "a Rift channel counts");
        assertEquals(PedestalLogic.LOW, PedestalLogic.powerState(false, false, true, false, 0, 50_000), "a Battery counts");
        assertEquals(PedestalLogic.LOW, PedestalLogic.powerState(true, true, true, true, 0, T.openingCost()));
        // #124: cables alone count too (the orb was grey with only cables, though they filled the buffer)
        assertEquals(PedestalLogic.FILLING, PedestalLogic.powerState(false, false, false, true, 60_000, 50_000), "cables count");
        assertEquals(PedestalLogic.LOW, PedestalLogic.powerState(false, false, false, true, 10, 50_000));
    }

    /** #124: cable OP keeps the orb lit for 5 s, or for as long as the buffer stays full after it. */
    @Test
    void cableFedRule() {
        assertFalse(PedestalLogic.cableFed(-1, false), "no cable OP yet");
        assertFalse(PedestalLogic.cableFed(-1, true), "full, but never from a cable (a placed item that kept its OP)");
        assertTrue(PedestalLogic.cableFed(0, false));
        assertTrue(PedestalLogic.cableFed(PedestalLogic.CABLE_TICKS, false));
        assertFalse(PedestalLogic.cableFed(PedestalLogic.CABLE_TICKS + 1, false), "the cable stopped feeding");
        assertTrue(PedestalLogic.cableFed(10_000, true), "a full buffer takes nothing: the cable still counts");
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
    void heldLandingIsCheckedAgain() {
        Grid g = new Grid();
        assertTrue(PedestalLogic.landingOk(g), "still a floor and room");
        g.solid.add(Grid.k(0, 1, 0));
        assertFalse(PedestalLogic.landingOk(g), "built over: head blocked");
        assertNotNull(PedestalLogic.findLanding(g, 4, 3), "a new search finds another place");
        Grid dug = new Grid();
        dug.holes.add(Grid.k(0, -1, 0));
        assertFalse(PedestalLogic.landingOk(dug), "floor dug out");
        Grid bad = new Grid();
        bad.bad.add(Grid.k(0, 0, 0));
        assertFalse(PedestalLogic.landingOk(bad), "fire on the spot");
        Grid walled = new Grid();
        walled.ground = 10; // nothing but stone around
        assertNull(PedestalLogic.findLanding(walled, 4, 3), "nowhere left: the portal closes with no_landing");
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

    // ------------------------------------------------------------------ M1: walking through

    @Test
    void oneWayPortalNeedsAccessAndNoLock() {
        assertTrue(PedestalLogic.mayWalk(false, true, false, false, false));
        assertFalse(PedestalLogic.mayWalk(false, false, false, false, false), "no access to this pedestal");
        assertFalse(PedestalLogic.mayWalk(false, true, false, false, true), "claim or ward at the landing");
    }

    @Test
    void returnPortalAlsoNeedsTheOrigin() {
        assertTrue(PedestalLogic.mayWalk(true, true, true, true, false));
        assertFalse(PedestalLogic.mayWalk(true, true, true, false, false), "private origin pedestal");
        assertFalse(PedestalLogic.mayWalk(true, true, false, true, false), "origin not loaded");
        assertFalse(PedestalLogic.mayWalk(true, false, true, true, false), "no access to the far pedestal");
        assertFalse(PedestalLogic.mayWalk(true, true, true, true, true), "origin in another team's claim");
    }

    @Test
    void allowedWalkerTravelsWithTheOwnersRights() {
        UUID owner = UUID.randomUUID(), ownerTeam = UUID.randomUUID(), friend = UUID.randomUUID(), stranger = UUID.randomUUID();
        // a non-team friend on the access list walks into the owner's claimed base
        UUID rights = PedestalLogic.rightsHolder(true, owner, friend);
        assertEquals(owner, rights);
        boolean blocked = PedestalLogic.claimBlocks(ownerTeam, rights, ownerTeam, false);
        assertFalse(blocked);
        assertTrue(PedestalLogic.mayWalk(false, true, false, false, blocked));
        assertTrue(PedestalLogic.mayWalk(true, true, true, true, blocked), "back through a return portal too");
        // checked as themselves the friend would have been kept out
        assertTrue(PedestalLogic.claimBlocks(ownerTeam, friend, friend, false));
        // a stranger the pedestal does not allow keeps their own rights and is refused
        UUID sRights = PedestalLogic.rightsHolder(false, owner, stranger);
        assertEquals(stranger, sRights);
        boolean sBlocked = PedestalLogic.claimBlocks(ownerTeam, sRights, stranger, false);
        assertTrue(sBlocked);
        assertFalse(PedestalLogic.mayWalk(false, false, false, false, sBlocked));
        assertFalse(PedestalLogic.mayWalk(true, true, true, false, sBlocked), "allowed on one side only");
        // an unowned pedestal: everyone is themselves
        assertEquals(friend, PedestalLogic.rightsHolder(true, null, friend));
    }

    @Test
    void claimRule() {
        UUID team = UUID.randomUUID(), p = UUID.randomUUID();
        assertFalse(PedestalLogic.claimBlocks(null, p, p, false), "unclaimed");
        assertFalse(PedestalLogic.claimBlocks(p, p, team, false), "personal claim");
        assertFalse(PedestalLogic.claimBlocks(team, p, team, false), "own party");
        assertFalse(PedestalLogic.claimBlocks(team, p, p, true), "FTB ally");
        assertTrue(PedestalLogic.claimBlocks(team, p, p, false), "someone else's");
    }

    // ------------------------------------------------------------------ broken pedestals (audit L27)

    @Test
    void brokenPedestalsArePrunedAfter90Days() {
        long day = 86_400_000L, now = 1_000 * day;
        assertEquals(0, PedestalLogic.stampBroken(true, 5, now), "a placed pedestal has no break time");
        assertEquals(now, PedestalLogic.stampBroken(false, 0, now), "an old save is stamped now: the full 90 days");
        assertEquals(7, PedestalLogic.stampBroken(false, 7, now));
        assertFalse(PedestalLogic.pruneBroken(false, now - 90 * day, now), "exactly 90 days: kept");
        assertTrue(PedestalLogic.pruneBroken(false, now - 90 * day - 1, now));
        assertFalse(PedestalLogic.pruneBroken(true, now - 400 * day, now), "never while placed");
        assertFalse(PedestalLogic.pruneBroken(false, 0, now), "unstamped: stamped first, never pruned at once");
        assertEquals(500, PedestalLogic.Tuning.DEFAULT.maxPoints(), "pedestal points default to 500");
    }

    // ------------------------------------------------------------------ refunds (audit L17)

    @Test
    void closingALoadingPortalRefundsWhatItPaid() {
        assertEquals(5_000, PedestalLogic.closeRefund(true, 5_000));
        assertEquals(0, PedestalLogic.closeRefund(false, 5_000), "an open portal spent its OP");
        assertEquals(0, PedestalLogic.closeRefund(true, -1));
    }

    @Test
    void savedEnergyCountsLoadingPortals() {
        assertEquals(1_000, PedestalLogic.savedEnergy(1_000, new long[0]));
        assertEquals(1_700, PedestalLogic.savedEnergy(1_000, new long[]{500, 0, 200}));
        assertEquals(500, PedestalLogic.savedEnergy(-3, new long[]{500, -10}));
        assertEquals(Long.MAX_VALUE, PedestalLogic.savedEnergy(Long.MAX_VALUE - 5, new long[]{10, 10}), "never overflows");
    }

    // ------------------------------------------------------------------ chunk caps (audit M7)

    @Test
    void chunkCapMaths() {
        assertEquals(1, PedestalLogic.chunksFor(0));
        assertEquals(9, PedestalLogic.chunksFor(1));
        assertEquals(25, PedestalLogic.chunksFor(2));
        assertEquals(1, PedestalLogic.chunksFor(-3), "never below one chunk");
        int nine = PedestalLogic.chunksFor(T.ticketRadius());
        int perPlayer = PedestalLogic.MAX_CHUNKS_PER_PLAYER, server = PedestalLogic.MAX_CHUNKS_SERVER;
        assertEquals(10, perPlayer / nine, "the default lets one player fill a Chaotic pedestal (10 portals) at the default radius");
        assertNull(PedestalLogic.chunkCap(81, 81, nine, perPlayer, server), "the 10th portal fits");
        assertEquals("chunk_cap", PedestalLogic.chunkCap(90, 90, nine, perPlayer, server), "the 11th is refused");
        assertNull(PedestalLogic.chunkCap(0, server - nine, nine, perPlayer, server), "exactly at the server cap is fine");
        assertEquals("chunk_cap", PedestalLogic.chunkCap(0, server - nine + 1, nine, perPlayer, server), "over the server cap");
        assertNull(PedestalLogic.chunkCap(1_000, 100_000, nine, 0, 0), "0 = no cap");
        assertEquals("chunk_cap", PedestalLogic.chunkCap(1_000, 0, nine, perPlayer, 0), "per-player cap alone");
        assertEquals("chunk_cap", PedestalLogic.chunkCap(0, 1_000, nine, 0, server), "server cap alone");
    }

    @Test
    void chunkLedgerCountsAndNeverDrifts() {
        ChunkLedger l = new ChunkLedger();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        UUID t1 = UUID.randomUUID(), t2 = UUID.randomUUID(), t3 = UUID.randomUUID(), t4 = UUID.randomUUID();
        assertTrue(l.add(t1, a, 9));
        assertTrue(l.add(t2, a, 9));
        assertTrue(l.add(t3, b, 25));
        assertTrue(l.add(t4, null, 9), "a pedestal with no owner, opened by nobody");
        assertEquals(18, l.owner(a));
        assertEquals(25, l.owner(b));
        assertEquals(9, l.owner(null));
        assertEquals(9, l.owner(ChunkLedger.NOBODY));
        assertEquals(52, l.total());
        assertFalse(l.add(t1, b, 9), "the same ticket is counted once");
        assertEquals(52, l.total());
        assertTrue(l.remove(t1));
        assertFalse(l.remove(t1), "releasing twice (close, then unload) counts once");
        assertFalse(l.remove(UUID.randomUUID()));
        assertFalse(l.remove(null));
        assertEquals(9, l.owner(a));
        assertEquals(43, l.total());
        assertFalse(l.add(UUID.randomUUID(), a, 0), "nothing to count");
        // random opens and closes: the totals always equal the sum of what is still held
        java.util.Random r = new java.util.Random(7);
        java.util.Map<UUID, int[]> live = new java.util.HashMap<>();
        UUID[] owners = {a, b, null};
        l.clear();
        assertEquals(0, l.total());
        assertEquals(0, l.owner(a));
        for (int i = 0; i < 5_000; i++) {
            if (live.isEmpty() || r.nextBoolean()) {
                UUID t = UUID.randomUUID();
                int o = r.nextInt(3), c = PedestalLogic.chunksFor(r.nextInt(3));
                l.add(t, owners[o], c);
                live.put(t, new int[]{o, c});
            } else {
                UUID t = live.keySet().iterator().next();
                l.remove(t);
                if (r.nextBoolean()) l.remove(t);
                live.remove(t);
            }
            long sum = 0;
            int[] per = new int[3];
            for (int[] v : live.values()) {
                sum += v[1];
                per[v[0]] += v[1];
            }
            assertEquals(sum, l.total());
            for (int o = 0; o < 3; o++) assertEquals(per[o], l.owner(owners[o]));
            assertEquals(live.size(), l.tickets());
        }
    }
}
