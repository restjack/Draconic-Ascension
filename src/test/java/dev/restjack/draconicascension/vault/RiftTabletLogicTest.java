package dev.restjack.draconicascension.vault;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Job 19 part 2: the Vault Tablet's and Vault Terminal's rules (the owner, 2026-12-05). */
class RiftTabletLogicTest {
    private static final RiftTabletLogic.Tuning T = RiftTabletLogic.Tuning.DEFAULT;

    @Test
    void eliNumbers() {
        assertEquals(List.of(3, 6, 12, 24), List.of(T.pairs(0), T.pairs(1), T.pairs(2), T.pairs(3)));
        assertEquals(2_000_000L, T.capacity(0));
        assertEquals(128_000_000L, T.capacity(3));
        assertEquals(20_000L, RiftTabletLogic.cost(T, true));
        assertEquals(80_000L, RiftTabletLogic.cost(T, false), "x4 into another dimension");
    }

    @Test
    void reachByTier() {
        // Drake 256 blocks, Wyvern 1,024, Draconic the whole dimension, Chaotic any dimension
        assertTrue(RiftTabletLogic.reaches(T, 0, true, true, 256, false));
        assertFalse(RiftTabletLogic.reaches(T, 0, true, true, 257, false));
        assertTrue(RiftTabletLogic.reaches(T, 1, true, true, 1024, false));
        assertFalse(RiftTabletLogic.reaches(T, 1, true, true, 1025, false));
        assertTrue(RiftTabletLogic.reaches(T, 2, true, true, 1_000_000, false));
        assertFalse(RiftTabletLogic.reaches(T, 2, true, false, 0, false), "Draconic stays in its dimension");
        assertTrue(RiftTabletLogic.reaches(T, 3, true, false, 0, false));
        assertTrue(RiftTabletLogic.reaches(T, 0, true, false, 0, true), "the Remote Range card reaches from anywhere");
        assertTrue(RiftTabletLogic.reaches(T, 0, false, false, 0, false), "a lost channel (no vault) can always be emptied");
    }

    @Test
    void refusalOrder() {
        assertEquals("no_access", RiftTabletLogic.tabletRefusal(T, 3, false, true, true, 1, false, Long.MAX_VALUE));
        assertEquals("dimension", RiftTabletLogic.tabletRefusal(T, 0, true, true, false, 0, false, Long.MAX_VALUE));
        assertEquals("reach", RiftTabletLogic.tabletRefusal(T, 0, true, true, true, 300, false, Long.MAX_VALUE));
        assertEquals("charge", RiftTabletLogic.tabletRefusal(T, 0, true, true, true, 10, false, 19_999));
        assertNull(RiftTabletLogic.tabletRefusal(T, 0, true, true, true, 10, false, 20_000));
        assertEquals("charge", RiftTabletLogic.tabletRefusal(T, 3, true, true, false, 0, false, 79_999), "the x4 cost counts");
        assertNull(RiftTabletLogic.tabletRefusal(T, 0, true, false, false, 0, false, 20_000), "lost: same-dimension cost");
    }

    @Test
    void terminal() {
        assertEquals("no_access", RiftTabletLogic.terminalRefusal(T, false, true, 1_000));
        assertEquals("dimension", RiftTabletLogic.terminalRefusal(T, true, false, 1_000));
        assertEquals("power", RiftTabletLogic.terminalRefusal(T, true, true, 99));
        assertNull(RiftTabletLogic.terminalRefusal(T, true, true, 100));
        assertEquals(300, RiftTabletLogic.terminalUse(T, 3));
        assertEquals(0, RiftTabletLogic.terminalUse(T, 0));
    }

    @Test
    void pairing() {
        assertEquals("no_access", RiftTabletLogic.pairRefusal(T, 0, false, false, 0));
        assertEquals("paired", RiftTabletLogic.pairRefusal(T, 0, true, true, 0));
        assertEquals("full", RiftTabletLogic.pairRefusal(T, 0, true, false, 3));
        assertNull(RiftTabletLogic.pairRefusal(T, 0, true, false, 2));
        assertNull(RiftTabletLogic.pairRefusal(T, 3, true, false, 23));
    }

