package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * Job 15: every recipe that makes a feature's items carries that feature's switch, so a new recipe can't slip through
 * ungated, and docs/FEATURES.md and the guide pages agree with {@link Features}.
 */
class FeatureSwitchesTest {
    private static final Path DATA = Path.of("src/main/resources/data/draconicascension");
    private static final Path RECIPES = DATA.resolve("recipe");
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicevolution");
    private static final Path GUIDE = ASSETS.resolve("guides/draconicevolution/guide");
    private static final String CONDITION = "draconicascension:config";

    /** Recipe folder -> its switch (docs/jobs/15-plan.md). */
    private static final Map<String, List<String>> FOLDERS = Map.ofEntries(
            Map.entry("rift", List.of("rift")), Map.entry("rift_charging", List.of("riftCharging")),
            Map.entry("gadgets", List.of("gadgets")), Map.entry("field_crystal", List.of("fieldCrystal")),
            Map.entry("ward_crystal", List.of("wardCrystal")), Map.entry("machines", List.of("machines")),
            Map.entry("solar_crystal", List.of("solarCrystal")), Map.entry("compat", List.of("crusherOreRecipes")),
            Map.entry("injector_kit", List.of("injectorKits")), Map.entry("generator", List.of("compactGenerator")),
            Map.entry("chaos_crop", List.of("chaosCrop")), Map.entry("guardian", List.of("guardianRespawn")),
            Map.entry("celestial", List.of("celestial")), Map.entry("grinder", List.of("mobGrinder")),
            Map.entry("sensor", List.of("sensor")), Map.entry("pedestal", List.of("pedestal")),
            Map.entry("tablet", List.of("tablet")), Map.entry("drake_gear", List.of("drakeGear")),
            Map.entry("scythe", List.of("scythe")), Map.entry("rift_vault", List.of("riftVault")),
            Map.entry("deco", List.of("decorative")), Map.entry("crystal_weave", List.of("crystalWeave")),
            Map.entry("rift_tank", List.of("riftTank")), Map.entry("soul_spawner", List.of("soulSpawner")),
            Map.entry("rift_nexus", List.of("riftNexus")), // #12
            Map.entry("launch_pad", List.of("launchPad")), // #357
            Map.entry("elevator", List.of("elevator")), // #358
            Map.entry("chaos_lance", List.of("chaosLance")), // #374
            Map.entry("laser_drill", List.of("laserDrill")), // #375
            Map.entry("enchanter", List.of("enchanter")), // #422
            Map.entry("repair_station", List.of("repairStation")), // #421
            Map.entry("disenchanter", List.of("disenchanter")), // #499
            Map.entry("crystal_quarry", List.of("crystalQuarry")), // #511
            Map.entry("chrono_crystal", List.of("chronoCrystal")), // #512
            Map.entry("shield_gauntlet", List.of("shieldGauntlet")), // #500
            Map.entry("crystal_companion", List.of("crystalCompanion")), // #613
            // a recipe fix, not a feature (owner 2026-11-30)
            Map.entry("mysticalagriculture", List.of()));

    /** The guide pages (both formats) of the features that are off by default, and their keys; the first key is the page's own item. */
    private static final Map<String, List<String>> OFF_PAGES = Map.ofEntries(
            Map.entry("fusion_crafting/injector_kits", List.of("injectorKits")),
            Map.entry("equipment/soulbound", List.of("soulbound")),
            Map.entry("equipment/scythe", List.of("scythe", "looting")),
            Map.entry("energy_network/compact_generator", List.of("compactGenerator")),
            Map.entry("endgame/chaos_crop", List.of("chaosCrop")),
            Map.entry("endgame/guardian_respawn", List.of("guardianRespawn")),
            Map.entry("machines/celestial_tiers", List.of("celestial")),
            Map.entry("machines/mob_grinder_tiers", List.of("mobGrinder")),
            Map.entry("machines/draconic_sensor", List.of("sensor")),
            Map.entry("equipment/dislocator_pedestal", List.of("pedestal")),
            Map.entry("equipment/dislocator_tablet", List.of("tablet")),
            Map.entry("equipment/drake_gear", List.of("drakeGear")),
            Map.entry("machines/rift_vault", List.of("riftVault")),
            Map.entry("machines/decorative_blocks", List.of("decorative")),
            Map.entry("machines/crystal_weave", List.of("crystalWeave", "weaveBuiltIn", "weaveLogic")), // #669, #670: parts that are off on their own
            Map.entry("machines/rift_tank", List.of("riftTank")),
            Map.entry("machines/soul_spawner_tiers", List.of("soulSpawner")),
            Map.entry("endgame/rift_nexus", List.of("riftNexus")),
            Map.entry("machines/launch_pad", List.of("launchPad")),
            Map.entry("machines/elevator_crystal", List.of("elevator")),
            Map.entry("equipment/chaos_lance", List.of("chaosLance")),
            Map.entry("equipment/laser_drill", List.of("laserDrill", "laserRestore")), // #437: the Restore module has its own switch
            Map.entry("machines/draconic_enchanter", List.of("enchanter")),
            Map.entry("machines/repair_station", List.of("repairStation")),
            Map.entry("machines/disenchanter", List.of("disenchanter")),
            Map.entry("machines/crystal_quarry", List.of("crystalQuarry")),
            Map.entry("machines/chrono_crystal", List.of("chronoCrystal")),
            Map.entry("equipment/shield_gauntlet", List.of("shieldGauntlet")),
            Map.entry("equipment/crystal_companion", List.of("crystalCompanion"))); // #613

