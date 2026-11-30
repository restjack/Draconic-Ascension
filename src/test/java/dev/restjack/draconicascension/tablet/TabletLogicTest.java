package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TabletLogicTest {
    private static final TabletLogic.Tuning T = TabletLogic.Tuning.DEFAULT;
    private static final PedestalLogic.Tuning P = PedestalLogic.Tuning.DEFAULT;

    @Test
    void tierLimits() {
        assertArrayEquals(new int[]{1, 4, 16, 0}, new int[]{TabletLogic.activeMax(T, 0), TabletLogic.activeMax(T, 1), TabletLogic.activeMax(T, 2), TabletLogic.activeMax(T, 3)});
        assertArrayEquals(new int[]{1, 1, 2, 3}, new int[]{TabletLogic.portalsAtOnce(T, 0), TabletLogic.portalsAtOnce(T, 1), TabletLogic.portalsAtOnce(T, 2), TabletLogic.portalsAtOnce(T, 3)});
        assertEquals(2_000_000L, TabletLogic.capacity(T, 0));
        assertEquals(128_000_000L, TabletLogic.capacity(T, 3));
        for (int t = 0; t < 4; t++) {
            assertEquals(t >= 2, TabletLogic.crossDim(T, t), "cross " + t);
            assertEquals(t >= 2, TabletLogic.recall(T, t), "recall " + t);
            assertEquals(t == 3, TabletLogic.party(T, t), "party " + t);
        }
        assertEquals(300, T.cooldownTicks()); // 15 s at every tier
        assertEquals(TabletLogic.CHAOTIC, TabletLogic.tier(9));
    }

    @Test
    void whyOrder() {
        // everything wrong at once on a Drake tablet: the first in the order wins, then each in turn
        assertEquals("not_active", TabletLogic.why(T, 0, TabletLogic.PARTY, false, true, 10, 5, 0, 100));
        assertEquals("no_cross_dim", TabletLogic.why(T, 0, TabletLogic.PARTY, true, true, 10, 5, 0, 100));
        assertEquals("cooldown", TabletLogic.why(T, 0, TabletLogic.PARTY, true, false, 10, 5, 0, 100));
        assertEquals("max_open", TabletLogic.why(T, 0, TabletLogic.PARTY, true, false, 0, 1, 0, 100));
        assertEquals("low_charge", TabletLogic.why(T, 0, TabletLogic.PARTY, true, false, 0, 0, 0, 100));
        assertEquals("no_party", TabletLogic.why(T, 0, TabletLogic.PARTY, true, false, 0, 0, 100, 100));
        assertEquals("no_recall", TabletLogic.why(T, 1, TabletLogic.RECALL, false, false, 0, 0, 100, 100));
        assertNull(TabletLogic.why(T, 2, TabletLogic.RECALL, false, false, 0, 0, 100, 100), "home needs no check mark");
        assertNull(TabletLogic.why(T, 0, TabletLogic.BACK, false, false, 0, 0, 100, 100), "Back needs no check mark");
        assertNull(TabletLogic.why(T, 3, TabletLogic.PARTY, true, true, 0, 2, 100, 100));
        assertEquals("max_open", TabletLogic.why(T, 3, TabletLogic.NORMAL, true, true, 0, 3, 100, 100));
        assertNull(TabletLogic.why(T, 2, TabletLogic.NORMAL, true, true, 0, 1, 100, 100));
    }

    @Test
    void partyCostsTwice() {
        long normal = TabletLogic.cost(P, T, 1000, false, false);
        assertEquals(PedestalLogic.openCost(P, 1000, false), normal);
        assertEquals(75_000L, normal);
        assertEquals(2 * normal, TabletLogic.cost(P, T, 1000, false, true));
        assertEquals(2 * 4 * normal, TabletLogic.cost(P, T, 1000, true, true));
        assertEquals(400, TabletLogic.openTicks(T, true));
        assertEquals(200, TabletLogic.openTicks(T, false));
    }

    /** The first cell (bottom left) of each candidate as (dx, dz). */
    private static List<int[]> starts(int fx, int fz) {
        List<int[]> out = new ArrayList<>();
        for (TabletLogic.Placement p : TabletLogic.placements(fx, fz, 2, 1, 2)) out.add(new int[]{p.cells()[0][0], p.cells()[0][2]});
        return out;
    }

    @Test
    void placementsNorth() {
        // facing north (0, -1): front is -z, right is +x (east)
        List<int[]> s = starts(0, -1);
        assertEquals(6, s.size());
        assertArrayEquals(new int[]{0, -2}, s.get(0)); // 2 in front
        assertArrayEquals(new int[]{0, -3}, s.get(1)); // 3 in front
        assertArrayEquals(new int[]{-2, -2}, s.get(2)); // 2 in front, 2 to the left (west)
        assertArrayEquals(new int[]{2, -2}, s.get(3)); // 2 to the right (east)
        assertArrayEquals(new int[]{-2, -3}, s.get(4));
        assertArrayEquals(new int[]{2, -3}, s.get(5));
        assertTrue(TabletLogic.placements(0, -1, 2, 1, 2).get(0).spansX());
    }

    @Test
    void placementsOtherFacings() {
        // east (1, 0): front +x, right +z (south), left -z
        assertArrayEquals(new int[]{2, 0}, starts(1, 0).get(0));
        assertArrayEquals(new int[]{2, -2}, starts(1, 0).get(2));
        assertFalse(TabletLogic.placements(1, 0, 2, 1, 2).get(0).spansX());
        // south (0, 1): front +z, right -x
        assertArrayEquals(new int[]{0, 2}, starts(0, 1).get(0));
        assertArrayEquals(new int[]{2, 2}, starts(0, 1).get(2));
        assertArrayEquals(new int[]{-2, 2}, starts(0, 1).get(3));
        // west (-1, 0): front -x, right -z
        assertArrayEquals(new int[]{-2, 0}, starts(-1, 0).get(0));
        assertArrayEquals(new int[]{-3, 0}, starts(-1, 0).get(1));
        assertArrayEquals(new int[]{-2, 2}, starts(-1, 0).get(2));
    }

    @Test
    void placementCellsBottomRowFirst() {
        TabletLogic.Placement p = TabletLogic.placements(0, -1, 2, 2, 3).get(0);
        assertEquals(6, p.cells().length);
        assertEquals(2, p.width());
        for (int k = 0; k < 6; k++) assertEquals(k / 2, p.cells()[k][1], "row of cell " + k);
        assertArrayEquals(new int[]{0, 0, -2}, p.cells()[0]);
        assertArrayEquals(new int[]{1, 0, -2}, p.cells()[1]);
        Set<String> seen = new HashSet<>();
        for (int[] c : p.cells()) assertTrue(seen.add(c[0] + "," + c[1] + "," + c[2]));
    }

    @Test
    void wheelList() {
        List<String> active = List.of("a", "b*", "c", "d*");
        assertEquals(List.of("b*", "d*"), TabletLogic.wheelList(active, s -> s.endsWith("*")));
        assertEquals(List.of("a", "c"), TabletLogic.wheelList(List.of("a", "c"), s -> s.endsWith("*")), "no favourites: every active point");
        List<Integer> favs = new ArrayList<>();
        for (int i = 0; i < 17; i++) favs.add(i);
        assertEquals(3, TabletLogic.wheelPages(favs.size()));
        assertEquals(1, TabletLogic.wheelPages(0));
        assertEquals(1, TabletLogic.wheelPages(8));
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 7), TabletLogic.wheelPage(favs, 0));
        assertEquals(List.of(16), TabletLogic.wheelPage(favs, 2));
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 7), TabletLogic.wheelPage(favs, 3), "pages wrap round");
        assertEquals(List.of(16), TabletLogic.wheelPage(favs, -1));
    }

    @Test
    void homeTargetOrder() {
        assertEquals(TabletLogic.HOME_POINT, TabletLogic.homeTarget(true, true));
        assertEquals(TabletLogic.HOME_POINT, TabletLogic.homeTarget(true, false));
        assertEquals(TabletLogic.HOME_PEDESTAL, TabletLogic.homeTarget(false, true));
        assertEquals(TabletLogic.HOME_NONE, TabletLogic.homeTarget(false, false));
    }

    @Test
    void activateRespectsTheCap() {
        List<UUID> active = new ArrayList<>();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertNull(TabletLogic.toggleActive(active, a, 1));
        assertEquals("active_full", TabletLogic.toggleActive(active, b, 1));
        assertEquals(List.of(a), active);
        assertNull(TabletLogic.toggleActive(active, a, 1)); // untick
        assertTrue(active.isEmpty());
        // unlimited
        for (int i = 0; i < 40; i++) assertNull(TabletLogic.toggleActive(active, UUID.randomUUID(), 0));
        assertEquals(40, active.size());
        // above an old cap (after a tier change): unticking still works, adding doesn't
        assertEquals("active_full", TabletLogic.toggleActive(active, b, 16));
        assertNull(TabletLogic.toggleActive(active, active.get(0), 16));
        assertTrue(TabletLogic.roomToActivate(3, 4));
        assertFalse(TabletLogic.roomToActivate(4, 4));
        assertTrue(TabletLogic.roomToActivate(1000, 0));
    }

    @Test
    void captureNames() {
        List<PedestalPoint> list = new ArrayList<>();
        assertEquals("Birch Forest", TabletLogic.captureName("Birch Forest", list));
        list.add(new PedestalPoint(UUID.randomUUID(), "Birch Forest", 0, 0, 0, "minecraft:overworld", 0, 0));
        assertEquals("Birch Forest 2", TabletLogic.captureName("Birch Forest", list));
        assertEquals("Point", TabletLogic.captureName("", list));
    }

    @Test
    void charge() {
        long cap = 2_000_000L, rate = TabletLogic.receiveRate(cap, 20);
        assertEquals(100_000L, rate);
        assertEquals(100_000L, TabletLogic.receive(0, cap, rate, Long.MAX_VALUE), "clamped to the rate");
        assertEquals(50L, TabletLogic.receive(cap - 50, cap, rate, 1_000_000), "clamped to the room");
        assertEquals(0L, TabletLogic.receive(cap, cap, rate, 1_000_000));
        assertEquals(10L, TabletLogic.receive(0, cap, rate, 10));
        assertEquals(0L, TabletLogic.receive(0, cap, rate, -5));
        assertEquals(-1L, TabletLogic.afterSpend(10, 11), "never below 0: refused");
        assertEquals(0L, TabletLogic.afterSpend(10, 10));
        assertEquals(10L, TabletLogic.afterSpend(10, 0));
        assertEquals(15L, TabletLogic.seconds(300));
        assertEquals(1L, TabletLogic.seconds(1));
        assertEquals(0L, TabletLogic.seconds(0));
    }
}