    @Test
    void listOrder() {
        var a = new RiftTabletLogic.Pair<>("a", false, 0, 0);
        var b = new RiftTabletLogic.Pair<>("b", false, 50, 1);
        var c = new RiftTabletLogic.Pair<>("c", true, 0, 2);
        var d = new RiftTabletLogic.Pair<>("d", false, 0, 3);
        List<String> order = RiftTabletLogic.ordered(List.of(a, b, c, d)).stream().map(RiftTabletLogic.Pair::channel).toList();
        assertEquals(List.of("c", "b", "a", "d"), order, "favourites, then recent, then pair order");
    }

    @Test
    void lastOpened() {
        var a = new RiftTabletLogic.Pair<>("a", true, 10, 0);
        var b = new RiftTabletLogic.Pair<>("b", false, 50, 1);
        var c = new RiftTabletLogic.Pair<>("c", false, 0, 2);
        assertEquals("b", RiftTabletLogic.last(List.of(a, b, c)), "the last opened, favourite or not");
        assertNull(RiftTabletLogic.last(List.of(c)), "never opened: show the list");
        assertNull(RiftTabletLogic.last(List.<RiftTabletLogic.Pair<String>>of()));
    }

    @Test
    void labels() {
        assertEquals("Base storage", RiftTabletLogic.cleanLabel("  Base storage "));
        assertEquals("Red", RiftTabletLogic.cleanLabel("§cRed"), "formatting codes go");
        assertEquals("ab", RiftTabletLogic.cleanLabel("a\nb"));
        assertEquals(32, RiftTabletLogic.cleanLabel("x".repeat(50)).length());
        assertEquals("", RiftTabletLogic.cleanLabel(null));
    }

    @Test
    void filter() {
        assertTrue(RiftTabletLogic.shows("all", "public"));
        assertTrue(RiftTabletLogic.shows("team", "team"));
        assertFalse(RiftTabletLogic.shows("personal", "public"));
    }

    private static RiftTabletLogic.Pair<String> p(String ch, boolean fav, long last, int order) {
        return new RiftTabletLogic.Pair<>(ch, fav, last, order);
    }

    @Test
    void terminalRoomGoesToTheOldestUnpinned() {
        assertEquals(2, RiftTabletLogic.makeRoom(List.of(p("a", true, 1, 0), p("b", false, 50, 1), p("c", false, 10, 2), p("d", true, 0, 3))));
        assertEquals(1, RiftTabletLogic.makeRoom(List.of(p("a", false, 5, 0), p("b", false, 0, 1))), "never opened counts as oldest");
        assertEquals(-1, RiftTabletLogic.makeRoom(List.of(p("a", true, 5, 0), p("b", true, 0, 1))), "all pinned: no room");
        assertEquals(-1, RiftTabletLogic.makeRoom(List.<RiftTabletLogic.Pair<String>>of()));
    }

    @Test
    void terminalLoadKeepsLiveChannelsUpToTheCap() {
        List<RiftTabletLogic.Pair<String>> pairs = List.of(p("old", false, 1, 0), p("gone", true, 9, 1), p("pin", true, 0, 2),
                p("new", false, 8, 3), p("mid", false, 4, 4));
        assertEquals(List.of("old", "pin", "new", "mid"), RiftTabletLogic.keep(pairs, c -> !c.equals("gone"), 10), "gone channels drop, order kept");
        assertEquals(List.of("pin", "new", "mid"), RiftTabletLogic.keep(pairs, c -> !c.equals("gone"), 3), "pins first, then the most recent");
        assertEquals(List.of("pin"), RiftTabletLogic.keep(pairs, c -> !c.equals("gone"), 1));
        assertTrue(RiftTabletLogic.TERMINAL_PAIRS >= 24, "at least what the biggest tablet pairs");
    }
}
