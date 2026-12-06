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
            assertTrue(item.contains("draconicascension:drake_tool") && item.contains("\"family\": \"" + p + "\""), "3D model of " + id);
            exists("assets/draconicascension/models/item/" + id + ".json");
            exists("assets/draconicascension/models/item/gui/" + id + ".json");
            exists("assets/draconicascension/textures/item/" + id + ".png");
            // Draconic's renderer builds these paths (its own spelling "chestpeice")
            exists("assets/draconicevolution/textures/item/equipment/draconium_" + (p.equals("chestpiece") ? "chestpeice" : p) + ".png");
            assertTrue(read("data/draconicascension/recipe/drake_gear/" + id + ".json").contains("\"techLevel\": \"draconium\""), "recipe " + id);
            String up = read("data/draconicascension/recipe/drake_gear/wyvern_" + p + "_from_drake.json");
            assertTrue(up.contains("\"catalyst\": \"draconicascension:" + id + "\"") && up.contains("draconicevolution:wyvern_" + p), "upgrade " + id);
            assertTrue(guide.contains("draconicascension:" + id), "GuideME page lists " + id);
            assertTrue(patchouli.contains("draconicascension:" + id), "Patchouli page shows " + id);
        }
        exists("assets/draconicevolution/textures/item/equipment/shader_fallback_draconium.png");
        assertTrue(lang.contains("\"tooltip.draconicascension.drake_gear\""));
    }

    /** PNG width and height from the IHDR chunk. */
    private static int[] size(String path) throws Exception {
        try (InputStream in = DrakeGearFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            byte[] h = in.readNBytes(24);
            java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(h);
            return new int[]{b.getInt(16), b.getInt(20)};
        }
    }

    /** tools/make_drake_gear_art.py: 16x16 icons (and the bow's three drawing frames), 32x32 skins Draconic's models read. */
    @Test
    void artSizes() throws Exception {
        for (String p : PIECES) assertArrayEquals(new int[]{16, 16}, size("assets/draconicascension/textures/item/drake_" + p + ".png"), p);
        for (int i = 0; i < 3; i++)
            assertArrayEquals(new int[]{16, 16}, size("assets/draconicascension/textures/item/drake_bow_pulling_" + i + ".png"), "pulling " + i);
        for (String p : new String[]{"pickaxe", "sword", "bow", "chestpeice"})
            assertArrayEquals(new int[]{32, 32}, size("assets/draconicevolution/textures/item/equipment/draconium_" + p + ".png"), p);
        assertArrayEquals(new int[]{32, 32}, size("assets/draconicevolution/textures/item/equipment/shader_fallback_draconium.png"));
    }
}
