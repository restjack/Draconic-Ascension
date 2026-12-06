package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.vault.RiftListLogic.Entry;
import dev.restjack.draconicascension.vault.RiftListLogic.Line;
import dev.restjack.draconicascension.vault.RiftListLogic.Section;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Issue #1: the Rift Tablet / Rift Terminal list's search, filter, sort and sections (design A). */
class RiftListLogicTest {
    /** The mockup's channels (docs/mockups/rift-remote-common.js), cut down. */
    private static Entry<String> e(String label, int tier, String scope, boolean pinned, int recent, boolean otherDim, long dist, long used, long slots) {
        return new Entry<>(label, label, label + " " + scope, tier, scope, false, pinned, recent, otherDim, dist, used, slots);
    }

    private static Entry<String> lost(String label) {
        return new Entry<>(label, label, label, 3, "personal", true, false, -1, false, 0, 3, 180);
    }

    private static final Entry<String> BASE = e("Base storage", 3, "personal", true, 0, false, 12, 214, 360);
    private static final Entry<String> ORE = e("Ore processing", 2, "team", true, 1, false, 340, 131, 135);
    private static final Entry<String> MOBS = e("Mob drops", 1, "personal", false, -1, false, 880, 47, 90);
    private static final Entry<String> NETHER = e("Nether farm", 2, "team", false, 2, true, 0, 98, 270);
    private static final Entry<String> END = e("End loot", 3, "personal", false, -1, true, 0, 12, 180);
    private static final Entry<String> TRADE = e("Trade hub", 0, "public", false, -1, false, 2140, 60, 60);
    private static final Entry<String> PINK = e("Pink / Pink / Lime", 0, "personal", false, 3, false, 45, 1, 60);
    private static final Entry<String> LOST = lost("Black / Black / Black");
    private static final List<Entry<String>> ALL = List.of(BASE, ORE, MOBS, NETHER, END, TRADE, PINK, LOST);

    private static List<String> rows(List<Line<String>> lines) {
        List<String> out = new ArrayList<>();
        for (Line<String> l : lines) out.add(l.heading() ? "#" + l.section().id : l.entry().ref());
        return out;
    }

    private static List<String> sorted(String sort, boolean reverse) {
        List<Entry<String>> l = new ArrayList<>(List.of(BASE, MOBS, END, TRADE, NETHER));
        l.sort(RiftListLogic.order(sort, reverse));
        return l.stream().map(Entry::ref).toList();
    }

    @Test
    void sections() {
        assertEquals(List.of("#pinned", "Base storage", "Ore processing",
                "#recent", "Nether farm", "Pink / Pink / Lime",
                "#channels", "End loot", "Mob drops", "Trade hub",
                "#lost", "Black / Black / Black"), rows(RiftListLogic.lines(ALL, "all", "", "name", false)));
    }

    @Test
    void emptySectionsHaveNoHeading() {
        List<String> r = rows(RiftListLogic.lines(List.of(MOBS, TRADE), "all", "", "name", false));
        assertEquals(List.of("#channels", "Mob drops", "Trade hub"), r);
        assertTrue(RiftListLogic.lines(List.<Entry<String>>of(), "all", "", "name", false).isEmpty());
    }

    @Test
    void recentKeepsItsOwnOrder() {
        // reversed name order still lists Recent opened-last first
        List<String> r = rows(RiftListLogic.lines(ALL, "all", "", "name", true));
        int i = r.indexOf("#recent");
        assertEquals(List.of("Nether farm", "Pink / Pink / Lime"), r.subList(i + 1, i + 3));
        assertEquals(List.of("Ore processing", "Base storage"), r.subList(1, 3), "pinned follows the reversed sort");
    }

    @Test
    void lostIsNeverPinnedOrRecent() {
        Entry<String> odd = new Entry<>("x", "x", "x", 0, "personal", true, true, 0, false, 0, 1, 60);
        assertEquals(List.of("#lost", "x"), rows(RiftListLogic.lines(List.of(odd), "all", "", "name", false)));
    }

    @Test
    void sortByName() {
        assertEquals(List.of("Base storage", "End loot", "Mob drops", "Nether farm", "Trade hub"), sorted("name", false));
        assertEquals(List.of("Trade hub", "Nether farm", "Mob drops", "End loot", "Base storage"), sorted("name", true));
    }

    @Test
    void sortByTier() {
        // Chaotic first, ties by name
        assertEquals(List.of("Base storage", "End loot", "Nether farm", "Mob drops", "Trade hub"), sorted("tier", false));
        assertEquals(List.of("Trade hub", "Mob drops", "Nether farm", "End loot", "Base storage"), sorted("tier", true));
    }

