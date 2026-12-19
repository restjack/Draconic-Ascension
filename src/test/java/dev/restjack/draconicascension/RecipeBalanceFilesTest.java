package dev.restjack.draconicascension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #567 recipe balance pass: each item's inputs fit its tier. Drake items need nothing from a boss (no Wyvern Core,
 * so no Nether Star, also not inside a DE part); Wyvern items have a Wyvern part; Chaotic upgrades use Large Chaos
 * Fragments; nothing takes the one-per-world Dragon Egg.
 */
class RecipeBalanceFilesTest {
    static final Path RECIPES = Path.of("src/main/resources/data/draconicascension/recipe");

    /** DE parts that hold a Wyvern Core (a Nether Star) or more. */
    static final List<String> NEEDS_STAR = List.of("draconicevolution:wyvern_core", "draconicevolution:energy_core",
            "draconicevolution:advanced_dislocator", "draconicevolution:wyvern_relay_crystal", "draconicevolution:awakened_core");

    static JsonObject recipe(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RECIPES.resolve(path))).getAsJsonObject();
    }

    /** Every input id of a shaped, shapeless or fusion recipe (the fusion catalyst too). */
    static List<String> inputs(JsonObject r) {
        List<String> out = new ArrayList<>();
        if (r.has("key")) for (var e : r.getAsJsonObject("key").entrySet()) out.add(e.getValue().getAsString());
        if (r.has("catalyst")) out.add(r.get("catalyst").getAsString());
        if (r.has("ingredients")) for (JsonElement e : r.getAsJsonArray("ingredients"))
            out.add(e.isJsonObject() && e.getAsJsonObject().has("ingredient") ? e.getAsJsonObject().get("ingredient").getAsString() : e.getAsString());
        return out;
    }

    /** How often a key letter's item is in a shaped pattern. */
    static int countInPattern(JsonObject r, String id) {
        int n = 0;
        JsonArray pattern = r.getAsJsonArray("pattern");
        for (var e : r.getAsJsonObject("key").entrySet())
            if (e.getValue().getAsString().equals(id))
                for (JsonElement row : pattern) n += row.getAsString().chars().filter(c -> c == e.getKey().charAt(0)).count();
        return n;
    }

    static long count(List<String> list, String id) {
        return list.stream().filter(id::equals).count();
    }

    @Test
    void drakeItemsNeedNoNetherStar() throws IOException {
        for (String p : List.of("gadgets/drake_compact_energy_core.json", "tablet/drake_dislocator_tablet.json",
                "pedestal/drake_dislocator_pedestal.json", "crystal_catalyst.json", "crystal_quarry/drake_quarry_controller.json",
                "repair_station/drake_repair_station.json", "enchanter/drake_enchanter.json", "disenchanter/drake_disenchanter.json",
                "shield_gauntlet/drake_shield_gauntlet.json")) { // #602
            List<String> in = inputs(recipe(p));
            for (String star : NEEDS_STAR) assertFalse(in.contains(star), p + " takes " + star);
        }
        assertTrue(inputs(recipe("gadgets/drake_compact_energy_core.json")).contains("draconicevolution:wyvern_energy_core"));
        for (String p : List.of("tablet/drake_dislocator_tablet.json", "pedestal/drake_dislocator_pedestal.json"))
            assertTrue(inputs(recipe(p)).contains("draconicevolution:dislocator"), p + ": the plain Dislocator");
        JsonObject monitor = recipe("crystal_catalyst.json");
        assertEquals(1, countInPattern(monitor, "draconicevolution:draconium_core"), "Network Monitor: one Draconium Core");
        assertEquals(1, countInPattern(monitor, "draconicevolution:basic_relay_crystal"), "Network Monitor: a Drake relay crystal");
    }

    @Test
    void drakeQuarryControllerComesAfterDrakeGear() throws IOException {
        List<String> in = inputs(recipe("crystal_quarry/drake_quarry_controller.json"));
        assertTrue(in.contains("draconicascension:drake_pickaxe"), "a Drake Pickaxe");
        assertTrue(in.contains("draconicevolution:wyvern_energy_core"), "a Wyvern Energy Controller");
        assertFalse(in.contains("minecraft:diamond_pickaxe"));
    }

    /** #567 owner go "Add backup recipe": with drakeGear off a Diamond Pickaxe and one more Draconium Core take the Drake Pickaxe's place. */
    @Test
    void drakeQuarryControllerHasAFallbackWithoutDrakeGear() throws IOException {
        JsonObject main = recipe("crystal_quarry/drake_quarry_controller.json");
        JsonObject backup = recipe("crystal_quarry/drake_quarry_controller_without_drake_gear.json");
        JsonObject onlyOn = null, onlyOff = null;
        for (JsonElement c : main.getAsJsonArray("neoforge:conditions"))
            if (c.getAsJsonObject().toString().contains("\"drakeGear\"")) onlyOn = c.getAsJsonObject();
        for (JsonElement c : backup.getAsJsonArray("neoforge:conditions"))
            if (c.getAsJsonObject().toString().contains("\"drakeGear\"")) onlyOff = c.getAsJsonObject();
        assertNotNull(onlyOn, "main recipe: drakeGear condition");
        assertEquals("draconicascension:config", onlyOn.get("type").getAsString(), "main recipe loads only with drakeGear on");
        assertNotNull(onlyOff, "fallback: drakeGear condition");
        assertEquals("neoforge:not", onlyOff.get("type").getAsString(), "fallback loads only with drakeGear off");
        assertEquals(onlyOn, onlyOff.getAsJsonObject("value"), "the fallback negates exactly the main recipe's condition");
        for (JsonObject r : List.of(main, backup)) {
            assertTrue(r.toString().contains("\"crystalQuarry\""), "both behind crystalQuarry");
            assertEquals(main.get("result"), r.get("result"));
        }
        List<String> in = inputs(backup);
        assertFalse(in.contains("draconicascension:drake_pickaxe"), "fallback: no Drake item");
        assertEquals(1, countInPattern(backup, "minecraft:diamond_pickaxe"));
        assertEquals(countInPattern(main, "draconicevolution:draconium_core") + 1, countInPattern(backup, "draconicevolution:draconium_core"),
                "fallback: one more Draconium Core");
        assertEquals(1, countInPattern(backup, "draconicevolution:wyvern_energy_core"));
        for (String star : NEEDS_STAR) assertFalse(in.contains(star), "fallback takes " + star);
    }

    @Test
    void wyvernWeaveNeedsNoStarButTheKitDoes() throws IOException {
        for (String n : List.of("relay", "io", "tap")) {
            JsonObject r = recipe("crystal_weave/wyvern_weave_" + n + ".json");
            List<String> in = inputs(r);
            assertFalse(in.contains("draconicevolution:wyvern_core"), n + ": no Wyvern Core");
            assertTrue(in.contains("draconicevolution:wyvern_relay_crystal") && in.contains("draconicevolution:draconium_core"), n);
            assertEquals(4000000, r.get("totalEnergy").getAsInt(), n);
        }
        assertEquals("draconicevolution:wyvern_core", recipe("crystal_weave/wyvern_weave_kit.json").get("catalyst").getAsString(), "the Kit keeps its Wyvern Core");
    }

    @Test
    void fieldCrystalsFitTheirTier() throws IOException {
        assertEquals(8000000, recipe("field_crystal/wyvern_field_crystal.json").get("totalEnergy").getAsInt());
        JsonObject draconic = recipe("field_crystal/draconic_field_crystal.json");
        assertEquals(2, count(inputs(draconic), "draconicevolution:awakened_draconium_ingot"), "Draconic: 2 Awakened Ingots");
        assertEquals(32000000, draconic.get("totalEnergy").getAsInt());
        assertEquals(512000000, recipe("field_crystal/chaotic_field_crystal.json").get("totalEnergy").getAsInt());
    }

    @Test
    void wyvernSoulboundHasAWyvernCore() throws IOException {
        JsonObject r = recipe("modules/item_wyvern_soulbound.json");
        assertEquals(1, countInPattern(r, "draconicevolution:wyvern_core"));
        assertEquals(1, countInPattern(r, "draconicevolution:draconium_core"));
    }

    @Test
    void noDragonEggAndChaoticUpgradesUseLargeFragments() throws IOException {
        List<String> kit = inputs(recipe("injector_kit/chaotic_injector_kit.json"));
        assertFalse(kit.contains("minecraft:dragon_egg"), "no Dragon Egg (one per world)");
        assertTrue(kit.contains("draconicevolution:dragon_heart"));
        try (var files = Files.walk(RECIPES)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList())
                assertFalse(Files.readString(p).contains("\"minecraft:dragon_egg\""), p + " takes a Dragon Egg");
        }
        for (String p : List.of("crystal_weave/chaotic_weave_relay.json", "crystal_weave/chaotic_weave_io.json", "crystal_weave/chaotic_weave_tap.json",
                "crystal_weave/chaotic_weave_kit.json", "rift_tank/chaotic_rift_tank.json", "elevator/chaotic_elevator_crystal.json",
                "launch_pad/chaotic_launch_pad.json", "sensor/chaotic_sensor.json")) {
            List<String> in = inputs(recipe(p));
            assertEquals(0, count(in, "draconicevolution:medium_chaos_frag"), p);
            assertEquals(2, count(in, "draconicevolution:large_chaos_frag"), p);
        }
    }
}
