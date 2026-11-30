package dev.restjack.draconicascension.scythe;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Every scythe and Looting module has its name, models, textures, recipe and guide entries (a missing file only shows in game). */
class ScytheFilesTest {
    private static final String[] TECH = {"draconium", "wyvern", "draconic", "chaotic"};
    private static final String[] CATALYST = {"minecraft:netherite_hoe", "draconicascension:drake_scythe",
            "draconicascension:wyvern_scythe", "draconicascension:draconic_scythe"};

    private static String read(String path) throws Exception {
        try (InputStream in = ScytheFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void exists(String path) throws Exception {
        try (InputStream in = ScytheFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
        }
    }

    @Test
    void everyTierIsComplete() throws Exception {
        String lang = read("assets/draconicascension/lang/en_us.json");
        String guide = read("assets/draconicevolution/guides/draconicevolution/guide/equipment/scythe.md");
        String patchouli = read("assets/draconicevolution/patchouli_books/guide/en_us/entries/equipment/scythe.json");
        String meleeTag = read("data/minecraft/tags/item/enchantable/melee_weapon.json");
        for (int t = 0; t < 4; t++) {
            String tier = ScytheMath.TIERS[t];
            String id = tier + "_scythe";
            assertTrue(lang.contains("\"item.draconicascension." + id + "\""), "lang " + id);
            String item = read("assets/draconicascension/items/" + id + ".json");
            assertTrue(item.contains("\"minecraft:model\"") && item.contains("\"draconicascension:item/" + id + "\""), "flat item model of " + id);
            assertTrue(read("assets/draconicascension/models/item/" + id + ".json").contains("\"layer0\": \"draconicascension:item/" + id + "\""), "model texture of " + id);
            exists("assets/draconicascension/textures/item/" + id + ".png");
            String recipe = read("data/draconicascension/recipe/scythe/" + id + ".json");
            assertTrue(recipe.contains("\"techLevel\": \"" + TECH[t] + "\""), "recipe tier " + id);
            assertTrue(recipe.contains("\"catalyst\": \"" + CATALYST[t] + "\""), "recipe catalyst " + id);
            assertTrue(guide.contains("draconicascension:" + id), "GuideME page lists " + id);
            assertTrue(patchouli.contains("draconicascension:" + id), "Patchouli page shows " + id);
            assertTrue(meleeTag.contains("draconicascension:" + id), "enchantable " + id);

            String mod = "item_" + tier + "_looting";
            assertTrue(lang.contains("\"item.draconicascension." + mod + "\""), "lang " + mod);
            assertTrue(read("assets/draconicascension/items/" + mod + ".json").contains("draconicascension:item/" + mod), "item model " + mod);
            assertTrue(read("assets/draconicascension/models/item/" + mod + ".json").contains("\"draconicascension:module/" + tier + "_looting\""), "module sprite in model " + mod);
            exists("assets/draconicascension/textures/module/" + tier + "_looting.png"); // also the grid's sprite (module atlas)
            assertTrue(read("data/draconicascension/recipe/modules/" + mod + ".json").contains("\"id\": \"draconicascension:" + mod + "\""), "recipe " + mod);
            assertTrue(guide.contains("draconicascension:" + mod), "GuideME page lists " + mod);
            assertTrue(patchouli.contains("draconicascension:modules/" + mod), "Patchouli page shows " + mod);
        }
        for (String key : new String[]{"module_type.draconicevolution.looting.name", "item_prop.draconicevolution.scythe_radius",
                "item_prop.draconicevolution.scythe_radius.info", "tooltip.draconicascension.scythe", "tooltip.draconicascension.scythe.looting",
                "tooltip.draconicascension.scythe.spares", "tooltip.draconicascension.looting_module"}) {
            assertTrue(lang.contains("\"" + key + "\""), "lang " + key);
        }
    }
}