    /** The keys a recipe must carry, worked out from where it lives. Fails for a recipe no rule covers. */
    private static List<String> expectedKeys(String rel) {
        if (rel.equals("crystal_catalyst.json")) return List.of("machines");
        if (rel.equals("modular_reset.json")) return List.of(); // #612: the reset recipe is a plain feature with no switch
        if (rel.equals("modules/item_wyvern_soulbound.json")) return List.of("soulbound");
        // #567: the Drake Quarry Controller takes a Drake Pickaxe, so it also needs drakeGear; the fallback (drakeGear off) wraps it in neoforge:not
        if (rel.equals("crystal_quarry/drake_quarry_controller.json")) return List.of("crystalQuarry", "drakeGear");
        if (rel.matches("modules/item_[a-z]+_looting\\.json")) return List.of("looting", "scythe");
        if (rel.equals("laser_drill/modules/item_wyvern_laser_restore.json")) return List.of("laserDrill", "laserRestore"); // #437
        if (rel.equals("crystal_weave/weave_logic_card.json")) return List.of("crystalWeave", "weaveLogic"); // #670
        String folder = rel.contains("/") ? rel.substring(0, rel.indexOf('/')) : "";
        List<String> keys = FOLDERS.get(folder);
        assertNotNull(keys, "recipe in no feature: " + rel + " (add its folder to Features, the plan and this test)");
        return keys;
    }

    private record Recipe(String rel, JsonObject json, String text) {}

