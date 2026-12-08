package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.compat.OldNames;
import org.junit.jupiter.api.Test;

/**
 * Issue #139: advancements and quests follow the renames and removals of the UI review (#65).
 * <ul>
 *   <li>No advancement or quest names a removed item: an old id kept only for old saves ({@link Migrations#hidden})
 *   or an old id that loads as another ({@link Renames}).</li>
 *   <li>No advancement or quest text uses an old shown name (the JEI old-name list, {@link OldNames}) or a removed
 *   feature's words.</li>
 *   <li>Every tier chain starts at Drake where a Drake tier exists (#116 Compact Core, #121 Rift Magnet): a Wyvern quest
 *   depends on the Drake quest, and an advancement that counts a Wyvern item counts the Drake one too.</li>
 * </ul>
 * Quest ids never change here: saved quest progress is keyed by them (QuestFilesTest checks they stay valid).
 */
class QuestNamesTest {
    private static final Path ADV = Path.of("src/main/resources/data/draconicascension/advancement");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path QUESTS = Path.of("src/main/resources/draconicascension/install/config/ftbquests/quests");
    private static final Path ITEMS = Path.of("src/main/resources/assets/draconicascension/items");
    private static final List<String> CHAPTERS = List.of("draconic_evolution", "draconic_ascension");
    private static final Pattern DA_ID = Pattern.compile("draconicascension:([a-z0-9_/]+)");

    /**
     * Words of removed DA features (#90 wireless redstone, #117 charge slot, #128 void crystal) and the old scope word.
     * Checked in DA's own texts only: Draconic's Generator still has its charge slot.
     */
    private static final List<String> REMOVED_WORDS = List.of("Rift Void Crystal", "wireless redstone", "charge slot", "Private");

    private static String read(Path p) throws IOException {
        return Files.readString(p);
    }

    private static List<Path> advancementFiles() throws IOException {
        try (Stream<Path> s = Files.walk(ADV)) {
            List<Path> out = s.filter(f -> f.toString().endsWith(".json")).toList();
            assertFalse(out.isEmpty(), "no advancements found");
            return out;
        }
    }

    /** Every shown text: advancement titles and descriptions, and every line of both quest chapters. */
    private static Map<String, String> shownTexts() throws IOException {
        Map<String, String> out = new HashMap<>();
        for (var e : JsonParser.parseString(read(LANG)).getAsJsonObject().entrySet())
            if (e.getKey().startsWith("advancement.draconicascension.")) out.put(e.getKey(), e.getValue().getAsString());
        assertFalse(out.isEmpty(), "no advancement lang lines");
        for (String ch : CHAPTERS) {
            JsonObject lang = JsonParser.parseString(read(QUESTS.resolve("lang/en_us/chapters/" + ch + ".json5"))).getAsJsonObject();
            for (var e : lang.entrySet()) {
                StringBuilder text = new StringBuilder();
                if (e.getValue().isJsonArray()) for (JsonElement line : e.getValue().getAsJsonArray()) text.append(line.getAsString()).append('\n');
                else text.append(e.getValue().getAsString());
                out.put(ch + ": " + e.getKey(), text.toString().replaceAll("&[0-9a-fk-or]", "")); // drop colour codes
            }
        }
        return out;
    }

    private static boolean removed(String path) {
        return Migrations.hidden(path) || Renames.table().containsKey(path);
    }

