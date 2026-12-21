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
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.compat.JeiInfo;
import org.junit.jupiter.api.Test;

/**
 * Issue #136: the GuideME pages follow the renames and removals of the UI review (#65), like the quests do
 * ({@link QuestNamesTest}, #139).
 * <ul>
 *   <li>No page uses an old shown name ({@link #OLD_SHOWN_NAMES}) or a removed feature's words, except in
 *   a sentence that says it is the old name ("was called", "older versions", ...).</li>
 *   <li>No page names a removed item id: an old id kept only for old saves ({@link Migrations#hidden}) or an old id
 *   that loads as another ({@link Renames}).</li>
 *   <li>Page titles match block names: a page that lists DA items is titled with the family name of one of them (the
 *   shown name without the tier word), or "... Tiers" for Draconic blocks DA adds tiers to. Topic pages are listed
 *   below.</li>
 *   <li>One page per block family: every DA item family has a page that lists it, and no item is listed twice.</li>
 * </ul>
 * Page paths never change here: the Rift screens, quests and other pages link to them.
 */
class GuideNamesTest {
    /** #137 / #170: the old shown names (renames, removed blocks); JEI no longer finds them, and no text may use them. */
    static final List<String> OLD_SHOWN_NAMES = List.of("Crystal Catalyst", "Chaos Feeder", "Rift Terminal", "Advanced Dislocator Pedestal", "Dislocator Tablet", "Draconic Tablet", "Rift Tablet", "Rift Colour Key", "Inverted Crystal Light", "Inverted Rift Lamp", "Creative Rift Void Crystal", "Rift Meter", "Core Monitor");

    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path ITEMS = Path.of("src/main/resources/assets/draconicascension/items");
    private static final Path BLOCKSTATES = Path.of("src/main/resources/assets/draconicascension/blockstates");
    private static final Path QUEST_LANG = Path.of("src/main/resources/draconicascension/install/config/ftbquests/quests/lang/en_us/chapters/draconic_ascension.json5");
    private static final Pattern DA_ID = Pattern.compile("draconicascension:([a-z0-9_/]+)");
    private static final Pattern LISTED = Pattern.compile("(?m)^  - draconicascension:([a-z0-9_]+)\\s*$");
    private static final Pattern TITLE = Pattern.compile("(?m)^  title: \"([^\"]+)\"");
    private static final List<String> TIER_WORDS = List.of("Drake ", "Wyvern ", "Draconic ", "Chaotic ", "Creative ", "Rainbow ");

    /**
     * Words of removed DA features (#90 wireless redstone, #128 void crystal) and the old scope word. Not "charge slot":
     * the Rift Charger still has charge and discharge slots (only the Compact Generator's went, #117).
     */
    private static final List<String> REMOVED_WORDS = List.of("Rift Void Crystal", "wireless redstone", "Private");

    /** A sentence that says a name is the old one. */
    private static final Pattern OLD_MARK = Pattern.compile("\\b(was called|used to be called|older versions?|the old|old items|before)\\b", Pattern.CASE_INSENSITIVE);

    /** Pages about a topic or a set of blocks, not one block family; their titles are free. */
    private static final Set<String> TOPIC_PAGES = Set.of(
            "equipment/drake_gear.md",          // pickaxe, sword, bow, chestpiece
            "machines/decorative_blocks.md",    // the building set and lights
            "machines/crystal_weave.md",        // Weave Relay and Weave I/O
            "endgame/chaos_crop.md",            // Chaos Crux and Chaos Planter Feeder
            "endgame/guardian_respawn.md",      // Chaos Summoning Crystal
            "endgame/reactor_monitor.md");      // the Monitor set to a reactor (#15)

    private record Page(String path, String title, String body, List<String> listed) {}