    @Test
    void sortByDistance() {
        // nearest first, then the other dimensions (by name), then lost
        assertEquals(List.of("Base storage", "Mob drops", "Trade hub", "End loot", "Nether farm"), sorted("dist", false));
        assertEquals(List.of("Nether farm", "End loot", "Trade hub", "Mob drops", "Base storage"), sorted("dist", true));
        List<Entry<String>> l = new ArrayList<>(List.of(LOST, END, BASE));
        l.sort(RiftListLogic.order("dist", false));
        assertEquals(List.of("Base storage", "End loot", "Black / Black / Black"), l.stream().map(Entry::ref).toList());
    }

    @Test
    void sortByFill() {
        // fullest first: Trade 100%, Base 59%, Mob 52%, Nether 36%, End 7%
        assertEquals(List.of("Trade hub", "Base storage", "Mob drops", "Nether farm", "End loot"), sorted("fill", false));
        assertEquals(List.of("End loot", "Nether farm", "Mob drops", "Base storage", "Trade hub"), sorted("fill", true));
    }

    @Test
    void fillOfAnEmptyChannelIsZero() {
        assertEquals(0, e("z", 0, "public", false, -1, false, 0, 0, 0).fill());
    }

    @Test
    void sortMenuPickTwiceReverses() {
        assertTrue(RiftListLogic.reverseAfterPick("name", false, "name"));
        assertFalse(RiftListLogic.reverseAfterPick("name", true, "name"));
        assertFalse(RiftListLogic.reverseAfterPick("name", true, "fill"), "a new sort starts in its normal order");
    }

    @Test
    void filterAndCounts() {
        assertEquals(8, RiftListLogic.count(ALL, "all"));
        assertEquals(1, RiftListLogic.count(ALL, "public"));
        assertEquals(2, RiftListLogic.count(ALL, "team"));
        assertEquals(5, RiftListLogic.count(ALL, "personal"));
        assertEquals(List.of("#pinned", "Ore processing", "#recent", "Nether farm"), rows(RiftListLogic.lines(ALL, "team", "", "name", false)));
        assertEquals(List.of("#channels", "Trade hub"), rows(RiftListLogic.lines(ALL, "public", "", "name", false)));
    }

    @Test
    void search() {
        assertTrue(RiftListLogic.matches(BASE, "all", "BASE"), "any case");
        assertTrue(RiftListLogic.matches(BASE, "all", "  stor "), "trimmed");
        assertTrue(RiftListLogic.matches(ORE, "all", "team"), "the search words (scope here)");
        assertFalse(RiftListLogic.matches(ORE, "personal", "ore"), "the filter still applies");
        assertTrue(RiftListLogic.matches(MOBS, "all", null));
        assertEquals(List.of("#recent", "Pink / Pink / Lime"), rows(RiftListLogic.lines(ALL, "all", "pink", "name", false)));
        assertTrue(RiftListLogic.lines(ALL, "all", "nothing like this", "name", false).isEmpty());
    }

    @Test
    void plainDimensionNames() {
        assertEquals("Overworld", RiftListLogic.dimName("minecraft:overworld"));
        assertEquals("The Nether", RiftListLogic.dimName("minecraft:the_nether"));
        assertEquals("The End", RiftListLogic.dimName("minecraft:the_end"));
        assertEquals("Deep Caves", RiftListLogic.dimName("somemod:deep_caves"));
        assertEquals("Mining World", RiftListLogic.dimName("somemod:mining/world"));
        assertEquals("", RiftListLogic.dimName(""));
        assertEquals("", RiftListLogic.dimName(null));
    }

    @Test
    void oneItemNotOneItems() {
        assertEquals("item", RiftListLogic.plural(1, "item"));
        assertEquals("items", RiftListLogic.plural(0, "item"));
        assertEquals("items", RiftListLogic.plural(2, "item"));
        assertEquals("vault", RiftListLogic.plural(1, "vault"));
    }

    @Test
    void shortNumbers() {
        assertEquals("128M", RiftListLogic.shortNum(128_000_000L));
        assertEquals("18.4M", RiftListLogic.shortNum(18_400_000L));
        assertEquals("2M", RiftListLogic.shortNum(2_000_000L));
        assertEquals("20k", RiftListLogic.shortNum(20_000L));
        assertEquals("9,999", RiftListLogic.shortNum(9_999L));
        assertEquals("1.5G", RiftListLogic.shortNum(1_500_000_000L));
    }

    @Test
    void everySortAndFilterHasAKnownName() {
        assertEquals(List.of("name", "tier", "dist", "fill"), List.of(RiftListLogic.SORTS));
        assertEquals(List.of("all", "public", "team", "personal"), List.of(RiftListLogic.FILTERS));
        assertEquals(4, Section.values().length);
    }
}