    private static List<Recipe> recipes() throws IOException {
        List<Recipe> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(RECIPES)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String text = Files.readString(p);
                out.add(new Recipe(RECIPES.relativize(p).toString().replace('\\', '/'), JsonParser.parseString(text).getAsJsonObject(), text));
            }
        }
        assertTrue(out.size() >= 86, "recipes not found");
        return out;
    }

    private static List<String> switchKeys(JsonObject recipe) {
        List<String> keys = new ArrayList<>();
        if (!recipe.has("neoforge:conditions")) return keys;
        for (JsonElement c : recipe.getAsJsonArray("neoforge:conditions")) {
            JsonObject o = c.getAsJsonObject();
            if (o.get("type").getAsString().equals(CONDITION)) keys.add(o.get("key").getAsString());
        }
        return keys;
    }

    @Test
    void tableIsAsDecided() {
        assertEquals(41, Features.ALL.size()); // #613: crystalCompanion, off; #669: weaveBuiltIn, off; #670: weaveLogic, off
        Set<String> on = new HashSet<>();
        for (Features.Feature f : Features.ALL) if (f.defaultOn()) on.add(f.key());
        assertEquals(Set.of("rift", "riftCharging", "gadgets", "fieldCrystal", "wardCrystal", "machines", "solarCrystal",
                "crusherOreRecipes", "injectorKits", "soulbound", "looting", "compactGenerator", "chaosCrop", "guardianRespawn", "celestial", "mobGrinder", "sensor", "pedestal", "tablet", "drakeGear", "scythe", "riftVault", "decorative", "riftTank",
                "crystalWeave", "soulSpawner", "riftNexus", "launchPad", "elevator", "chaosLance", "laserDrill", "enchanter",
                "repairStation", "disenchanter", "laserRestore", "shieldGauntlet", "crystalQuarry", "chronoCrystal"), on);
        assertTrue(Features.isKnown(Features.CRUSHER_ORE_RECIPES));
        for (Features.Feature f : Features.ALL) assertFalse(f.items().isBlank(), f.key() + " has no toml comment");
    }

    @Test
    void everyRecipeHasItsKeys() throws IOException {
        for (Recipe r : recipes()) {
            List<String> want = expectedKeys(r.rel());
            assertEquals(new HashSet<>(want), new HashSet<>(switchKeys(r.json())), r.rel() + ": wrong feature switches");
            // earlier conditions (mod_loaded, Draconic's own config) are kept alongside
            boolean other = false;
            for (JsonElement c : r.json().getAsJsonArray("neoforge:conditions"))
                other |= !c.getAsJsonObject().get("type").getAsString().equals(CONDITION);
            assertTrue(other, r.rel() + ": lost its other conditions");
        }
    }

    @Test
    void noUngatedDraconicAscensionResult() throws IOException {
        for (Recipe r : recipes())
            if (switchKeys(r.json()).isEmpty() && r.json().has("result"))
                assertFalse(r.json().get("result").toString().contains("draconicascension:"), r.rel() + " makes a DA item with no switch");
    }

    @Test
    void noTypoKeys() throws IOException {
        Pattern key = Pattern.compile("\"type\":\\s*\"draconicascension:config\",\\s*\"key\":\\s*\"([^\"]*)\"");
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/data"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                Matcher m = key.matcher(Files.readString(p));
                while (m.find()) assertTrue(Features.isKnown(m.group(1)), p + ": unknown switch " + m.group(1) + " (it would count as on)");
            }
        }
    }

    @Test
    void noUnusedKeys() throws IOException {
        Set<String> used = new HashSet<>();
        for (Recipe r : recipes()) used.addAll(switchKeys(r.json()));
        for (Features.Feature f : Features.ALL)
            assertTrue(used.contains(f.key()) != Features.NO_RECIPE.contains(f.key()), f.key() + (used.contains(f.key()) ? " is a no-recipe switch but gates a recipe" : " gates no recipe"));
    }

    @Test
    void featuresMdMatches() throws IOException {
        String md = Files.readString(Path.of("docs/FEATURES.md"));
        Matcher row = Pattern.compile("(?m)^\\| `([A-Za-z]+)` \\| [^|]+ \\| (on|off) \\| (\\d+) \\|").matcher(md);
        Map<String, Boolean> rows = new TreeMap<>();
        while (row.find()) assertNull(rows.put(row.group(1), row.group(2).equals("on")), "two rows for " + row.group(1));
        Map<String, Boolean> want = new TreeMap<>();
        for (Features.Feature f : Features.ALL) want.put(f.key(), f.defaultOn());
        assertEquals(want, rows, "docs/FEATURES.md rows don't match Features.java");
        for (int i = 1; i <= 11; i++) assertTrue(md.contains("\n" + i + ". **"), "definition of done point " + i + " missing");
    }

    @Test
    void offFeatureGuidePagesSayNotCraftable() throws IOException {
        Set<String> off = new LinkedHashSet<>();
        for (Features.Feature f : Features.ALL) if (!f.defaultOn()) off.add(f.key());
        Set<String> covered = new HashSet<>();
        for (var e : OFF_PAGES.entrySet()) {
            String md = Files.readString(GUIDE.resolve(e.getKey() + ".md"));
            // The "Not craftable yet" note is for a page whose own item is off (the first key). A part that is off on its own
            // (the scythe's Looting modules) only needs the line that names its switch.
            boolean mainOff = off.contains(e.getValue().get(0));
            assertEquals(mainOff, md.contains("**Not craftable yet on most servers.**"), e.getKey() + ".md note");
            for (String k : e.getValue()) {
                if (off.contains(k)) assertTrue(md.contains("`" + k + " = true`"), e.getKey() + " names " + k);
                covered.add(k);
            }
        }
        assertTrue(covered.containsAll(off), "an off feature has no guide page listed here: " + off);
    }

    @Test
    void everyGuideRecipeHasFallbackText() throws IOException {
        Pattern tag = Pattern.compile("<Recipe\\b[^>]*>");
        try (Stream<Path> files = Files.walk(GUIDE)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".md")).toList()) {
                Matcher m = tag.matcher(Files.readString(p));
                while (m.find()) assertTrue(m.group().contains("fallbackText=\""), p + ": " + m.group());
            }
        }
    }

    @Test
    void coreMonitorGuideUsesOurRecipe() throws IOException {
        assertTrue(Files.exists(RECIPES.resolve("machines/core_monitor.json")));
        assertTrue(Files.readString(GUIDE.resolve("energy_core/core_monitor.md")).contains("<Recipe id=\"draconicascension:machines/core_monitor\""));
    }

    @Test
    void guideRecipeIdsExist() throws IOException {
        // every draconicascension recipe a guide page shows must exist (the Core Monitor one pointed at Draconic's)
        Pattern id = Pattern.compile("<Recipe id=\"draconicascension:([^\"]+)\"");
        try (Stream<Path> files = Files.walk(GUIDE)) {
            for (Path p : files.filter(Files::isRegularFile).toList()) {
                Matcher m = id.matcher(Files.readString(p));
                while (m.find()) assertTrue(Files.exists(RECIPES.resolve(m.group(1) + ".json")), p + ": no recipe " + m.group(1));
            }
        }
    }
}
