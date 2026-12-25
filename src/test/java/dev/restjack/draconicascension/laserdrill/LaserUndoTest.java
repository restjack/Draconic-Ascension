package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** #418: the Laser Drill undo's history (a ring of the last digs, expiry, the block cap) and its rules for putting back. */
class LaserUndoTest {
    private static final String OW = "minecraft:overworld", NETHER = "minecraft:the_nether";

    /** Records {@code n} blocks in a row at {@code now} (x 0 to n - 1). */
    private static void dig(LaserUndo.History<String> h, long now, int n, String state, int max) {
        for (int i = 0; i < n; i++) h.record(now, OW, i, 64, 0, state, max);
    }

    @Test
    void oneHoldIsOneDig() {
        LaserUndo.History<String> h = new LaserUndo.History<>();
        dig(h, 100, 9, "stone", 3);
        dig(h, 101, 9, "stone", 3);
        assertEquals(1, h.size(), "blocks while use is held go into one dig");
        assertEquals(18, h.peek().size());
        h.end();
        dig(h, 102, 4, "dirt", 3);
        assertEquals(2, h.size(), "after letting go, a new dig");
        assertEquals(4, h.peek().size());
        dig(h, 102 + LaserUndo.GAP_TICKS + 1, 1, "dirt", 3);
        assertEquals(3, h.size(), "a long pause starts a new dig too");
        h.record(102 + LaserUndo.GAP_TICKS + 2, NETHER, 0, 0, 0, "netherrack", 3);
        assertEquals(NETHER, h.peek().dimension, "another dimension starts a new dig");
    }

    @Test
    void keepsTheLastN() {
        LaserUndo.History<String> h = new LaserUndo.History<>();
        for (int d = 0; d < 5; d++) {
            dig(h, d * 10L, d + 1, "dig" + d, 3);
            h.end();
        }
        assertEquals(3, h.size(), "a ring of the last 3");
        assertEquals("dig4", h.pop().state(0), "newest first");
        assertEquals("dig3", h.pop().state(0));
        assertEquals("dig2", h.pop().state(0));
        assertNull(h.pop(), "the two oldest were dropped");
        dig(h, 100, 2, "x", 3);
        h.end();
        dig(h, 110, 2, "y", 3);
        h.end();
        h.trim(1);
        assertEquals(1, h.size(), "a lowered config keeps only the newest");
        assertEquals("y", h.peek().state(0));
        assertFalse(h.record(120, OW, 0, 0, 0, "z", 0), "undo off keeps nothing");
        assertEquals(0, h.size(), "and forgets the rest");
    }

    @Test
    void emptyDigsAreNotKept() {
        LaserUndo.History<String> h = new LaserUndo.History<>();
        h.end();
        assertEquals(0, h.size());
        h.holder(5, OW, 3);
        h.end();
        assertEquals(1, h.size(), "a dig of only chests is kept, to say they never come back");
        assertEquals(0, h.peek().size());
        assertEquals(1, h.peek().holders);
    }

    @Test
    void expiry() {
        LaserUndo.History<String> h = new LaserUndo.History<>();
        long ttl = LaserUndo.ttlTicks(10);
        assertEquals(12_000, ttl, "10 minutes");
        assertEquals(0, LaserUndo.ttlTicks(0), "0 = until logout");
        dig(h, 0, 1, "old", 3);
        h.end();
        dig(h, 5_000, 1, "new", 3);
        h.end();
        assertFalse(h.expire(ttl - 1, ttl), "nothing old enough yet");
        assertTrue(h.expire(ttl, ttl), "the old dig goes at 10 minutes");
        assertEquals(1, h.size());
        assertEquals("new", h.peek().state(0));
        assertFalse(h.expire(Long.MAX_VALUE / 2, 0), "0 never expires");
        assertTrue(LaserUndo.expired(0, ttl, ttl));
        assertFalse(LaserUndo.expired(0, ttl, 0));
    }

    @Test
    void blockCap() {
        LaserUndo.History<String> h = new LaserUndo.History<>();
        int kept = 0;
        for (int i = 0; i < LaserUndo.MAX_BLOCKS + 100; i++) if (h.record(1, OW, i % 64, i / 4096, i / 64 % 64, "s" + i, 3)) kept++;
        assertEquals(LaserUndo.MAX_BLOCKS, kept, "a 15x15 tunnel keeps the first 4096 blocks");
        LaserUndo.Entry<String> e = h.peek();
        assertEquals(LaserUndo.MAX_BLOCKS, e.size());
        assertTrue(e.truncated, "and says the rest were not kept");
        assertEquals("s4095", e.state(4095));
        assertEquals(4095 % 64, e.x(4095));
    }

