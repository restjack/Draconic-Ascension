package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * Issue #13: the advancement tree in data/draconicascension/advancement. Every parent exists, every lang key exists,
 * every feature switch is a real one, and no advancement can lose its parent to a switch it doesn't share (a missing
 * parent makes Minecraft drop the child with an error).
 */
class AdvancementFilesTest {
    private static final Path DIR = Path.of("src/main/resources/data/draconicascension/advancement");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path TRIGGERS = Path.of("src/main/java/dev/restjack/draconicascension/advancement/DATriggers.java");
    private static final String NS = "draconicascension:";

    /**
     * The tree as decided (docs/jobs/issue-13-advancements.md, #444 tier path): advancement -> the switches it needs
     * (all of them). tablet and pedestal also need tablet or riftVault (a neoforge:or, not listed here).
     */
    private static final Map<String, Set<String>> REQUIRED = Map.ofEntries(
            Map.entry("root", Set.of()), Map.entry("tier_drake", Set.of()), Map.entry("tier_wyvern", Set.of()),
            Map.entry("tier_draconic", Set.of()), Map.entry("tier_chaotic", Set.of()),
            Map.entry("rift_crystal", Set.of("rift")), Map.entry("rift_charger", Set.of("rift", "riftCharging")),
            Map.entry("rift_vault", Set.of("riftVault")), Map.entry("chaotic_vault", Set.of("riftVault")),
            Map.entry("tablet", Set.of()), Map.entry("pedestal", Set.of("pedestal")),
            Map.entry("rift_tank", Set.of("riftTank")), Map.entry("gadget", Set.of("gadgets")),
            Map.entry("field_crystal", Set.of("fieldCrystal")), Map.entry("ward_crystal", Set.of("wardCrystal")),
            Map.entry("solar_crystal", Set.of("solarCrystal")), Map.entry("compact_generator", Set.of("compactGenerator")),
            Map.entry("sensor", Set.of("sensor")), Map.entry("machines", Set.of("machines")),
            Map.entry("drake_gear", Set.of("drakeGear")), Map.entry("scythe", Set.of("scythe")),
            Map.entry("looting", Set.of("scythe", "looting")),
            Map.entry("weave_relay", Set.of("crystalWeave")), Map.entry("weave_link", Set.of("crystalWeave")),
            Map.entry("laser_drill", Set.of("laserDrill")), Map.entry("chaos_lance", Set.of("chaosLance")),
            Map.entry("launch_pad", Set.of("launchPad")), Map.entry("elevator", Set.of("elevator")),
            Map.entry("injector_kit", Set.of("injectorKits")), Map.entry("soulbound", Set.of("soulbound")),
            Map.entry("celestial", Set.of("celestial")), Map.entry("mob_grinder", Set.of("mobGrinder")),
            Map.entry("enchanter", Set.of("enchanter")), Map.entry("repair_station", Set.of("repairStation")),
            Map.entry("soul_spawner", Set.of("soulSpawner")),
            Map.entry("guardian_respawned", Set.of("guardianRespawn")), Map.entry("chaos_crop_harvested", Set.of("chaosCrop")),
            Map.entry("chaotic_gear", Set.of()), Map.entry("rift_nexus", Set.of("riftNexus")),
            // #613 part 6: the Crystal Companion's branch, from tier_drake
            Map.entry("companion_first", Set.of("crystalCompanion")), Map.entry("companion_harvest", Set.of("crystalCompanion")),
            Map.entry("companion_regrown", Set.of("crystalCompanion")), Map.entry("companion_tier_wyvern", Set.of("crystalCompanion")),
            Map.entry("companion_tier_draconic", Set.of("crystalCompanion")), Map.entry("companion_tier_chaos", Set.of("crystalCompanion")),
            Map.entry("companion_last_stand", Set.of("crystalCompanion")));

    /** #613 part 6: the Crystal Companion's own small branch, counted apart from #444's tier path. */
    private static final String COMPANION = "companion_";
    private static final int COMPANION_MAX = 8;

