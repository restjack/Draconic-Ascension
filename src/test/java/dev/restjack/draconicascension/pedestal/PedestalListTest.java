package dev.restjack.draconicascension.pedestal;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PedestalListTest {
    private static final String OW = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";

    private static PedestalPoint p(String name, double x, String dim, long used, boolean fav) {
        PedestalPoint p = new PedestalPoint(UUID.nameUUIDFromBytes(name.getBytes()), name, x, 64, 0, dim, 0, 0);
        p.lastUsed = used;
        p.fav = fav;
        return p;
    }

    private static List<String> names(List<PedestalPoint> l) {
        List<String> out = new ArrayList<>();
        for (PedestalPoint p : l) out.add(p.name);
        return out;
    }

    private final PedestalPoint farm = p("Farm", 300, OW, 1000, false), base = p("base", 50, OW, 5000, false),
            hub = p("Nether Hub", 10, NETHER, 0, false), mine = p("Mine", 1200, OW, 3000, true), end = p("End City", 99, END, 2000, false);
    private final List<PedestalPoint> all = List.of(farm, base, hub, mine, end);
    private final Map<PedestalPoint, Integer> spots = Map.of(hub, 0, farm, 2);

    private List<String> sort(int sort, String q) {
        return names(PedestalList.sorted(all, sort, q, p -> spots.getOrDefault(p, -1),
                p -> p.dim.equals(OW) ? (long) p.x : -1, p -> (long) p.x * 10));
    }

    @Test
    void favouritesComeFirstInEverySort() {
        for (int s = 0; s < PedestalList.SORTS; s++) assertEquals("Mine", sort(s, "").get(0), "sort " + s);
    }

    @Test
    void sortByName() {
        assertEquals(List.of("Mine", "base", "End City", "Farm", "Nether Hub"), sort(PedestalList.NAME, ""));
    }

    @Test
    void sortBySpotPutsPointsOffSpotLastByName() {
        assertEquals(List.of("Mine", "Nether Hub", "Farm", "base", "End City"), sort(PedestalList.SPOT, ""));
    }

    @Test
    void sortByDistancePutsOtherDimensionsLast() {
        assertEquals(List.of("Mine", "base", "Farm", "End City", "Nether Hub"), sort(PedestalList.DISTANCE, ""));
    }

    @Test
    void sortByLastUsedNewestFirstNeverLast() {
        assertEquals(List.of("Mine", "base", "End City", "Farm", "Nether Hub"), sort(PedestalList.USED, ""));
    }

    @Test
    void sortByCost() {
        assertEquals(List.of("Mine", "Nether Hub", "base", "End City", "Farm"), sort(PedestalList.COST, ""));
    }

    @Test
    void searchIsCaseInsensitivePartOfName() {
        assertEquals(List.of("Nether Hub"), sort(PedestalList.NAME, "HUB"));
        assertEquals(List.of("Mine", "base", "End City", "Farm", "Nether Hub"), sort(PedestalList.NAME, "  "));
        assertEquals(List.of(), sort(PedestalList.NAME, "zzz"));
        assertEquals(List.of("Mine", "base", "End City", "Nether Hub"), sort(PedestalList.NAME, "e"));
    }

    @Test
    void pagesOf50() {
        List<Integer> rows = new ArrayList<>();
        for (int i = 0; i < 120; i++) rows.add(i);
        assertEquals(3, PedestalList.pages(120, 50));
        assertEquals(1, PedestalList.pages(0, 50));
        assertEquals(50, PedestalList.page(rows, 0, 50).size());
        assertEquals(20, PedestalList.page(rows, 2, 50).size());
        assertEquals(100, PedestalList.page(rows, 2, 50).get(0));
        assertEquals(100, PedestalList.page(rows, 9, 50).get(0)); // past the end: the last page
        assertEquals(0, PedestalList.page(rows, -3, 50).get(0));
        assertEquals(2, PedestalList.clampPage(7, 120, 50));
        assertTrue(PedestalList.page(List.of(), 0, 50).isEmpty());
    }

    @Test
    void agoTexts() {
        assertEquals("-", PedestalList.ago(-1));
        assertEquals("now", PedestalList.ago(30_000));
        assertEquals("5 min", PedestalList.ago(5 * 60_000));
        assertEquals("3 h", PedestalList.ago(3 * 3_600_000L));
        assertEquals("2 d", PedestalList.ago(2 * 86_400_000L));
        assertEquals("21 d", PedestalList.ago(21 * 86_400_000L));
        assertEquals(-1, PedestalList.since(0, 1000));
        assertEquals(400, PedestalList.since(600, 1000));
    }

    @Test
    void farTexts() {
        assertEquals("450", PedestalList.far(OW, 0, 0, OW, 450, 0, 450));
        assertEquals("2.3k", PedestalList.far(OW, 0, 0, OW, 2300, 0, 2300));
        assertEquals("N 2.3k", PedestalList.far(OW, 0, 0, NETHER, 2300, 0, 0));
        assertEquals("OW 800", PedestalList.far(NETHER, 0, 0, OW, 800, 0, 0));
        assertEquals("N 0", PedestalList.far(OW, 800, 0, NETHER, 100, 0, 0)); // 800 / 8 = 100
        assertEquals("E", PedestalList.far(OW, 0, 0, END, 100, 0, 0));
        assertEquals("T", PedestalList.far(OW, 0, 0, "twilightforest:twilight_forest", 100, 0, 0));
    }

    @Test
    void defaultIcons() {
        assertEquals("minecraft:grass_block", PedestalList.defaultIcon(OW, -1));
        assertEquals("minecraft:netherrack", PedestalList.defaultIcon(NETHER, -1));
        assertEquals("minecraft:end_stone", PedestalList.defaultIcon(END, -1));
        assertEquals("minecraft:ender_pearl", PedestalList.defaultIcon("mod:somewhere", -1));
        assertEquals("draconicascension:wyvern_dislocator_pedestal", PedestalList.defaultIcon(NETHER, 1));
        assertEquals("draconicascension:chaotic_dislocator_pedestal", PedestalList.defaultIcon(OW, 9));
        PedestalPoint p = p("x", 0, OW, 0, false);
        assertEquals("minecraft:grass_block", PedestalList.icon(p, -1));
        p.icon = "minecraft:diamond";
        assertEquals("minecraft:diamond", PedestalList.icon(p, 2));
    }
}
