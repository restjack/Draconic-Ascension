package dev.restjack.draconicascension.drakegear;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Every Drake piece has its name, models, textures, recipes and guide entries (a missing file only shows in game). */
class DrakeGearFilesTest {
    private static final String[] PIECES = {"pickaxe", "sword", "bow", "chestpiece"};

    private static String read(String path) throws Exception {
        try (InputStream in = DrakeGearFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void exists(String path) throws Exception {
        try (InputStream in = DrakeGearFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
        }
    }

    @Test
    void everyPieceIsComplete() throws Exception {
        String lang = read("assets/draconicascension/lang/en_us.json");
        String guide = read("assets/draconicevolution/guides/draconicevolution/guide/equipment/drake_gear.md");
        String patchouli = read("assets/draconicevolution/patchouli_books/guide/en_us/entries/equipment/drake_gear.json");
        for (String p : PIECES) {
            String id = "drake_" + p;
            assertTrue(lang.contains("\"item.draconicascension." + id + "\""), "lang " + id);
            String item = read("assets/draconicascension/items/" + id + ".json");
            assertTrue(item.contains("\"minecraft:model\"") && item.contains("\"draconicascension:item/" + id + "\""), "flat item model of " + id);
            assertTrue(read("assets/draconicascension/models/item/" + id + ".json").contains("\"layer0\": \"draconicascension:item/" + id + "\""), "model texture of " + id);
            exists("assets/draconicascension/textures/item/" + id + ".png");
            assertTrue(read("data/draconicascension/recipe/drake_gear/" + id + ".json").contains("\"techLevel\": \"draconium\""), "recipe " + id);
            String up = read("data/draconicascension/recipe/drake_gear/wyvern_" + p + "_from_drake.json");
            assertTrue(up.contains("\"catalyst\": \"draconicascension:" + id + "\"") && up.contains("draconicevolution:wyvern_" + p), "upgrade " + id);
            assertTrue(guide.contains("draconicascension:" + id), "GuideME page lists " + id);
            assertTrue(patchouli.contains("draconicascension:" + id), "Patchouli page shows " + id);
        }
        // Draconic's worn-chestpiece model builds these paths (its own spelling "chestpeice")
        exists("assets/draconicevolution/textures/item/equipment/draconium_chestpeice.png");
        exists("assets/draconicevolution/textures/item/equipment/shader_fallback_draconium.png");
        assertTrue(lang.contains("\"tooltip.draconicascension.drake_gear\""));
    }
}