    @Test
    void middleAndOrder() {
        LaserUndo.History<String> h = new LaserUndo.History<>();
        h.record(1, OW, 0, 10, 0, "top", 3);
        h.record(1, OW, 2, 4, 2, "bottom", 3);
        h.record(1, OW, 1, 7, 1, "mid", 3);
        LaserUndo.Entry<String> e = h.peek();
        assertArrayEquals(new double[]{1.5, 7.5, 1.5}, e.middle());
        List<Integer> order = LaserUndo.order(e);
        assertEquals(List.of("bottom", "mid", "top"), order.stream().map(e::state).toList(), "lowest first, so sand lands");
    }

    @Test
    void matchingItems() {
        assertTrue(LaserUndo.fromItem("minecraft:dirt", "minecraft:dirt", true, false), "dirt for dirt");
        assertTrue(LaserUndo.fromItem("minecraft:diamond_ore", "minecraft:diamond_ore", true, false), "an ore needs the ore item");
        assertFalse(LaserUndo.fromItem("minecraft:redstone_wire", "minecraft:redstone", true, false), "redstone wire: its item has another id");
        assertFalse(LaserUndo.fromItem("minecraft:wheat", "minecraft:wheat_seeds", true, false), "crops: grown from a seed would be a dupe");
        assertFalse(LaserUndo.fromItem("minecraft:oak_door", "minecraft:oak_door", true, true), "doors: two parts");
        assertFalse(LaserUndo.fromItem("minecraft:piston_head", null, false, false), "no item at all");
        assertFalse(LaserUndo.fromItem("minecraft:x", "minecraft:x", false, false), "an item that places another block");
        assertEquals("minecraft:cobblestone", LaserUndo.standIn("minecraft:stone", false), "stone takes cobblestone without silk");
        assertEquals("minecraft:dirt", LaserUndo.standIn("minecraft:grass_block", false), "grass takes dirt");
        assertEquals("minecraft:cobbled_deepslate", LaserUndo.standIn("minecraft:deepslate", false));
        assertNull(LaserUndo.standIn("minecraft:stone", true), "never for an ore");
        assertNull(LaserUndo.standIn("minecraft:diamond_ore", false));
        assertNull(LaserUndo.standIn("minecraft:dirt", false), "dirt is its own item");
        for (String to : LaserUndo.STAND_INS.values()) assertFalse(LaserUndo.STAND_INS.containsKey(to), to + " is a plain block");
        assertEquals(1, LaserUndo.itemsFor(false, 0));
        assertEquals(2, LaserUndo.itemsFor(true, 0), "a double slab takes two");
        assertEquals(4, LaserUndo.itemsFor(false, 4), "four candles take four");
        assertEquals(3, LaserUndo.itemsFor(false, 3), "a block on three faces takes three");
        assertTrue(LaserUndo.growth("age"), "a crop's age starts again");
        assertTrue(LaserUndo.growth("stage"));
        assertTrue(LaserUndo.growth("hatch"));
        assertFalse(LaserUndo.growth("facing"), "the way it faces stays");
        assertFalse(LaserUndo.growth("layers"), "layers are paid for, not reset");
    }

    @Test
    void limits() {
        assertTrue(LaserUndo.spotFree(true, false, false), "air: as the drill left it");
        assertTrue(LaserUndo.spotFree(false, true, false), "flowing water ran in: still free");
        assertFalse(LaserUndo.spotFree(false, true, true), "a source: someone's change");
        assertFalse(LaserUndo.spotFree(false, false, false), "a block: their change wins");
        assertTrue(LaserUndo.inReach(LaserUndo.REACH, 0, 0));
        assertFalse(LaserUndo.inReach(LaserUndo.REACH, 1, 0));
        assertTrue(LaserUndo.cooled(Long.MIN_VALUE, 0));
        assertFalse(LaserUndo.cooled(100, 100 + LaserUndo.COOLDOWN - 1));
        assertTrue(LaserUndo.cooled(100, 100 + LaserUndo.COOLDOWN));
        assertTrue(LaserUndo.cooled(100, 50), "time went back (a new world): allowed");
        assertTrue(LaserUndo.MAX_BLOCKS >= 15 * 15 * 3, "a full Creative area dig fits");
        assertTrue(LaserUndo.DEFAULT_DIGS <= LaserUndo.MAX_DIGS);
    }

    @Test
    void topOfAList() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("dirt", 3);
        m.put("ore", 5);
        m.put("sand", 3);
        m.put("gravel", 1);
        List<Map.Entry<String, Integer>> top = LaserUndo.top(m, 3);
        assertEquals(List.of("ore", "dirt", "sand"), top.stream().map(Map.Entry::getKey).toList(), "most first, ties in order seen");
        assertEquals(0, LaserUndo.top(m, 0).size());
    }
}
