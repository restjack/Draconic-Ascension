package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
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
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #445: the "Draconic Ascension Path" quest chapter ({@link QuestChapter}) mirrors the advancement tree (#444).
 * One quest per advancement (or listed in {@link #SKIPPED} with the reason), the same title, its dependency is the
 * quest of the advancement's parent, its item is one the advancement counts and can be made in survival, quests for
 * features that are off by default are invisible, rewards are XP only.
 */
class QuestPathTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path QUESTS = RES.resolve("draconicascension/quests");
    private static final Path ADV = RES.resolve("data/draconicascension/advancement");
    private static final Path LANG = RES.resolve("assets/draconicascension/lang/en_us.json");
    private static final Path PACK_QUESTS = RES.resolve("draconicascension/install/config/ftbquests/quests/chapters");
    private static final String NS = "draconicascension:";

    private static final String COMPANION_LATER = "the Crystal Companion's branch: quests follow once the feature is on by default";

    /** Advancements with no quest, and why. */
    private static final Map<String, String> SKIPPED = Map.ofEntries(
            Map.entry("chaos_crop_harvested", "needs Mystical Agriculture, and FTB Quests can't check a mod is loaded: the quest would show a missing item"),
            // #613 part 6: the Crystal Companion is still off by default while it is tried in game; its quests come with
            // the switch's default (the advancements are DA triggers, so the quests would be tick-offs)
            Map.entry("companion_first", COMPANION_LATER), Map.entry("companion_harvest", COMPANION_LATER),
            Map.entry("companion_regrown", COMPANION_LATER), Map.entry("companion_tier_wyvern", COMPANION_LATER),
            Map.entry("companion_tier_draconic", COMPANION_LATER), Map.entry("companion_tier_chaos", COMPANION_LATER),
            Map.entry("companion_last_stand", COMPANION_LATER));

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static JsonObject chapter() throws IOException {
        return json(QUESTS.resolve(QuestChapter.FILES.get(0)));
    }

    private static JsonObject questLang() throws IOException {
        return json(QUESTS.resolve(QuestChapter.FILES.get(1)));
    }

    private static List<JsonObject> quests() throws IOException {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement q : chapter().getAsJsonArray("quests")) out.add(q.getAsJsonObject());
        assertFalse(out.isEmpty(), "no quests");
        return out;
    }

    private static Map<String, JsonObject> advancements() throws IOException {
        Map<String, JsonObject> out = new TreeMap<>();
        try (Stream<Path> s = Files.list(ADV)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList())
                out.put(p.getFileName().toString().replace(".json", ""), json(p));
        }
        return out;
    }

    /** Switches an advancement loads with: its plain ones plus every one of a top-level neoforge:or. */
    private static Set<String> switches(JsonObject a, boolean withOr) {
        Set<String> keys = new HashSet<>();
        if (!a.has("neoforge:conditions")) return keys;
        for (JsonElement c : a.getAsJsonArray("neoforge:conditions")) {
            JsonObject o = c.getAsJsonObject();
            if (o.get("type").getAsString().equals("draconicascension:config")) keys.add(o.get("key").getAsString());
            if (withOr && o.get("type").getAsString().equals("neoforge:or"))
                for (JsonElement v : o.getAsJsonArray("values")) keys.add(v.getAsJsonObject().get("key").getAsString());
        }
        return keys;
    }

    private static String title(JsonObject lang, String questId) {
        return lang.has("quest." + questId + ".title") ? lang.get("quest." + questId + ".title").getAsString().replaceAll("&[0-9a-fk-or]", "") : null;
    }

    private static Set<String> ids(String text) {
        Set<String> out = new HashSet<>();
        Matcher m = Pattern.compile("\"id\": \"([0-9A-F]{16})\"").matcher(text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    @Test
    void idsValidAndUnique() throws IOException {
        String text = Files.readString(QUESTS.resolve(QuestChapter.FILES.get(0)));
        Matcher m = Pattern.compile("\"id\": \"([0-9A-F]{16})\"").matcher(text);
        Set<String> mine = new HashSet<>();
        while (m.find()) {
            assertTrue(m.group(1).charAt(0) <= '7', "id out of FTB's range: " + m.group(1));
            assertTrue(mine.add(m.group(1)), "duplicate id " + m.group(1));
        }
        assertTrue(mine.size() > 3 * quests().size(), "every quest, task and reward has an id");
        // no clash with the pack's chapters, which a pack could have next to this one
        try (Stream<Path> s = Files.list(PACK_QUESTS)) {
            for (Path p : s.toList()) for (String id : ids(Files.readString(p))) assertFalse(mine.contains(id), p.getFileName() + " has id " + id + " too");
        }
        JsonObject lang = questLang();
        for (String key : lang.keySet()) {
            Matcher k = Pattern.compile("^(?:chapter|quest|task)\\.([0-9A-F]{16})\\.").matcher(key);
            assertTrue(k.find() && mine.contains(k.group(1)), "lang key for unknown object " + key);
        }
        assertEquals("draconic_ascension_path", chapter().get("filename").getAsString());
        assertTrue(mine.contains(chapter().get("autofocus_id").getAsString()));
    }

    @Test
    void dependenciesFormATreeFromTheFirstQuest() throws IOException {
        Map<String, JsonObject> byId = new HashMap<>();
        for (JsonObject q : quests()) byId.put(q.get("id").getAsString(), q);
        String first = chapter().get("autofocus_id").getAsString();
        assertFalse(byId.get(first).has("dependencies"), "the first quest has no dependency");
        for (String id : byId.keySet()) {
            Set<String> seen = new LinkedHashSet<>();
            String at = id;
            while (!at.equals(first)) {
                assertTrue(seen.add(at), "dependency loop " + seen);
                JsonObject q = byId.get(at);
                assertTrue(q.has("dependencies") && q.getAsJsonArray("dependencies").size() == 1, at + ": needs exactly one dependency");
                at = q.getAsJsonArray("dependencies").get(0).getAsString();
                assertTrue(byId.containsKey(at), "dependency on unknown quest " + at);
            }
        }
    }

    @Test
    void everyQuestHasTextAndASpot() throws IOException {
        JsonObject lang = questLang();
        assertTrue(lang.has("chapter." + chapter().get("id").getAsString() + ".title"), "chapter title");
        Set<String> spots = new HashSet<>();
        for (JsonObject q : quests()) {
            String id = q.get("id").getAsString();
            assertNotNull(title(lang, id), "quest without a title " + id);
            assertFalse(title(lang, id).isBlank(), id);
            assertTrue(lang.has("quest." + id + ".quest_desc"), "quest without text " + id);
            assertTrue(spots.add(q.get("x").getAsDouble() + "," + q.get("y").getAsDouble()), "two quests on one spot: " + id);
            assertEquals(1, q.getAsJsonArray("tasks").size(), id + ": one task");
        }
    }

    /** Every item id is a DA item with a model and a name, a Draconic item an advancement already counts, or vanilla. */
    @Test
    void itemsExistAndNoCreativeItems() throws IOException {
        String daLang = Files.readString(LANG);
        StringBuilder advText = new StringBuilder();
        for (JsonObject a : advancements().values()) advText.append(a.get("criteria").toString());
        Matcher m = Pattern.compile("\"id\": \"([a-z_]+):([a-z0-9_/]+)\"").matcher(Files.readString(QUESTS.resolve(QuestChapter.FILES.get(0))));
        int n = 0;
        while (m.find()) {
            String ns = m.group(1), path = m.group(2);
            assertFalse(path.contains("creative"), "Creative item " + m.group());
            switch (ns) {
                case "draconicascension" -> {
                    assertTrue(Files.exists(RES.resolve("assets/draconicascension/items/" + path + ".json")), "no item model for " + m.group());
                    assertTrue(daLang.contains("\"item.draconicascension." + path + "\"") || daLang.contains("\"block.draconicascension." + path + "\""), "no name for " + m.group());
                    assertFalse(Migrations.hidden(path) || Renames.table().containsKey(path), "removed or renamed id " + m.group());
                }
                case "draconicevolution" -> assertTrue(advText.toString().contains("\"" + ns + ":" + path + "\""), "Draconic item no advancement counts: " + m.group());
                case "minecraft" -> {}
                default -> fail("item of another mod: " + m.group() + " (it would show as missing without that mod)");
            }
            n++;
        }
        assertTrue(n > 50, "only " + n + " item ids checked");
    }

    /** XP only: nothing that skips progression, nothing that needs a config (no currency mod, no loot table). */
    @Test
    void rewardsAreSmallXp() throws IOException {
        for (JsonObject q : quests()) {
            assertFalse(q.getAsJsonArray("rewards").isEmpty(), q.get("id").getAsString() + ": no reward");
            for (JsonElement r : q.getAsJsonArray("rewards")) {
                JsonObject o = r.getAsJsonObject();
                assertEquals("xp", o.get("type").getAsString(), q.get("id").getAsString());
                assertTrue(o.get("xp").getAsInt() > 0 && o.get("xp").getAsInt() <= 200, q.get("id").getAsString() + ": xp " + o.get("xp"));
            }
        }
    }

    @Test
    void mirrorsTheAdvancementTree() throws IOException {
        Map<String, JsonObject> adv = advancements();
        JsonObject daLang = json(LANG), lang = questLang();
        Map<String, JsonObject> byTitle = new HashMap<>();
        for (JsonObject q : quests()) assertNull(byTitle.put(title(lang, q.get("id").getAsString()), q), "two quests with one title");
        Map<String, String> questOf = new HashMap<>();
        for (var e : adv.entrySet()) {
            String t = daLang.get("advancement.draconicascension." + e.getKey() + ".title").getAsString();
            JsonObject q = byTitle.get(t);
            if (SKIPPED.containsKey(e.getKey())) {
                assertNull(q, e.getKey() + " is listed as skipped but has a quest");
                continue;
            }
            assertNotNull(q, "no quest for the advancement " + e.getKey() + " (\"" + t + "\"); add one or list it in SKIPPED");
            questOf.put(e.getKey(), q.get("id").getAsString());
        }
        assertEquals(adv.size() - SKIPPED.size(), quests().size(), "a quest for no advancement");
        for (var e : adv.entrySet()) {
            if (SKIPPED.containsKey(e.getKey())) continue;
            JsonObject a = e.getValue();
            JsonObject q = byTitle.get(daLang.get("advancement.draconicascension." + e.getKey() + ".title").getAsString());
            String id = q.get("id").getAsString();
            // the dependency is the parent's quest
            if (a.has("parent")) {
                String parent = a.get("parent").getAsString().substring(NS.length());
                assertEquals(questOf.get(parent), q.getAsJsonArray("dependencies").get(0).getAsString(), e.getKey() + ": depends on the wrong quest");
            } else assertFalse(q.has("dependencies"), e.getKey());
            // the task is an item the advancement counts, or a tick-off for a criterion that is no item
            JsonObject task = q.getAsJsonArray("tasks").get(0).getAsJsonObject();
            String criteria = a.get("criteria").toString();
            if (task.get("type").getAsString().equals("item")) {
                String item = task.getAsJsonObject("item").get("id").getAsString();
                assertTrue(criteria.contains("\"" + item + "\""), e.getKey() + ": the advancement doesn't count " + item);
            } else {
                assertEquals("checkmark", task.get("type").getAsString(), e.getKey());
                assertFalse(criteria.contains("minecraft:inventory_changed"), e.getKey() + ": an item advancement needs an item task");
            }
            // a feature that is off by default: its quest is invisible (shows once done), and its text names the switch
            Set<String> off = new HashSet<>();
            for (String k : switches(a, false)) if (!Features.get(k).defaultOn()) off.add(k);
            boolean invisible = q.has("invisible") && q.get("invisible").getAsBoolean();
            assertEquals(!off.isEmpty(), invisible, e.getKey() + ": invisible must match its off-by-default switches " + off);
            String desc = lang.getAsJsonArray("quest." + id + ".quest_desc").toString();
            for (String k : off) assertTrue(desc.contains(k), e.getKey() + ": the text should name the switch " + k);
        }
    }

    /** Every DA item a task asks for has a recipe that loads with the advancement's switches on. */
    @Test
    void everyTaskCanBeDoneInSurvival() throws IOException {
        Map<String, List<Set<String>>> made = new HashMap<>();
        try (Stream<Path> s = Files.walk(RES.resolve("data/draconicascension/recipe"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject r = json(p);
                if (!r.has("result")) continue;
                JsonElement res = r.get("result");
                String id = res.isJsonPrimitive() ? res.getAsString() : res.getAsJsonObject().has("id") ? res.getAsJsonObject().get("id").getAsString() : "";
                made.computeIfAbsent(id, k -> new ArrayList<>()).add(switches(r, false));
            }
        }
        Map<String, JsonObject> adv = advancements();
        JsonObject daLang = json(LANG), lang = questLang();
        int checked = 0;
        for (var e : adv.entrySet()) {
            if (SKIPPED.containsKey(e.getKey())) continue;
            String t = daLang.get("advancement.draconicascension." + e.getKey() + ".title").getAsString();
            for (JsonObject q : quests()) {
                if (!t.equals(title(lang, q.get("id").getAsString()))) continue;
                JsonObject task = q.getAsJsonArray("tasks").get(0).getAsJsonObject();
                if (!task.has("item")) continue;
                String item = task.getAsJsonObject("item").get("id").getAsString();
                if (!item.startsWith(NS)) continue; // Draconic's own, counted by the advancement (checked above)
                Set<String> on = switches(e.getValue(), true);
                assertTrue(made.getOrDefault(item, List.of()).stream().anyMatch(on::containsAll),
                        e.getKey() + ": " + item + " has no recipe that loads with only " + on);
                checked++;
            }
        }
        assertTrue(checked >= 25, "only " + checked + " tasks checked");
    }

    /** No old shown name in the quest text (#139 list). */
    @Test
    void noOldNames() throws IOException {
        for (var e : questLang().entrySet()) {
            String text = e.getValue().toString();
            for (String name : GuideNamesTest.OLD_SHOWN_NAMES)
                assertFalse(Pattern.compile("\\b" + Pattern.quote(name) + "\\b", Pattern.CASE_INSENSITIVE).matcher(text).find(), e.getKey() + " says " + name);
        }
    }

    // ---- copying into config/ftbquests (QuestChapter.install) ----

    private static boolean installed(Path game) {
        return QuestChapter.FILES.stream().allMatch(f -> Files.isRegularFile(game.resolve(QuestChapter.QUEST_DIR).resolve(f)));
    }

    @Test
    void withoutFtbQuestsNothingIsWritten(@TempDir Path game) throws IOException {
        Files.createDirectories(game.resolve(QuestChapter.QUEST_DIR));
        assertTrue(QuestChapter.install(game, false, false, true).isEmpty());
        assertFalse(installed(game));
        assertFalse(Files.exists(game.resolve(QuestChapter.MARKER)));
        // no quest folder yet (FTB Quests never ran): wait for the next start
        Path fresh = game.resolve("fresh");
        assertTrue(QuestChapter.install(fresh, true, false, true).isEmpty());
        assertFalse(Files.exists(fresh.resolve("config")), "nothing written into a game folder without quests");
    }

    @Test
    void switchedOffOrPackInstallerWritesNothing(@TempDir Path game) throws IOException {
        Files.createDirectories(game.resolve(QuestChapter.QUEST_DIR));
        assertTrue(QuestChapter.install(game, true, false, false).isEmpty(), "questChapter = false");
        assertTrue(QuestChapter.install(game, true, true, true).isEmpty(), "our pack has its own chapter");
        assertFalse(installed(game));
    }

    @Test
    void copiedOnceThenLeftAlone(@TempDir Path game) throws IOException {
        Files.createDirectories(game.resolve(QuestChapter.QUEST_DIR));
        assertEquals(QuestChapter.FILES, QuestChapter.install(game, true, false, true));
        assertTrue(installed(game));
        Path ch = game.resolve(QuestChapter.QUEST_DIR).resolve(QuestChapter.FILES.get(0));
        assertArrayEquals(QuestChapter.resource(QuestChapter.FILES.get(0)), Files.readAllBytes(ch), "the jar's copy");
        // a pack maker's edit is kept
        Files.writeString(ch, "{edited}");
        assertTrue(QuestChapter.install(game, true, false, true).isEmpty());
        assertEquals("{edited}", Files.readString(ch));
        // and a deleted chapter stays deleted
        Files.delete(ch);
        assertTrue(QuestChapter.install(game, true, false, true).isEmpty());
        assertFalse(Files.exists(ch));
    }

    @Test
    void neverOverwritesAShippedCopy(@TempDir Path game) throws IOException {
        Path ch = game.resolve(QuestChapter.QUEST_DIR).resolve(QuestChapter.FILES.get(0));
        Files.createDirectories(ch.getParent());
        Files.writeString(ch, "{pack's own}");
        assertEquals(List.of(QuestChapter.FILES.get(1)), QuestChapter.install(game, true, false, true));
        assertEquals("{pack's own}", Files.readString(ch));
    }

    @Test
    void notTheFileThatMarksOurPack() {
        // InstallFlag treats chapters/draconic_ascension.json5 as "set up by our pack": this chapter must not be it.
        for (String f : QuestChapter.FILES) assertFalse(f.endsWith("/draconic_ascension.json5"), f);
    }
}
