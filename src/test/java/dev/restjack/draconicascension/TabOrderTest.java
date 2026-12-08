package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** #137: every shown item has a creative tab group, and the tab is grouped and in tier order. */
class TabOrderTest {
    private static List<String> items() throws Exception {
        Path dir = Path.of(TabOrderTest.class.getClassLoader().getResource("assets/draconicascension/items").toURI());
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        }
    }

    @Test
    void everyShownItemHasAGroup() throws Exception {
        List<String> items = items();
        assertFalse(items.isEmpty());
        for (String item : items) {
            if (Migrations.hidden(item)) continue;
            assertNotNull(TabOrder.group(item), item + " is in no creative tab group: add its family to TabOrder.FAMILIES");
        }
    }

    @Test
    void groupsComeInOrder() throws Exception {
        List<String> shown = items().stream().filter(p -> !Migrations.hidden(p)).toList();
        List<String> sorted = TabOrder.sort(shown);
        assertEquals(shown.size(), sorted.size());
        for (int i = 1; i < sorted.size(); i++)
            assertTrue(TabOrder.group(sorted.get(i - 1)).compareTo(TabOrder.group(sorted.get(i))) <= 0,
                    sorted.get(i - 1) + " before " + sorted.get(i));
        assertEquals("drake_rift_crystal", sorted.getFirst(), "power first, Drake first");
    }

    @Test
    void familiesGoInTierOrder() {
        List<String> in = List.of("creative_rift_crystal", "chaotic_rift_crystal", "wyvern_rift_crystal", "drake_rift_crystal",
                "draconic_rift_crystal", "drake_compact_energy_core", "rift_dimensional_upgrade");
        assertEquals(List.of("drake_rift_crystal", "wyvern_rift_crystal", "draconic_rift_crystal", "chaotic_rift_crystal",
                "creative_rift_crystal", "rift_dimensional_upgrade", "drake_compact_energy_core"), TabOrder.sort(in));
        assertEquals(List.of("item_drake_looting", "item_wyvern_looting", "item_chaotic_looting"),
                TabOrder.sort(List.of("item_chaotic_looting", "item_drake_looting", "item_wyvern_looting")));
    }

    @Test
    void decorativeGoesTierByTier() {
        List<String> in = List.of("wyvern_crystal_wall", "polished_wyvern_stone", "drake_trophy_pedestal", "drake_stone_bricks",
                "polished_drake_stone", "rainbow_crystal_light", "chiseled_chaotic_stone");
        assertEquals(List.of("drake_stone_bricks", "polished_drake_stone", "drake_trophy_pedestal", "polished_wyvern_stone",
                "wyvern_crystal_wall", "chiseled_chaotic_stone", "rainbow_crystal_light"), TabOrder.sort(in),
                "same tier and family keep their given order");
    }

    @Test
    void tierAndGroupOfOddIds() {
        assertEquals(0, TabOrder.tier("polished_drake_stone_slab"));
        assertEquals(3, TabOrder.tier("chiseled_chaotic_stone"));
        assertEquals(1, TabOrder.tier("item_wyvern_soulbound"));
        assertEquals(-1, TabOrder.tier("void_card"));
        assertEquals(5, TabOrder.tier("rainbow_crystal_light"));
        assertEquals(TabOrder.Group.MACHINES, TabOrder.group("fusion_conductor"));
        assertEquals(TabOrder.Group.GEAR, TabOrder.group("drake_chestpiece"));
        assertEquals(TabOrder.Group.TRAVEL, TabOrder.group("chaotic_dislocator_tablet"));
        assertEquals(TabOrder.Group.STORAGE, TabOrder.group("drake_rift_tablet"));
        assertNull(TabOrder.group("drake_inverted_crystal_light"), "hidden old id");
    }
}