    private static List<Page> pages() throws IOException {
        List<Page> out = new ArrayList<>();
        try (Stream<Path> s = Files.walk(GUIDE)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".md")).sorted().toList()) {
                String text = Files.readString(f);
                assertTrue(text.startsWith("---"), f + ": no front matter");
                int end = text.indexOf("\n---", 3);
                String front = text.substring(3, end);
                Matcher t = TITLE.matcher(front);
                assertTrue(t.find(), f + ": no title");
                List<String> listed = new ArrayList<>();
                Matcher m = LISTED.matcher(front);
                while (m.find()) listed.add(m.group(1));
                out.add(new Page(GUIDE.relativize(f).toString().replace('\\', '/'), t.group(1), text.substring(end + 4), listed));
            }
        }
        assertTrue(out.size() >= 30, "only " + out.size() + " guide pages found");
        return out;
    }

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    private static String shownName(JsonObject lang, String path) {
        for (String kind : List.of("block.", "item."))
            if (lang.has(kind + "draconicascension." + path)) return lang.get(kind + "draconicascension." + path).getAsString();
        return null;
    }

    /** The shown name without its tier word: "Wyvern Rift Crystal" is the "Rift Crystal" family. */
    private static String familyName(String name) {
        for (String t : TIER_WORDS) if (name.startsWith(t)) return name.substring(t.length());
        return name;
    }

    private static boolean removed(String path) {
        return Migrations.hidden(path) || Renames.table().containsKey(path);
    }

    @Test
    void noOldShownName() throws IOException {
        JsonObject lang = lang();
        Set<String> old = new LinkedHashSet<>(REMOVED_WORDS);
        old.addAll(OLD_SHOWN_NAMES);
        assertTrue(old.contains("Crystal Catalyst") && old.contains("Rift Tablet"), "old-name list looks empty: " + old);
        List<String> bad = new ArrayList<>();
        int marked = 0;
        for (Page p : pages()) {
            List<String> sentences = new ArrayList<>(List.of(p.title()));
            sentences.addAll(List.of(p.body().split("(?<=[.!?])\\s+|\\n")));
            for (String sentence : sentences)
                for (String name : old) {
                    if (!Pattern.compile("\\b" + Pattern.quote(name) + "\\b", Pattern.CASE_INSENSITIVE).matcher(sentence).find()) continue;
                    if (OLD_MARK.matcher(sentence).find()) marked++;
                    else bad.add(p.path() + " says \"" + name + "\": " + sentence.strip());
                }
        }
        assertTrue(bad.isEmpty(), "old names in the guide (say it is the old name, or use the new one): " + bad);
        // the check has teeth: the pages that tell players the old name are seen and let through
        assertTrue(marked >= 4, "only " + marked + " marked old-name sentences found");
    }

    @Test
    void noRemovedItem() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Page p : pages()) {
            Matcher m = DA_ID.matcher(p.listed().stream().map(s -> "draconicascension:" + s + "\n").reduce("", String::concat) + p.body());
            while (m.find()) if (removed(m.group(1))) bad.add(p.path() + ": " + m.group());
        }
        assertTrue(bad.isEmpty(), "removed or renamed ids in the guide: " + bad);
        assertTrue(removed("creative_rift_void_crystal"), "#128 void crystal");
    }

    @Test
    void titlesMatchBlockNames() throws IOException {
        JsonObject lang = lang();
        List<String> bad = new ArrayList<>();
        for (Page p : pages()) {
            Matcher h = Pattern.compile("(?m)^# (.+)$").matcher(p.body());
            if (!h.find() || !h.group(1).strip().equals(p.title())) bad.add(p.path() + ": heading is not the title \"" + p.title() + "\"");
            if (p.listed().isEmpty() || TOPIC_PAGES.contains(p.path())) continue;
            Set<String> names = new LinkedHashSet<>();
            for (String id : p.listed()) {
                String name = shownName(lang, id);
                assertNotNull(name, p.path() + ": no shown name for " + id);
                names.add(familyName(name));
            }
            if (!names.contains(p.title()) && !(p.title().endsWith(" Tiers") && names.contains(p.title().substring(0, p.title().length() - 6))))
                bad.add(p.path() + ": title \"" + p.title() + "\" is none of " + names);
        }
        assertTrue(bad.isEmpty(), "guide titles: " + bad);
        for (String topic : TOPIC_PAGES) assertTrue(Files.exists(GUIDE.resolve(topic)), "topic page gone: " + topic);
    }

    @Test
    void onePagePerFamily() throws IOException {
        Map<String, String> pageOf = new HashMap<>();
        Map<String, Set<String>> familyPages = new TreeMap<>();
        List<String> twice = new ArrayList<>();
        for (Page p : pages())
            for (String id : p.listed()) {
                String was = pageOf.put(id, p.path());
                if (was != null) twice.add(id + " on " + was + " and " + p.path());
            }
        assertTrue(twice.isEmpty(), "an item listed on two pages (G on it opens one): " + twice);
        try (Stream<Path> s = Files.list(ITEMS)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".json")).toList()) {
                String id = f.getFileName().toString().replace(".json", "");
                if (Migrations.hidden(id)) continue; // kept only for old saves
                String family = id.equals("fusion_conductor") ? id : JeiInfo.family(id);
                familyPages.computeIfAbsent(family, k -> new HashSet<>());
                if (pageOf.containsKey(id)) familyPages.get(family).add(pageOf.get(id));
            }
        }
        List<String> none = new ArrayList<>();
        for (var e : familyPages.entrySet()) if (e.getValue().isEmpty()) none.add(e.getKey());
        assertTrue(none.isEmpty(), "item families with no guide page: " + none);
        assertTrue(familyPages.size() >= 30, "only " + familyPages.size() + " families found");
    }

    /**
     * #551: technical blocks no player holds or looks up; no guide page lists them. Keep this list small: everything else
     * needs a page.
     */
    static final Set<String> NOT_IN_GUIDE = Set.of("dislocator_pedestal_portal"); // the portal a Portal Pedestal opens

    /**
     * #551: every DA block and item id is in the item_ids of some guide page, so the guide key on it opens a page. Old ids
     * kept only for old saves ({@link Migrations#hidden}) and {@link #NOT_IN_GUIDE} are left out.
     */
    @Test
    void everyIdOnAPage() throws IOException {
        Set<String> listed = new HashSet<>();
        for (Page p : pages()) listed.addAll(p.listed());
        Set<String> ids = new TreeSet<>();
        for (Path dir : List.of(BLOCKSTATES, ITEMS))
            try (Stream<Path> s = Files.list(dir)) {
                s.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".json")).forEach(n -> ids.add(n.substring(0, n.length() - 5)));
            }
        List<String> none = new ArrayList<>();
        int hidden = 0;
        for (String id : ids) {
            if (Migrations.hidden(id)) {
                hidden++;
                continue;
            }
            if (!NOT_IN_GUIDE.contains(id) && !listed.contains(id)) none.add(id);
        }
        assertTrue(none.isEmpty(), "DA ids on no guide page (add them to a page's item_ids): " + none);
        for (String id : NOT_IN_GUIDE) {
            assertTrue(ids.contains(id), "skip list names an id that is gone: " + id);
            assertFalse(listed.contains(id), "skip list names an id a page lists: " + id);
        }
        // the check has teeth: it saw the blocks and items, and the old ids it lets through
        assertTrue(ids.size() >= 380 && hidden >= 10, ids.size() + " ids, " + hidden + " hidden");
    }

    @Test
    void questGuideLinksNameRealPages() throws IOException {
        Set<String> titles = new HashSet<>();
        for (Page p : pages()) titles.add(p.title());
        Matcher m = Pattern.compile("Guide page: &3([^&]+)&r").matcher(Files.readString(QUEST_LANG));
        int n = 0;
        while (m.find()) {
            assertTrue(titles.contains(m.group(1)), "a quest points at guide page \"" + m.group(1) + "\", which has another title now");
            n++;
        }
        assertTrue(n >= 10, "only " + n + " quest guide links found");
    }

    /** #605: GuideME reads "<" as the start of a tag, so a "<" not followed by a tag name breaks the page. */
    @org.junit.jupiter.api.Test
    void noBareLessThanInGuidePages() throws IOException {
        Pattern bare = Pattern.compile("<(?![A-Za-z/!])");
        List<String> bad = new ArrayList<>();
        try (Stream<Path> s = Files.walk(GUIDE)) {
            for (Path f : s.filter(p -> p.toString().endsWith(".md")).sorted().toList()) {
                List<String> lines = Files.readAllLines(f);
                for (int n = 0; n < lines.size(); n++)
                    if (bare.matcher(lines.get(n)).find()) bad.add(GUIDE.relativize(f) + ":" + (n + 1));
            }
        }
        assertTrue(bad.isEmpty(), "a bare '<' breaks GuideME (write the word instead): " + bad);
    }
}
