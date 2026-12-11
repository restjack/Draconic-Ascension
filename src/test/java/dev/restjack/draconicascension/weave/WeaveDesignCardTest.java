package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #318: the Weave design card's data and the Crystal Binder's saved designs. */
class WeaveDesignCardTest {
    private static final int NORTH = 2, SOUTH = 3, EAST = 5;

    /** A design tag as a map (the game wraps a CompoundTag). */
    static final class MapData implements WeaveDesignCard.Data {
        final Map<String, Object> m = new HashMap<>();

        MapData put(String k, Object v) {
            m.put(k, v);
            return this;
        }

        @Override public boolean has(String key) { return m.containsKey(key); }
        @Override public String str(String key, String def) { return m.get(key) instanceof String s ? s : def; }
        @Override public int num(String key, int def) { return m.get(key) instanceof Integer i ? i : def; }
        @Override public void putStr(String key, String value) { m.put(key, value); }
        @Override public void remove(String key) { m.remove(key); }

        @Override
        public MapData copy() {
            MapData c = new MapData();
            c.m.putAll(m);
            return c;
        }
    }

    /** A version 2 design (#319): player facing north at copy. */
    private static MapData v2() {
        return new MapData().put("v", 2).put("tap", 0).put("fc", -1).put("pf", NORTH).put("n", "Ore line").put("b", "block.draconicascension.drake_weave_io")
                .put("io", "six sides").put("thr", "two threads").put("cn", "names").put("cmp", 4).put("ns", 3).put("nt", 2).put("keep", 1);
    }

    /** A version 1 design (#81, before #319): no player facing. */
    private static MapData v1() {
        MapData d = v2().put("v", 1);
        d.remove("pf");
        return d;
    }

    @Test
    void version2RoundTripKeepsEveryKeyAndTheFacing() {
        MapData design = v2();
        WeaveDesignCard.Data card = WeaveDesignCard.toCard(design, "Smelter");
        WeaveDesignCard.Data back = WeaveDesignCard.fromCard(card);
        MapData expect = v2().put(WeaveDesignCard.NAME, "Smelter");
        assertEquals(expect.m, ((MapData) back).m);
        assertEquals(NORTH, back.num("pf", -1));
        assertEquals(1, WeaveDesign.playerTurns(back.num("pf", -1), EAST), "a paste facing east turns it once");
        assertEquals(v2().m, design.m, "the source design is not changed");
        assertTrue(WeaveDesignCard.readable(back));
    }

    @Test
    void version1RoundTripStaysWithoutFacing() {
        WeaveDesignCard.Data back = WeaveDesignCard.fromCard(WeaveDesignCard.toCard(v1(), ""));
        assertEquals(v1().m, ((MapData) back).m, "no name added, nothing else changed");
        assertFalse(back.has("pf"));
        assertEquals(1, back.num("v", 0));
        assertEquals(0, WeaveDesign.playerTurns(back.num("pf", -1), SOUTH), "an old design pastes to the same sides");
        assertTrue(WeaveDesignCard.readable(back));
    }

    @Test
    void blankCardAndNewerVersions() {
        assertNull(WeaveDesignCard.fromCard(null));
        assertNull(WeaveDesignCard.fromCard(new MapData()), "a blank card holds no design");
        assertFalse(WeaveDesignCard.readable(v2().put("v", WeaveDesign.VERSION + 1)), "a design from a newer version");
    }

    @Test
    void cardNameReplacesOrDrops() {
        WeaveDesignCard.Data named = WeaveDesignCard.toCard(v2(), "First");
        assertEquals("Second", WeaveDesignCard.toCard(named, "Second").str(WeaveDesignCard.NAME, ""));
        assertFalse(WeaveDesignCard.toCard(named, "  ").has(WeaveDesignCard.NAME));
        assertEquals("Ore line", WeaveDesignCard.shownName(WeaveDesignCard.toCard(named, "")), "no name: the network's name");
        assertEquals("First", WeaveDesignCard.shownName(named));
    }

    @Test
    void namesAreCleanedAndCut() {
        assertEquals("Furnaces", WeaveDesignCard.cleanName("  Furnaces \n"));
        assertEquals("Red", WeaveDesignCard.cleanName("\u00a7cRed"), "a formatting code dropped");
        assertEquals(WeaveDesignCard.NAME_MAX, WeaveDesignCard.cleanName("x".repeat(40)).length());
        assertEquals("", WeaveDesignCard.cleanName(null));
    }

    @Test
    void defaultNames() {
        List<MapData> list = new ArrayList<>();
        assertEquals("Typed", WeaveDesignCard.nameFor(" Typed ", v2(), list));
        assertEquals("Ore line", WeaveDesignCard.nameFor("", v2(), list));
        MapData plain = v2().put("n", "");
        assertEquals("Design 1", WeaveDesignCard.nameFor("", plain, list));
        WeaveDesignCard.save(list, plain, "Design 1");
        assertEquals("Design 2", WeaveDesignCard.nameFor("", plain, list));
    }

    @Test
    void listAddReplaceAndFull() {
        List<MapData> list = new ArrayList<>();
        for (int i = 0; i < WeaveDesignCard.LIST_MAX; i++) assertEquals(WeaveDesignCard.Result.ADDED, WeaveDesignCard.save(list, v2(), "D" + i));
        assertEquals(WeaveDesignCard.Result.FULL, WeaveDesignCard.save(list, v2(), "One more"));
        assertEquals(WeaveDesignCard.LIST_MAX, list.size());
        assertEquals(WeaveDesignCard.Result.REPLACED, WeaveDesignCard.save(list, v1(), "d3"), "the same name, any case, replaces");
        assertEquals(1, list.get(3).num("v", 0));
        assertEquals("d3", list.get(3).str(WeaveDesignCard.NAME, ""));
    }

    @Test
    void listRenameAndDelete() {
        List<MapData> list = new ArrayList<>();
        WeaveDesignCard.save(list, v2(), "Smelter");
        WeaveDesignCard.save(list, v1(), "Sorter");
        assertEquals(WeaveDesignCard.Result.RENAMED, WeaveDesignCard.rename(list, 0, "Smelter", "Smelter 2"));
        assertEquals("Smelter 2", list.get(0).str(WeaveDesignCard.NAME, ""));
        assertEquals(NORTH, list.get(0).num("pf", -1), "a rename keeps the design");
        assertEquals(WeaveDesignCard.Result.TAKEN, WeaveDesignCard.rename(list, 0, "Smelter 2", "SORTER"));
        assertEquals(WeaveDesignCard.Result.RENAMED, WeaveDesignCard.rename(list, 1, "Sorter", "sorter"), "its own name in another case");
        assertEquals(WeaveDesignCard.Result.NO_NAME, WeaveDesignCard.rename(list, 1, "sorter", " "));
        assertEquals(WeaveDesignCard.Result.GONE, WeaveDesignCard.rename(list, 1, "Sorter", "X"), "the row changed since the screen showed it");
        assertEquals(WeaveDesignCard.Result.GONE, WeaveDesignCard.delete(list, 5, "sorter"));
        assertEquals(WeaveDesignCard.Result.DELETED, WeaveDesignCard.delete(list, 0, "Smelter 2"));
        assertEquals(1, list.size());
        assertEquals("sorter", list.get(0).str(WeaveDesignCard.NAME, ""));
        assertTrue(WeaveDesignCard.Result.DELETED.ok());
        assertFalse(WeaveDesignCard.Result.FULL.ok());
    }
}