    private static Map<String, JsonObject> files() throws IOException {
        Map<String, JsonObject> out = new TreeMap<>();
        try (Stream<Path> s = Files.walk(DIR)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String id = DIR.relativize(p).toString().replace('\\', '/').replaceAll("\\.json$", "");
                out.put(id, JsonParser.parseString(Files.readString(p)).getAsJsonObject());
            }
        }
        assertFalse(out.isEmpty(), "no advancements found");
        return out;
    }

    private static JsonArray conditions(JsonObject a) {
        return a.has("neoforge:conditions") ? a.getAsJsonArray("neoforge:conditions") : new JsonArray();
    }

    /** Switches named at the top level of the conditions: the advancement only loads with all of them on. */
    private static Set<String> requiredSwitches(JsonObject a) {
        Set<String> keys = new HashSet<>();
        for (JsonElement c : conditions(a)) {
            JsonObject o = c.getAsJsonObject();
            if (o.get("type").getAsString().equals("draconicascension:config")) keys.add(o.get("key").getAsString());
        }
        return keys;
    }

    /** Every switch named anywhere in the conditions, inside neoforge:or / and / not too. */
    private static void allSwitches(JsonElement e, Set<String> out) {
        if (e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) allSwitches(x, out);
        else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && o.get("type").getAsString().equals("draconicascension:config")) out.add(o.get("key").getAsString());
            for (var en : o.entrySet()) allSwitches(en.getValue(), out);
        }
    }

    private static Set<String> modsLoaded(JsonObject a) {
        Set<String> mods = new HashSet<>();
        for (JsonElement c : conditions(a)) {
            JsonObject o = c.getAsJsonObject();
            if (o.get("type").getAsString().equals("neoforge:mod_loaded")) mods.add(o.get("modid").getAsString());
        }
        return mods;
    }

    @Test
    void treeIsAsDecided() throws IOException {
        Map<String, JsonObject> files = files();
        assertEquals(REQUIRED.keySet(), files.keySet(), "advancement files differ from the decided tree");
        for (var e : files.entrySet()) assertEquals(REQUIRED.get(e.getKey()), requiredSwitches(e.getValue()), e.getKey() + ": switches");
    }

    @Test
    void everyParentExistsAndLeadsToTheRoot() throws IOException {
        Map<String, JsonObject> files = files();
        int roots = 0;
        for (var e : files.entrySet()) {
            Set<String> seen = new LinkedHashSet<>();
            String id = e.getKey();
            while (files.get(id).has("parent")) {
                assertTrue(seen.add(id), e.getKey() + ": parent loop " + seen);
                String parent = files.get(id).get("parent").getAsString();
                assertTrue(parent.startsWith(NS) && files.containsKey(parent.substring(NS.length())), id + ": parent " + parent + " not found");
                id = parent.substring(NS.length());
            }
            assertEquals("root", id, e.getKey() + " does not lead to the root");
            if (!files.get(e.getKey()).has("parent")) roots++;
        }
        assertEquals(1, roots, "exactly one root");
        assertTrue(files.get("root").getAsJsonObject("display").has("background"), "the root needs a background");
    }

    @Test
    void parentNeverHasASwitchTheChildLacks() throws IOException {
        // otherwise switching that feature off removes the parent and Minecraft drops the child with an error.
        // #444: the child repeats every condition of its parent (a neoforge:or too), not just the plain switches.
        Map<String, JsonObject> files = files();
        for (var e : files.entrySet()) {
            if (!e.getValue().has("parent")) continue;
            JsonObject parent = files.get(e.getValue().get("parent").getAsString().substring(NS.length()));
            assertTrue(requiredSwitches(e.getValue()).containsAll(requiredSwitches(parent)), e.getKey() + ": its parent has a switch it lacks");
            assertTrue(modsLoaded(e.getValue()).containsAll(modsLoaded(parent)), e.getKey() + ": its parent needs a mod it doesn't check");
            Set<JsonElement> mine = new HashSet<>();
            conditions(e.getValue()).forEach(mine::add);
            for (JsonElement c : conditions(parent)) assertTrue(mine.contains(c), e.getKey() + ": lacks its parent's condition " + c);
        }
    }

    /**
     * #444: a tier path of about 25-40, and most of it shows with the default switches. #613 part 6: the Crystal
     * Companion's branch is counted apart (at most {@link #COMPANION_MAX}), so the tier path keeps its size.
     */
    @Test
    void treeSize() throws IOException {
        Map<String, JsonObject> files = new TreeMap<>(files());
        long companion = files.keySet().stream().filter(k -> k.startsWith(COMPANION)).count();
        assertTrue(companion > 0 && companion <= COMPANION_MAX, companion + " Crystal Companion advancements; keep the branch small");
        files.keySet().removeIf(k -> k.startsWith(COMPANION));
        assertTrue(files.size() >= 25 && files.size() <= 40, files.size() + " advancements with every switch on; #444 asks for 25-40");
        int byDefault = 0;
        for (JsonObject a : files.values()) {
            boolean on = true;
            for (String k : requiredSwitches(a)) on &= Features.get(k).defaultOn();
            if (on) byDefault++;
        }
        assertTrue(byDefault >= 25, "only " + byDefault + " advancements load with the default switches");
    }

    /**
     * The smallest switch sets the advancement loads with: its plain switches, plus one switch of each top-level
     * neoforge:or (tablet loads with tablet or riftVault on, so its tablets must be craftable either way).
     */
    private static List<Set<String>> switchCases(JsonObject a) {
        List<Set<String>> cases = List.of(requiredSwitches(a));
        for (JsonElement c : conditions(a)) {
            JsonObject o = c.getAsJsonObject();
            if (!o.get("type").getAsString().equals("neoforge:or")) continue;
            List<Set<String>> next = new java.util.ArrayList<>();
            for (Set<String> s : cases)
                for (JsonElement v : o.getAsJsonArray("values")) {
                    Set<String> more = new HashSet<>(s);
                    more.add(v.getAsJsonObject().get("key").getAsString());
                    next.add(more);
                }
            cases = next;
        }
        return cases;
    }

    /** DA items a criterion names (inventory_changed items, placed_block blocks). */
    private static Set<String> daItems(JsonObject criterion) {
        Set<String> out = new HashSet<>();
        Matcher m = Pattern.compile("\"draconicascension:([a-z0-9_]+)\"").matcher(criterion.has("conditions") ? criterion.get("conditions").toString() : "");
        while (m.find()) out.add(m.group(1));
        return out;
    }

    /**
     * #444: every criterion can be met in survival. No criterion names a Creative item (Creative items get no
     * advancement; a hidden one could), and every criterion naming DA items lists at least one with a recipe that
     * loads whenever the advancement does (the recipe's switches are among the advancement's).
     */
    @Test
    void everyCriterionCanBeMetInSurvival() throws IOException {
        Path recipes = Path.of("src/main/resources/data/draconicascension/recipe");
        Map<String, Set<Set<String>>> made = new TreeMap<>(); // item -> the switch sets of the recipes making it
        try (Stream<Path> s = Files.walk(recipes)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject r = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                if (!r.has("result")) continue;
                JsonElement res = r.get("result");
                String id = res.isJsonPrimitive() ? res.getAsString() : res.getAsJsonObject().has("id") ? res.getAsJsonObject().get("id").getAsString() : "";
                if (id.startsWith(NS)) made.computeIfAbsent(id.substring(NS.length()), k -> new HashSet<>()).add(requiredSwitches(r));
            }
        }
        assertTrue(made.size() > 100, "recipe scan found only " + made.size() + " items");
        int checked = 0;
        for (var e : files().entrySet()) {
            JsonObject a = e.getValue();
            boolean hidden = a.getAsJsonObject("display").get("hidden").getAsBoolean();
            for (var c : a.getAsJsonObject("criteria").entrySet()) {
                Set<String> items = daItems(c.getValue().getAsJsonObject());
                for (String i : items) assertTrue(hidden || !i.startsWith("creative_"), e.getKey() + ": names the Creative item " + i + " and is not hidden");
                if (items.isEmpty()) continue;
                for (Set<String> on : switchCases(a)) {
                    boolean craftable = items.stream().anyMatch(i -> made.getOrDefault(i, Set.of()).stream().anyMatch(on::containsAll));
                    assertTrue(craftable, e.getKey() + "/" + c.getKey() + ": none of " + items + " has a recipe that loads with only " + on);
                }
                checked++;
            }
        }
        assertTrue(checked >= 25, "only " + checked + " criteria checked");
    }

    @Test
    void everySwitchIsAFeature() throws IOException {
        for (var e : files().entrySet()) {
            Set<String> keys = new HashSet<>();
            allSwitches(conditions(e.getValue()), keys);
            for (String k : keys) assertTrue(Features.isKnown(k), e.getKey() + ": unknown switch " + k + " (it would count as on)");
        }
    }

    @Test
    void everyLangKeyExists() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (var e : files().entrySet()) {
            JsonObject d = e.getValue().getAsJsonObject("display");
            assertNotNull(d, e.getKey() + " has no display");
            for (String part : new String[]{"title", "description"}) {
                String key = d.getAsJsonObject(part).get("translate").getAsString();
                assertEquals("advancement.draconicascension." + e.getKey() + "." + part, key, e.getKey() + ": " + part + " key name");
                assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), e.getKey() + ": missing lang key " + key);
            }
        }
    }

    @Test
    void itemsAndTriggersExist() throws IOException {
        String lang = Files.readString(LANG);
        String triggers = Files.readString(TRIGGERS);
        Pattern id = Pattern.compile("\"([a-z_]+):([a-z0-9_/]+)\"");
        for (var e : files().entrySet()) {
            JsonObject a = e.getValue();
            Set<String> mods = modsLoaded(a);
            assertTrue(mods.contains("draconicevolution"), e.getKey() + ": DA needs Draconic Evolution; check it like the recipes do");
            for (var c : a.getAsJsonObject("criteria").entrySet()) {
                String t = c.getValue().getAsJsonObject().get("trigger").getAsString();
                if (t.startsWith(NS))
                    assertTrue(triggers.contains("TRIGGERS.register(\"" + t.substring(NS.length()) + "\""), e.getKey() + ": no trigger " + t);
            }
            // every draconicascension item or block named in the icon or the criteria has a name, every other mod's is checked
            String body = a.getAsJsonObject("display").get("icon").toString() + a.get("criteria").toString();
            Matcher m = id.matcher(body);
            while (m.find()) {
                String ns = m.group(1), path = m.group(2);
                if (ns.equals("minecraft")) continue;
                if (ns.equals("draconicascension")) {
                    if (triggers.contains("TRIGGERS.register(\"" + path + "\"")) continue; // a trigger id, checked above
                    assertTrue(lang.contains("\"item.draconicascension." + path + "\"") || lang.contains("\"block.draconicascension." + path + "\""),
                            e.getKey() + ": unknown DA item " + path);
                } else assertTrue(mods.contains(ns), e.getKey() + ": names " + ns + ":" + path + " without checking " + ns + " is loaded");
            }
        }
    }
}
