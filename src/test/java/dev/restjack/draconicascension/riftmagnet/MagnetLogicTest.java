package dev.restjack.draconicascension.riftmagnet;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MagnetLogicTest {
    @Test
    void normalizesEntries() {
        assertEquals("minecraft:stone", MagnetLogic.normalize(" Stone "));
        assertEquals("create:cogwheel", MagnetLogic.normalize("create:cogwheel"));
        assertEquals("@create", MagnetLogic.normalize("@Create"));
        assertEquals("#c:ores", MagnetLogic.normalize("#c:ores"));
        assertEquals("#minecraft:logs", MagnetLogic.normalize("#logs"));
        assertNull(MagnetLogic.normalize(""));
        assertNull(MagnetLogic.normalize("@create:x"));
        assertNull(MagnetLogic.normalize("a:b:c"));
        assertNull(MagnetLogic.normalize(":stone"));
        assertNull(MagnetLogic.normalize("bad item"));
        assertNull(MagnetLogic.normalize("#"));
        assertNull(MagnetLogic.normalize("x".repeat(MagnetLogic.ENTRY_MAX + 1)));
    }

    @Test
    void filterMatchesItemModAndTag() {
        Set<String> tags = Set.of("c:ores", "minecraft:logs");
        List<String> entries = List.of("minecraft:cobblestone", "@create", "#c:ores");
        assertTrue(MagnetLogic.matches(entries, "minecraft:cobblestone", tags::contains));
        assertTrue(MagnetLogic.matches(entries, "create:cogwheel", t -> false));
        assertTrue(MagnetLogic.matches(entries, "minecraft:iron_ore", tags::contains));
        assertFalse(MagnetLogic.matches(entries, "minecraft:dirt", t -> false));
        assertFalse(MagnetLogic.matches(entries, "createaddition:wire", t -> false)); // a longer mod id is a different mod
    }

    @Test
    void filterModes() {
        assertTrue(MagnetLogic.allowed(MagnetLogic.FILTER_OFF, false));
        assertTrue(MagnetLogic.allowed(MagnetLogic.FILTER_ALLOW, true));
        assertFalse(MagnetLogic.allowed(MagnetLogic.FILTER_ALLOW, false));
        assertFalse(MagnetLogic.allowed(MagnetLogic.FILTER_DENY, true));
        assertTrue(MagnetLogic.allowed(MagnetLogic.FILTER_DENY, false));
    }

    @Test
    void throwCooldown() {
        assertTrue(MagnetLogic.thrownRecently(true, 10, 60));
        assertFalse(MagnetLogic.thrownRecently(true, 60, 60));
        assertFalse(MagnetLogic.thrownRecently(false, 0, 60)); // mob drops: at once
    }

    @Test
    void costs() {
        assertEquals(256, MagnetLogic.upkeep(256, 0, 8));
        assertEquals(256, MagnetLogic.upkeep(256, 0, 3)); // a small range still pays the base
        assertEquals(256L * 3 * 4, MagnetLogic.upkeep(256, 2, 32));
        assertEquals(5, MagnetLogic.affordable(1000, 200, 64));
        assertEquals(64, MagnetLogic.affordable(1_000_000, 200, 64));
        assertEquals(0, MagnetLogic.affordable(199, 200, 64));
        assertEquals(64, MagnetLogic.affordable(0, 0, 64)); // free when the config cost is 0
    }

    @Test
    void xpMaths() {
        assertEquals(7, MagnetLogic.toNextLevel(7, 0F));
        assertEquals(4, MagnetLogic.toNextLevel(7, 0.5F));
        assertEquals(1, MagnetLogic.toNextLevel(7, 1F));
        assertEquals(200, MagnetLogic.mb(10));
        assertEquals(Integer.MAX_VALUE, MagnetLogic.mb(Long.MAX_VALUE / 100));
    }

    @Test
    void redstone() {
        assertTrue(MagnetLogic.redstoneAllows(MagnetLogic.RS_IGNORE, false));
        assertTrue(MagnetLogic.redstoneAllows(MagnetLogic.RS_HIGH, true));
        assertFalse(MagnetLogic.redstoneAllows(MagnetLogic.RS_HIGH, false));
        assertTrue(MagnetLogic.redstoneAllows(MagnetLogic.RS_LOW, false));
    }
}
