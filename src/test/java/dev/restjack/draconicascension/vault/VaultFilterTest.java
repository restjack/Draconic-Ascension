package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Run 2f: the Allow / Block filter with items, tags and mods (it replaced the insert whitelist). */
class VaultFilterTest {
    private static final List<String> ORE_TAGS = List.of("c:ores", "c:ores/iron", "minecraft:iron_ores");

    @Test
    void emptyLetsEverythingInEitherWay() {
        assertTrue(VaultFilter.EMPTY.allows("minecraft:stone", "minecraft", List.of()));
        assertTrue(VaultFilter.EMPTY.withBlock(true).allows("minecraft:stone", "minecraft", List.of()));
    }

    @Test
    void allowAndBlockByItem() {
        VaultFilter allow = VaultFilter.EMPTY.withItem(0, "minecraft:cobblestone");
        assertTrue(allow.allows("minecraft:cobblestone", "minecraft", List.of()));
        assertFalse(allow.allows("minecraft:stone", "minecraft", List.of()));
        VaultFilter block = allow.withBlock(true);
        assertFalse(block.allows("minecraft:cobblestone", "minecraft", List.of()));
        assertTrue(block.allows("minecraft:stone", "minecraft", List.of()));
    }

    @Test
    void tagsAndMods() {
        VaultFilter f = VaultFilter.EMPTY.withChip("#c:ores").withChip("@mekanism");
        assertTrue(f.usesTags());
        assertTrue(f.allows("minecraft:iron_ore", "minecraft", ORE_TAGS), "by tag");
        assertTrue(f.allows("mekanism:steel_casing", "mekanism", List.of()), "by mod");
        assertFalse(f.allows("minecraft:stone", "minecraft", List.of("c:stones")));
        VaultFilter b = f.withBlock(true);
        assertFalse(b.allows("minecraft:iron_ore", "minecraft", ORE_TAGS));
        assertTrue(b.allows("minecraft:stone", "minecraft", List.of()));
        assertFalse(VaultFilter.EMPTY.withChip("@minecraft").usesTags());
    }

    @Test
    void chipParsing() {
        assertEquals("#c:ores", VaultFilter.chip("#c:ores"));
        assertEquals("#c:ores", VaultFilter.chip("  #C:Ores "));
        assertEquals("#c:ores", VaultFilter.chip("#ores"), "no namespace: c:");
        assertEquals("#minecraft:swords", VaultFilter.chip("#minecraft:swords"));
        assertEquals("#c:ores/iron", VaultFilter.chip("#c:ores/iron"));
        assertEquals("@mekanism", VaultFilter.chip("@Mekanism"));
        assertNull(VaultFilter.chip("ores"), "needs # or @");
        assertNull(VaultFilter.chip("#"));
        assertNull(VaultFilter.chip("@"));
        assertNull(VaultFilter.chip("@mod:x"), "a mod has no path");
        assertNull(VaultFilter.chip("#c:has space"));
        assertNull(VaultFilter.chip("#:x"));
        assertNull(VaultFilter.chip(null));
        assertNull(VaultFilter.chip("#c:" + "x".repeat(70)), "too long");
    }

    @Test
    void limitsAndDuplicates() {
        VaultFilter f = VaultFilter.EMPTY;
        for (int i = 0; i < 30; i++) f = f.withItem(99, "minecraft:item_" + i);
        assertEquals(VaultFilter.ITEMS, f.items.size());
        assertSame(f, f.withItem(99, "minecraft:more"), "full: unchanged");
        assertSame(f, f.withItem(0, "minecraft:item_3"), "already listed: unchanged");
        VaultFilter g = f.withItem(0, "minecraft:new");
        assertEquals("minecraft:new", g.items.get(0), "a full box is replaced");
        assertEquals(VaultFilter.ITEMS - 1, f.withoutItem(0).items.size());
        assertSame(f, f.withoutItem(40));
        VaultFilter c = VaultFilter.EMPTY;
        for (int i = 0; i < 12; i++) c = c.withChip("@mod" + i);
        assertEquals(VaultFilter.CHIPS, c.chips.size());
        assertSame(c, c.withChip("@mod0"));
        assertEquals("@mod1", c.withoutChip(0).chips.get(0));
        assertSame(VaultFilter.EMPTY, VaultFilter.EMPTY.withChip("not a chip"));
    }

    @Test
    void constructorCleans() {
        List<String> items = new ArrayList<>(List.of("a:b", "a:b", "", "c:d"));
        items.add(null);
        VaultFilter f = new VaultFilter(true, items, List.of("#C:Ores", "bad", "#c:ores", "@x"));
        assertEquals(List.of("a:b", "c:d"), f.items);
        assertEquals(List.of("#c:ores", "@x"), f.chips);
        assertTrue(f.block);
        assertEquals(f, new VaultFilter(true, List.of("a:b", "c:d"), List.of("#c:ores", "@x")));
    }

    @Test
    void oldWhitelistBecomesAnAllowList() {
        VaultFilter f = VaultFilter.fromWhitelist(List.of("minecraft:cobblestone", "minecraft:diamond"));
        assertFalse(f.block);
        assertTrue(f.allows("minecraft:diamond", "minecraft", List.of()));
        assertFalse(f.allows("minecraft:dirt", "minecraft", List.of()));
        assertTrue(VaultFilter.fromWhitelist(List.of()).isEmpty());
    }
}
