package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * Every vault tier has its blockstate, item definition, loot table (copying the vault's key) and recipe; the guide
 * pages show every tier in both formats and the Patchouli fusion pages match the recipes; the recipes' OP and tech
 * level follow the decided table (the owner, 2026-12-03: in line with DA's other tier fusion recipes).
 */
class VaultFilesTest {
    private static final String R = "data/draconicascension/recipe/rift_vault/";
    /** Draconium Chest's own fusion for Drake, then the Draconic Tablet's per-tier OP. */
    static final long[] OP = {2_000_000, 8_000_000, 32_000_000, 128_000_000};
    static final String[] TECH = {"draconium", "wyvern", "draconic", "chaotic"};

    private static String read(String path) throws Exception {
        try (InputStream in = VaultFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static JsonObject json(String path) throws Exception {
        return JsonParser.parseString(read(path)).getAsJsonObject();
    }

    @Test
    void everyTierHasItsFiles() throws Exception {
        for (String t : VaultLogic.TIER_NAMES) {
            String id = t + "_rift_vault";
            JsonObject bs = json("assets/draconicascension/blockstates/" + id + ".json");
            assertEquals(12, bs.getAsJsonObject("variants").size(), id + ": a model per facing and type (single, left, right)");
            assertTrue(read("assets/draconicascension/items/" + id + ".json").contains("block/rift_vault/" + t), id + " item model");
            String loot = read("data/draconicascension/loot_table/blocks/" + id + ".json");
            assertTrue(loot.contains("\"draconicascension:rift_vault_data\"") && loot.contains("copy_components"), id + ": loot keeps the key");
            assertFalse(loot.contains("survives_explosion"), id + ": the vault (and so its key) always drops");
            assertTrue(read("data/minecraft/tags/block/mineable/pickaxe.json").contains("draconicascension:" + id), id + " pickaxe");
            json(R + id + ".json");
        }
        for (int t = 1; t < VaultLogic.TIERS; t++) {
            String kit = VaultLogic.TIER_NAMES[t] + "_rift_vault_kit";
            json("assets/draconicascension/items/" + kit + ".json");
            json(R + kit + ".json");
        }
        json("assets/draconicascension/items/rift_colour_key.json");
    }

    /**
     * The vault item draws through a special renderer whose base model gives the display transforms. Every hand and
     * place is spelled out (vanilla's chest values) so none falls back to "no transform" (a full block in front of the
     * camera in first person).
     */
    @Test
    void itemModelsCarryChestSizedTransforms() throws Exception {
        String[] contexts = {"gui", "ground", "head", "fixed", "thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand",
                "firstperson_lefthand"};
        for (String t : VaultLogic.TIER_NAMES) {
            JsonObject display = json("assets/draconicascension/models/block/rift_vault/" + t + ".json").getAsJsonObject("display");
            assertNotNull(display, t + " display");
            for (String c : contexts) {
                JsonObject d = display.getAsJsonObject(c);
                assertNotNull(d, t + " " + c);
                JsonArray scale = d.getAsJsonArray("scale");
                for (JsonElement e : scale) assertTrue(e.getAsDouble() <= (c.equals("head") ? 1 : 0.625), t + " " + c + " scale");
            }
            assertEquals(0.4, display.getAsJsonObject("firstperson_righthand").getAsJsonArray("scale").get(0).getAsDouble(), 1e-9,
                    t + ": first person like vanilla's chest");
        }
    }

    @Test
    void recipesFollowTheTable() throws Exception {
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            String n = VaultLogic.TIER_NAMES[t];
            JsonObject vault = json(R + n + "_rift_vault.json");
            assertEquals("draconicevolution:fusion_crafting", vault.get("type").getAsString());
            assertEquals(OP[t], vault.get("totalEnergy").getAsLong(), n + " vault OP");
            assertEquals(TECH[t], vault.get("techLevel").getAsString(), n + " vault tech");
            assertEquals(t == 0 ? "draconicevolution:draconium_chest" : "draconicascension:" + VaultLogic.TIER_NAMES[t - 1] + "_rift_vault",
                    vault.get("catalyst").getAsString(), n + " catalyst");
            assertEquals("draconicascension:" + n + "_rift_vault", vault.getAsJsonObject("result").get("id").getAsString());
            if (t == 0) continue;
            JsonObject kit = json(R + n + "_rift_vault_kit.json");
            assertEquals(OP[t], kit.get("totalEnergy").getAsLong(), n + " kit OP (same as the fusion upgrade)");
            assertEquals(TECH[t], kit.get("techLevel").getAsString(), n + " kit tech");
            // the kit costs what the fusion upgrade costs: the same ingredients, one core of them as its catalyst
            List<String> up = ingredients(vault), k = ingredients(kit);
            k.add(0, kit.get("catalyst").getAsString());
            assertEquals(up, k, n + " kit = the upgrade's ingredients");
        }
        assertTrue(OP[3] < 1_024_000_000L, "Chaotic is not the 1,024M of the big machines (the owner, 2026-12-03)");
    }

    @Test
    void sixteenColourKeys() throws Exception {
        for (int c = 0; c < VaultKey.COLOURS; c++) {
            JsonObject r = json(R + "rift_colour_key_" + VaultLogic.COLOUR_NAMES[c] + ".json");
            assertEquals("minecraft:crafting_shapeless", r.get("type").getAsString());
            JsonArray ings = r.getAsJsonArray("ingredients");
            assertEquals(2, ings.size());
            assertEquals("draconicevolution:draconium_ingot", ings.get(0).getAsString());
            assertEquals("minecraft:" + VaultLogic.COLOUR_NAMES[c] + "_dye", ings.get(1).getAsString());
            JsonObject res = r.getAsJsonObject("result");
            assertEquals(2, res.get("count").getAsInt(), "makes 2");
            int got = res.has("components") ? res.getAsJsonObject("components").get("draconicascension:rift_colour").getAsInt() : 0;
            assertEquals(c, got, VaultLogic.COLOUR_NAMES[c] + " (white is the plain item)");
        }
        String def = read("assets/draconicascension/items/rift_colour_key.json");
        for (int c = 1; c < VaultKey.COLOURS; c++) assertTrue(def.contains("\"when\": " + c + ","), "item model case " + c);
    }

    private static List<String> ingredients(JsonObject r) {
        List<String> l = new ArrayList<>();
        for (JsonElement e : r.getAsJsonArray("ingredients")) l.add(e.getAsJsonObject().get("ingredient").getAsString());
        return l;
    }

    @Test
    void guidesShowEveryTierAndFusionPagesMatch() throws Exception {
        String md = read("assets/draconicevolution/guides/draconicevolution/guide/machines/rift_vault.md");
        JsonArray pages = json("assets/draconicevolution/patchouli_books/guide/en_us/entries/machines/rift_vault.json").getAsJsonArray("pages");
        int fusion = 0;
        for (String t : VaultLogic.TIER_NAMES) {
            String id = "draconicascension:" + t + "_rift_vault";
            assertTrue(md.contains(id), "GuideME shows " + id);
            assertTrue(md.contains("<Recipe id=\"draconicascension:rift_vault/" + t + "_rift_vault\""), "GuideME recipe " + t);
        }
        for (JsonElement e : pages) {
            JsonObject p = e.getAsJsonObject();
            if (!p.get("type").getAsString().equals("draconicevolution:fusion")) continue;
            fusion++;
            String result = p.get("result").getAsString();
            JsonObject r = json(R + result.substring(result.indexOf(':') + 1) + ".json");
            assertEquals(r.get("catalyst").getAsString(), p.get("catalyst").getAsString(), result + " catalyst");
            List<String> got = new ArrayList<>();
            for (int i = 0; i < 12; i++) if (p.has("has_i" + i) && p.get("has_i" + i).getAsBoolean()) got.add(p.get("i" + i).getAsString());
            assertEquals(ingredients(r), got, result + " ingredients");
            String tier = r.get("techLevel").getAsString();
            String info = p.get("info").getAsString();
            assertTrue(info.startsWith(Character.toUpperCase(tier.charAt(0)) + tier.substring(1) + " injectors"), result + ": " + info);
            assertTrue(info.contains(String.format(Locale.ROOT, "%,dM OP", r.get("totalEnergy").getAsLong() / 1_000_000)), result + ": " + info);
        }
        assertEquals(9, fusion, "a fusion page per vault tier, the Draconic and Chaotic Stack cards and the Wyvern to Chaotic Rift Tablets");
        for (int i = 0; i < VaultLogic.TIERS; i++) {
            String slots = String.valueOf(VaultLogic.DEFAULT_SLOTS[i]);
            assertTrue(md.contains("| " + slots + " | " + VaultLogic.DEFAULT_CARD_SLOTS[i] + " |"), "GuideME table row " + VaultLogic.TIER_NAMES[i]);
            assertTrue(pages.toString().contains(slots), "Patchouli shows " + slots + " slots");
        }
    }

    /** Run 2g: every card has its item files and its recipe, behind the riftVault switch; stack cards chain up a tier. */
    @Test
    void cardFiles() throws Exception {
        for (VaultCards.Card c : VaultCards.ALL) {
            String n = c.itemName();
            assertTrue(read("assets/draconicascension/items/" + n + ".json").contains("item/" + n), n + " item model");
            json("assets/draconicascension/models/item/" + n + ".json");
            String r = read(R + n + ".json");
            assertTrue(r.contains("\"riftVault\"") && r.contains("draconicevolution"), n + ": behind the riftVault switch");
            assertNotNull(VaultFilesTest.class.getClassLoader().getResource("assets/draconicascension/textures/item/" + n + ".png"), n + " texture");
        }
        // Drake and Wyvern crafted, Draconic and Chaotic by fusion; each stack card is an ingredient of the next
        assertEquals("minecraft:crafting_shaped", json(R + "drake_stack_card.json").get("type").getAsString());
        assertTrue(read(R + "wyvern_stack_card.json").contains("draconicascension:drake_stack_card"));
        JsonObject dr = json(R + "draconic_stack_card.json"), ch = json(R + "chaotic_stack_card.json");
        assertEquals("draconicascension:wyvern_stack_card", dr.get("catalyst").getAsString());
        assertEquals("draconicascension:draconic_stack_card", ch.get("catalyst").getAsString());
        assertEquals(OP[2], dr.get("totalEnergy").getAsLong(), "same OP as the Draconic kit");
        assertEquals(OP[3], ch.get("totalEnergy").getAsLong(), "same OP as the Chaotic kit");
        assertTrue(read(R + "void_card.json").contains("minecraft:lava_bucket"));
        for (String t : VaultLogic.TIER_NAMES)
            assertNotNull(VaultFilesTest.class.getClassLoader().getResource("assets/draconicascension/textures/block/rift_vault/" + t + "_double.png"),
                    t + " double texture");
        for (String g : new String[]{"iso_double", "iso_double_edge", "icon_power_rift", "icon_power_cable"})
            assertNotNull(VaultFilesTest.class.getClassLoader().getResource("assets/draconicascension/textures/gui/rift_vault/" + g + ".png"), g);
    }
}
