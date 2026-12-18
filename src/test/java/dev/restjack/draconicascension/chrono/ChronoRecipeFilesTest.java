package dev.restjack.draconicascension.chrono;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** The Chrono Crystal recipes (#561): the Drake one needs a Dragon Heart, so it comes after the Ender Dragon; #567: harder upper tiers. */
class ChronoRecipeFilesTest {
    private static String read(String path) throws Exception {
        try (InputStream in = ChronoRecipeFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void drakeNeedsADragonHeart() throws Exception {
        String recipe = read("data/draconicascension/recipe/chrono_crystal/drake_chrono_crystal.json");
        assertTrue(recipe.contains("\"draconicevolution:dragon_heart\""), "Drake Chrono Crystal takes a Dragon Heart");
        String guide = read("assets/draconicevolution/guides/draconicevolution/guide/machines/chrono_crystal.md");
        assertTrue(guide.contains("Dragon Heart"), "the guide names the Dragon Heart");
    }

    @Test
    void draconicFusionUsesPlainDragonsBreath() throws Exception {
        // Dragon's Breath is a plain item (no potion data), so any bottle of it fits the fusion recipe.
        String recipe = read("data/draconicascension/recipe/chrono_crystal/draconic_chrono_crystal.json");
        assertTrue(recipe.contains("\"ingredient\": \"minecraft:dragon_breath\""), "plain Dragon's Breath");
        assertFalse(recipe.contains("potion"), "no potion data in the recipe");
    }

    /** #567: the Draconic and Chaotic crystals cost about what their tier's big blocks cost. */
    @Test
    void upperTiersAreHarder() throws Exception {
        String draconic = read("data/draconicascension/recipe/chrono_crystal/draconic_chrono_crystal.json");
        assertEquals(2, count(draconic, "\"draconicevolution:awakened_core\""), "Draconic: 2 Awakened Cores");
        assertTrue(draconic.contains("\"draconicevolution:draconic_energy_core\""), "Draconic: a Draconic Energy Core");
        assertEquals(2, count(draconic, "\"draconicevolution:awakened_draconium_ingot\""), "Draconic: 2 Awakened Ingots");
        assertTrue(draconic.contains("\"totalEnergy\": 128000000"), "Draconic: 128M OP");
        String chaotic = read("data/draconicascension/recipe/chrono_crystal/chaotic_chrono_crystal.json");
        assertEquals(2, count(chaotic, "\"draconicevolution:chaotic_core\""), "Chaotic: 2 Chaotic Cores");
        assertTrue(chaotic.contains("\"draconicevolution:chaotic_energy_core\"") && chaotic.contains("\"draconicevolution:chaos_shard\""),
                "Chaotic: a Chaotic Energy Core and a Chaos Shard");
        assertFalse(chaotic.contains("medium_chaos_frag"), "Chaotic: no Medium Fragments");
        assertTrue(chaotic.contains("\"totalEnergy\": 1000000000"), "Chaotic: 1,000M OP");
    }

    private static int count(String text, String part) {
        return text.split(java.util.regex.Pattern.quote(part), -1).length - 1;
    }
}
