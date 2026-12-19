package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * FTB Quests parses ids as signed longs: an id starting 8-F is thrown away and replaced on load,
 * which orphans its lang keys and dependency links (happened in 1.0.0: "Unnamed" chapter, lost locks).
 * Both chapters are checked together: the Draconic Ascension chapter depends on Draconic Evolution quests by id,
 * so ids must be unique across both and every dependency or quest link must resolve in either one.
 */
class QuestFilesTest {
    private static final String ROOT = "draconicascension/install/config/ftbquests/quests/";
    private static final List<String> CHAPTERS = List.of("draconic_evolution", "draconic_ascension");
    private static final Pattern ID = Pattern.compile("\"id\": \"([0-9A-F]{16})\"");
    private static final Pattern HEX = Pattern.compile("\"([0-9A-F]{16})\"");

    private static String read(String path) throws Exception {
        try (InputStream in = QuestFilesTest.class.getClassLoader().getResourceAsStream(ROOT + path)) {
            assertNotNull(in, path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String chapter(String name) throws Exception {
        return read("chapters/" + name + ".json5");
    }

    private static String lang(String name) throws Exception {
        return read("lang/en_us/chapters/" + name + ".json5");
    }

    /** Every 16-hex id in every chapter: in FTB's range and unique across all chapters. */
    private static Set<String> allIds() throws Exception {
        Set<String> ids = new HashSet<>();
        for (String name : CHAPTERS) {
            Matcher m = ID.matcher(chapter(name));
            while (m.find()) {
                assertTrue(m.group(1).charAt(0) <= '7', name + ": id out of FTB's range: " + m.group(1));
                assertTrue(ids.add(m.group(1)), name + ": duplicate id " + m.group(1));
            }
        }
        return ids;
    }

    @Test
    void idsValidAndLinked() throws Exception {
        Set<String> ids = allIds();
        for (String name : CHAPTERS) {
            String chapter = chapter(name);
            Matcher deps = Pattern.compile("\"dependencies\": \\[([^\\]]*)\\]").matcher(chapter);
            while (deps.find()) {
                Matcher d = HEX.matcher(deps.group(1));
                while (d.find()) assertTrue(ids.contains(d.group(1)), name + ": dependency on unknown quest " + d.group(1));
            }
            Matcher links = Pattern.compile("\"linked_quest\": \"([0-9A-F]{16})\"").matcher(chapter);
            while (links.find()) assertTrue(ids.contains(links.group(1)), name + ": link to unknown quest " + links.group(1));
            Matcher keys = Pattern.compile("\"(?:chapter|quest|task)\\.([0-9A-F]{16})\\.").matcher(lang(name));
            while (keys.find()) assertTrue(ids.contains(keys.group(1)), name + ": lang key for unknown object " + keys.group(1));
        }
    }

    @Test
    void ascensionLinksIntoEvolution() throws Exception {
        Set<String> evolution = new HashSet<>();
        Matcher m = ID.matcher(chapter("draconic_evolution"));
        while (m.find()) evolution.add(m.group(1));
        // Draconium Core, Wyvern Core, Draconic Core, Chaotic Core: each opens one tier of the Ascension chapter.
        String ascension = chapter("draconic_ascension");
        for (String core : List.of("218404B4364562E6", "5F88B5161BE2C7DB", "5ABDB85614F525C6", "234C0BC014B93374")) {
            assertTrue(evolution.contains(core), "Evolution chapter lost core quest " + core);
            assertTrue(ascension.contains("\"" + core + "\""), "Ascension chapter does not depend on core quest " + core);
        }
    }

    /**
     * Job 15: a quest for a feature whose switch is off by default is "invisible" (FTB Quests' quest flag), and the
     * flag goes in the commit that switches the feature on. No other quest is invisible.
     */
    @Test
    void offFeatureQuestsAreInvisible() throws Exception {
        java.util.Map<String, String> feature = new java.util.HashMap<>(java.util.Map.of(
                "draconicascension:wyvern_injector_kit", "injectorKits",
                "draconicascension:draconic_injector_kit", "injectorKits",
                "draconicascension:chaotic_injector_kit", "injectorKits",
                "draconicascension:item_wyvern_soulbound", "soulbound",
                "mysticalagriculture:chaos_seeds", "chaosCrop",
                "draconicascension:chaos_feeder", "chaosCrop",
                "draconicascension:chaos_summoning_crystal", "guardianRespawn"));
        // Job 16: the 1.7 features, one quest per tier
        for (String tier : List.of("drake", "wyvern", "draconic", "chaotic")) {
            feature.put("draconicascension:" + tier + "_compact_generator", "compactGenerator");
            feature.put("draconicascension:" + tier + "_dislocator_pedestal", "pedestal");
            feature.put("draconicascension:" + tier + "_dislocator_tablet", "tablet");
            feature.put("draconicascension:" + tier + "_scythe", "scythe");
            feature.put("draconicascension:item_" + tier + "_looting", "looting"); // issue 8
            // job 19: the Vault and the Vault Tablet, one quest per tier
            feature.put("draconicascension:" + tier + "_rift_vault", "riftVault");
            feature.put("draconicascension:" + tier + "_rift_tablet", "riftVault");
            feature.put("draconicascension:" + tier + "_crystal_light", "decorative"); // issue #67
            feature.put("draconicascension:" + tier + "_sensor", "sensor"); // issue #9, invisible while the switch is off
            feature.put("draconicascension:" + tier + "_rift_tank", "riftTank"); // issue #183
            feature.put("draconicascension:" + tier + "_launch_pad", "launchPad"); // issue #357, invisible while the switch is off
            feature.put("draconicascension:" + tier + "_elevator_crystal", "elevator"); // issue #358, invisible while the switch is off
            feature.put("draconicascension:" + tier + "_chaos_lance", "chaosLance"); // issue #374, invisible while the switch is off
            feature.put("draconicascension:" + tier + "_laser_drill", "laserDrill"); // issue #375 part 5, invisible while the switch is off
            feature.put("draconicascension:" + tier + "_repair_station", "repairStation"); // issue #421 (#602: Drake too), invisible while the switch is off
            feature.put("draconicascension:" + tier + "_enchanter", "enchanter"); // issue #422 (#602: Drake too), invisible while the switch is off
            if (tier.equals("drake")) continue; // Draconic's own Celestial Manipulator and Mob Grinder are the Drake tier
            feature.put("draconicascension:" + tier + "_celestial_manipulator", "celestial");
            feature.put("draconicascension:" + tier + "_mob_grinder", "mobGrinder");
            feature.put("draconicascension:" + tier + "_soul_spawner", "soulSpawner"); // issue #16, invisible while the switch is off
        }
        feature.put("draconicascension:rainbow_crystal_light", "decorative"); // issue #67
        feature.put("draconicascension:spawner_speed_card", "soulSpawner"); // issue #313, invisible while the switch is off
        for (String gear : List.of("bow", "sword", "pickaxe", "chestpiece")) feature.put("draconicascension:drake_" + gear, "drakeGear");
        for (String item : List.of("rift_colour_key", "rift_terminal", "drake_stack_card", "wyvern_rift_vault_kit", "remote_range_card"))
            feature.put("draconicascension:" + item, "riftVault");
        for (String item : List.of("fluid_filter_card", "bucket_card")) feature.put("draconicascension:" + item, "riftTank"); // issue #183
        for (String item : List.of("drake_weave_io", "drake_weave_tap", "wyvern_weave_kit", "weave_design_card")) feature.put("draconicascension:" + item, "crystalWeave"); // issues #185, #320, #318
        feature.put("draconicascension:chaotic_rift_nexus", "riftNexus"); // issue #12
        // Tick-off quests whose icon is not their feature's item (issue #183: link two tanks, pair a tank with a Vault Tablet)
        java.util.Map<String, String> byQuest = java.util.Map.of(RIFT_TANK_LINK, "riftTank", RIFT_TANK_TABLET, "riftTank");
        int checked = 0;
        for (String name : CHAPTERS) {
            for (var q : JsonParser.parseString(chapter(name)).getAsJsonObject().getAsJsonArray("quests")) {
                JsonObject quest = q.getAsJsonObject();
                String icon = quest.has("icon") && quest.get("icon").isJsonObject() ? quest.getAsJsonObject("icon").get("id").getAsString() : "";
                boolean invisible = quest.has("invisible") && quest.get("invisible").getAsBoolean();
                String key = byQuest.getOrDefault(quest.get("id").getAsString(), feature.get(icon));
                if (key == null) {
                    assertFalse(invisible, name + ": quest " + quest.get("id").getAsString() + " is invisible but its feature isn't listed here");
                    continue;
                }
                Features.Feature f = Features.get(key);
                assertNotNull(f, key);
                assertEquals(!f.defaultOn(), invisible, name + ": quest for " + icon + " (" + key + ")");
                checked++;
            }
        }
        assertEquals(100, checked, "the feature-switch quests"); // #602: the Drake Repair Station and Enchanter
    }

    /**
     * Issue #375 part 5: one Laser Drill quest per tier, in a row under the Chaos Lances, each after the one before and
     * its tier's Rift Crystal (the Drake one after the Drake Pickaxe too, its fusion catalyst), each linking the guide page.
     */
    @Test
    void laserDrillQuests() throws Exception {
        JsonObject lang = JsonParser.parseString(lang("draconic_ascension")).getAsJsonObject();
        java.util.Map<String, JsonObject> byIcon = new java.util.HashMap<>();
        for (var q : JsonParser.parseString(chapter("draconic_ascension")).getAsJsonObject().getAsJsonArray("quests")) {
            JsonObject quest = q.getAsJsonObject();
            if (quest.has("icon")) byIcon.put(quest.getAsJsonObject("icon").get("id").getAsString(), quest);
        }
        String prev = "3BF87EF57C42FC18"; // the Drake Pickaxe
        List<String> crystals = List.of("37727E493B759EC9", "494EBDC380E5A70C", "76AFA3436AA2DDBD", "1745DDD4D7F93F83");
        List<String> tiers = List.of("drake", "wyvern", "draconic", "chaotic");
        for (int t = 0; t < tiers.size(); t++) {
            JsonObject quest = byIcon.get("draconicascension:" + tiers.get(t) + "_laser_drill");
            assertNotNull(quest, tiers.get(t) + " laser drill quest");
            JsonObject lance = byIcon.get("draconicascension:" + tiers.get(t) + "_chaos_lance");
            assertEquals(lance.get("x").getAsDouble(), quest.get("x").getAsDouble(), "in the Chaos Lance's column");
            assertTrue(quest.get("y").getAsDouble() > lance.get("y").getAsDouble(), "under the Chaos Lance");
            String deps = quest.getAsJsonArray("dependencies").toString();
            assertTrue(deps.contains(prev) && deps.contains(crystals.get(t)), tiers.get(t) + ": " + deps);
            String id = quest.get("id").getAsString();
            assertTrue(lang.getAsJsonArray("quest." + id + ".quest_desc").toString().contains("Guide page: &3Laser Drill&r"), id);
            prev = id;
        }
    }

    /** Issue #183: the Rift Tank quests' tick-off quests (link two tanks; pair a tank with a Vault Tablet). */
    private static final String RIFT_TANK_LINK = "780C551A383AA9DB", RIFT_TANK_TABLET = "32D45D7CD773CF34";

    /**
     * Issue #183: the Rift Tank quests sit next to the Vault quests, climb Drake to Chaotic, cover both cards and link
     * the guide page {@code machines/rift_tank.md}. The Vault Tablet quest is optional (FTB Quests' "optional" flag).
     */
    @Test
    void riftTankQuests() throws Exception {
        assertNotNull(QuestFilesTest.class.getClassLoader().getResource(
                "assets/draconicevolution/guides/draconicevolution/guide/machines/rift_tank.md"), "guide page machines/rift_tank.md");
        JsonObject lang = JsonParser.parseString(lang("draconic_ascension")).getAsJsonObject();
        java.util.Map<String, JsonObject> byItem = new java.util.HashMap<>(), byId = new java.util.HashMap<>();
        for (var q : JsonParser.parseString(chapter("draconic_ascension")).getAsJsonObject().getAsJsonArray("quests")) {
            JsonObject quest = q.getAsJsonObject();
            byId.put(quest.get("id").getAsString(), quest);
            for (var t : quest.getAsJsonArray("tasks"))
                if (t.getAsJsonObject().has("item")) byItem.put(t.getAsJsonObject().getAsJsonObject("item").get("id").getAsString(), quest);
        }
        List<String> items = List.of("drake_rift_tank", "wyvern_rift_tank", "draconic_rift_tank", "chaotic_rift_tank", "fluid_filter_card", "bucket_card");
        List<JsonObject> quests = new java.util.ArrayList<>();
        for (String item : items) quests.add(assertInstanceOf(JsonObject.class, byItem.get("draconicascension:" + item), "no quest asks for " + item));
        quests.add(byId.get(RIFT_TANK_LINK));
        quests.add(byId.get(RIFT_TANK_TABLET));
        for (JsonObject quest : quests) {
            assertNotNull(quest);
            String id = quest.get("id").getAsString();
            assertTrue(lang.has("quest." + id + ".quest_desc"), "no text for " + id);
            assertTrue(lang.getAsJsonArray("quest." + id + ".quest_desc").toString().contains("Guide page: &3Rift Tank&r"), id + " does not link the Rift Tank page");
        }
        // the tank's Drake quest sits in the Drake Vault's column, just below the Vault rows
        JsonObject drakeTank = quests.get(0), drakeVault = byItem.get("draconicascension:drake_rift_vault");
        assertEquals(drakeVault.get("x").getAsDouble(), drakeTank.get("x").getAsDouble());
        assertTrue(drakeTank.get("y").getAsDouble() > drakeVault.get("y").getAsDouble());
        assertTrue(byId.get(RIFT_TANK_TABLET).get("optional").getAsBoolean(), "the Vault Tablet quest is optional");
        assertTrue(byId.get(RIFT_TANK_TABLET).toString().contains("1B936545BB3B89FE"), "the Vault Tablet quest follows the Drake Vault Tablet quest");
        // every other quest stays required
        for (JsonObject quest : byId.values())
            if (quest != byId.get(RIFT_TANK_TABLET)) assertFalse(quest.has("optional"), quest.get("id").getAsString() + " is optional");
    }

    @Test
    void everyQuestHasText() throws Exception {
        for (String name : CHAPTERS) {
            JsonObject lang = JsonParser.parseString(lang(name)).getAsJsonObject();
            JsonArray quests = JsonParser.parseString(chapter(name)).getAsJsonObject().getAsJsonArray("quests");
            assertFalse(quests.isEmpty(), name + ": no quests");
            for (var q : quests) {
                String id = q.getAsJsonObject().get("id").getAsString();
                assertTrue(lang.has("quest." + id + ".title"), name + ": quest without a title " + id);
            }
        }
    }

    /** Job 16: every Draconic Ascension item a quest shows or asks for has an item model, so no quest shows a missing item. */
    @Test
    void questItemsExist() throws Exception {
        Pattern item = Pattern.compile("\"id\": \"draconicascension:([a-z0-9_/]+)\"");
        for (String name : CHAPTERS) {
            Matcher m = item.matcher(chapter(name));
            while (m.find()) assertNotNull(QuestFilesTest.class.getClassLoader().getResource("assets/draconicascension/items/" + m.group(1) + ".json"),
                    name + ": no item draconicascension:" + m.group(1));
        }
    }

    /** Job 16: no two quests or quest links sit on the same spot in a chapter (one would hide the other). */
    @Test
    void noTwoQuestsOnOneSpot() throws Exception {
        for (String name : CHAPTERS) {
            JsonObject chapter = JsonParser.parseString(chapter(name)).getAsJsonObject();
            Set<String> spots = new HashSet<>();
            for (String list : List.of("quests", "quest_links")) {
                if (!chapter.has(list)) continue;
                for (var q : chapter.getAsJsonArray(list)) {
                    JsonObject o = q.getAsJsonObject();
                    String spot = o.get("x").getAsDouble() + "," + o.get("y").getAsDouble();
                    assertTrue(spots.add(spot), name + ": two quests at " + spot + " (" + o.get("id").getAsString() + ")");
                }
            }
        }
    }
}
