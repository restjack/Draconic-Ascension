package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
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

    /** The tree as decided (docs/jobs/issue-13-advancements.md): advancement -> the switches it needs (all of them). */
    private static final Map<String, Set<String>> REQUIRED = Map.of(
            "root", Set.of(), "tier_drake", Set.of(), "tier_wyvern", Set.of(), "tier_draconic", Set.of(), "tier_chaotic", Set.of(),
            "rift_crystal", Set.of("rift"), "rift_vault", Set.of("riftVault"), "tablet", Set.of(),
            "guardian_respawned", Set.of("guardianRespawn"), "chaos_crop_harvested", Set.of("chaosCrop"));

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
        // otherwise switching that feature off removes the parent and Minecraft drops the child with an error
        Map<String, JsonObject> files = files();
        for (var e : files.entrySet()) {
            if (!e.getValue().has("parent")) continue;
            JsonObject parent = files.get(e.getValue().get("parent").getAsString().substring(NS.length()));
            assertTrue(requiredSwitches(e.getValue()).containsAll(requiredSwitches(parent)), e.getKey() + ": its parent has a switch it lacks");
            assertTrue(modsLoaded(e.getValue()).containsAll(modsLoaded(parent)), e.getKey() + ": its parent needs a mod it doesn't check");
        }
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
