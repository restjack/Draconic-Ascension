package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #433: the drop-down picker's search: every typed word must be in one of the entry's texts, case and order ignored. */
class PickSearchTest {
    private static final List<String> FIRE = List.of("Fire Aspect", "minecraft:fire_aspect", "Minecraft");
    private static final List<String> ZAP = List.of("Zap", "somemod:zap", "Some Mod");

    @Test
    void blankMatchesAll() {
        assertTrue(PickSearch.matches("", FIRE));
        assertTrue(PickSearch.matches("   ", FIRE));
        assertTrue(PickSearch.matches(null, FIRE));
        assertEquals(List.of(), PickSearch.words("  "));
    }

    @Test
    void everyWordMustBeFound() {
        assertTrue(PickSearch.matches("fire asp", FIRE));
        assertTrue(PickSearch.matches("ASP fire", FIRE), "order and case don't matter");
        assertFalse(PickSearch.matches("fire sharp", FIRE));
        assertTrue(PickSearch.matches("fire_aspect", FIRE), "the id");
        assertTrue(PickSearch.matches("some mod", ZAP), "the mod's name");
        assertFalse(PickSearch.matches("minecraft", ZAP));
    }

    @Test
    void filterKeepsOrder() {
        List<List<String>> all = List.of(FIRE, ZAP);
        assertSame(all, PickSearch.filter(all, "", t -> t), "blank: the same list");
        assertEquals(List.of(ZAP), PickSearch.filter(all, "zap", t -> t));
        assertEquals(List.of(FIRE, ZAP), PickSearch.filter(all, "a", t -> t));
        assertEquals(List.of(), PickSearch.filter(all, "nothing", t -> t));
    }

    @Test
    void scrollStaysInRange() {
        assertEquals(0, PickSearch.clampScroll(-3, 7, 20));
        assertEquals(13, PickSearch.clampScroll(99, 7, 20));
        assertEquals(0, PickSearch.clampScroll(5, 7, 4), "all fit: no scroll");
        assertEquals(0, PickSearch.scrollTo(-1, 7, 20), "no pick: the top");
        assertEquals(0, PickSearch.scrollTo(2, 7, 20));
        assertEquals(7, PickSearch.scrollTo(10, 7, 20), "the pick in the middle");
        assertEquals(13, PickSearch.scrollTo(19, 7, 20), "the last row: the end");
    }
}