    @Test
    void noRemovedItemIsAGoal() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : advancementFiles()) {
            Matcher m = DA_ID.matcher(read(p));
            while (m.find()) if (removed(m.group(1))) bad.add(p.getFileName() + ": " + m.group());
        }
        for (String ch : CHAPTERS) {
            Matcher m = DA_ID.matcher(read(QUESTS.resolve("chapters/" + ch + ".json5")));
            while (m.find()) if (removed(m.group(1))) bad.add(ch + ": " + m.group());
        }
        assertTrue(bad.isEmpty(), "removed or renamed ids in advancements or quests: " + bad);
        // the check has teeth: the removed items it guards are really listed
        assertTrue(removed("creative_rift_void_crystal"), "#128 void crystal");
        assertTrue(Migrations.blocks().keySet().stream().anyMatch(k -> k.contains("_inverted_")), "#129 inverted lights");
    }

    @Test
    void noOldShownName() throws IOException {
        JsonObject lang = JsonParser.parseString(read(LANG)).getAsJsonObject();
        Set<String> old = new HashSet<>(REMOVED_WORDS);
        for (String key : OldNames.allKeys()) {
            assertTrue(lang.has(key), "missing " + key);
            old.add(lang.get(key).getAsString());
        }
        assertTrue(old.contains("Rift Tablet") && old.contains("Crystal Catalyst"), "old-name list looks empty: " + old);
        List<String> bad = new ArrayList<>();
        for (var e : shownTexts().entrySet())
            for (String name : old) {
                if (e.getKey().startsWith("draconic_evolution: ") && REMOVED_WORDS.contains(name)) continue;
                if (Pattern.compile("\\b" + Pattern.quote(name) + "\\b", Pattern.CASE_INSENSITIVE).matcher(e.getValue()).find())
                    bad.add(e.getKey() + " says \"" + name + "\"");
            }
        assertTrue(bad.isEmpty(), "old names in advancements or quests: " + bad);
    }

    @Test
    void questTierChainsStartAtDrake() throws IOException {
        JsonObject chapter = JsonParser.parseString(read(QUESTS.resolve("chapters/draconic_ascension.json5"))).getAsJsonObject();
        Map<String, String> questByItem = new HashMap<>();
        Map<String, Set<String>> deps = new HashMap<>();
        for (JsonElement q : chapter.getAsJsonArray("quests")) {
            JsonObject quest = q.getAsJsonObject();
            String id = quest.get("id").getAsString();
            Set<String> d = new HashSet<>();
            if (quest.has("dependencies")) for (JsonElement x : quest.getAsJsonArray("dependencies")) d.add(x.getAsString());
            deps.put(id, d);
            if (!quest.has("tasks")) continue;
            for (JsonElement t : quest.getAsJsonArray("tasks")) {
                JsonObject task = t.getAsJsonObject();
                if (!task.has("item")) continue;
                JsonElement item = task.get("item");
                questByItem.put(item.isJsonObject() ? item.getAsJsonObject().get("id").getAsString() : item.getAsString(), id);
            }
        }
        int chains = 0;
        for (var e : questByItem.entrySet()) {
            String path = e.getKey().substring(e.getKey().indexOf(':') + 1);
            if (!e.getKey().startsWith("draconicascension:") || !(path.startsWith("wyvern_") || path.startsWith("item_wyvern_"))) continue;
            String drake = path.replaceFirst("wyvern", "drake"); // a tiered item, not a building block in Wyvern colours
            if (!Files.exists(ITEMS.resolve(drake + ".json")) || removed(drake)) continue; // no Drake tier (DE's own block is the first rung)
            String drakeQuest = questByItem.get("draconicascension:" + drake);
            assertNotNull(drakeQuest, "no quest for draconicascension:" + drake + " (the Drake tier of " + e.getKey() + ")");
            assertTrue(deps.get(e.getValue()).contains(drakeQuest), e.getKey() + "'s quest does not depend on the " + drake + " quest");
            chains++;
        }
        for (String family : List.of("rift_magnet", "compact_energy_core")) // #121, #116
            assertNotNull(questByItem.get("draconicascension:drake_" + family), "no Drake " + family + " quest");
        assertTrue(chains >= 14, "only " + chains + " tier chains found");
    }

    @Test
    void advancementTierListsStartAtDrake() throws IOException {
        for (Path p : advancementFiles()) {
            Set<String> ids = new HashSet<>();
            Matcher m = DA_ID.matcher(read(p));
            while (m.find()) ids.add(m.group(1));
            for (String id : ids) {
                if (!id.contains("wyvern")) continue;
                String drake = id.replaceFirst("wyvern", "drake");
                if (Files.exists(ITEMS.resolve(drake + ".json"))) assertTrue(ids.contains(drake), p.getFileName() + " counts " + id + " but not " + drake);
            }
        }
    }
}
