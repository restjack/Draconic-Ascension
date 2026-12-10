package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.monitor.CoreMonitorLogic;
import dev.restjack.draconicascension.pedestal.PedestalList;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #254 (units, plurals, capitals, short tags) and #255 (bound keys, not fixed key names): the lang file and the code that
 * feeds it. Real plural keys through {@link Plural}, "OP/t" for rates, sentence case on the Monitor's screen (capitals
 * stay on the wall display), "OW" for the Overworld, and rebindable keys passed in as arguments.
 */
class WordingTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?s");
    /** A plural key named in full in the code: {@code Plural.key("msg.draconicascension.x", n)}. */
    private static final Pattern FULL_PLURAL = Pattern.compile("Plural\\.key\\(\"([a-z_]+\\.draconicascension\\.[a-z0-9_.]+)\"");
    /** A fixed name of a DA hotkey ("Alt+T", "Alt+V") or a vague "(keybind)" where the bound key should be. */
    private static final Pattern FIXED_KEY = Pattern.compile("(?i)\\bAlt\\+[A-Z]\\b|\\(keybind\\)|\\bHold ` ");

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    private static String src(String rel) throws IOException {
        return Files.readString(SRC.resolve(rel));
    }

    private static List<String> scan(Pattern bad, boolean skipJei) throws IOException {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang().entrySet()) {
            if (skipJei && e.getKey().startsWith("jei.")) continue;
            if (bad.matcher(e.getValue().getAsString()).find()) out.add(e.getKey() + " = " + e.getValue().getAsString());
        }
        return out;
    }

    // ------------------------------------------------------------------ plurals

    @Test
    void pluralKeyPicksOneOnlyForOne() {
        assertEquals("x.links_one", Plural.key("x.links", 1));
        assertEquals("x.links", Plural.key("x.links", 0));
        assertEquals("x.links", Plural.key("x.links", 2));
        assertEquals("x.links", Plural.key("x.links", -1));
    }

    @Test
    void noBracketPlurals() throws IOException {
        List<String> bad = scan(Pattern.compile("\\(s\\)"), false);
        assertTrue(bad.isEmpty(), "\"link(s)\" goes: a plain key plus an _one key, picked with Plural.key (#254): " + bad);
    }

    @Test
    void noPluralBakedIntoTheCode() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList())
                if (Pattern.compile("== 1 \\? \"\" : \"s\"").matcher(Files.readString(p)).find()) bad.add(p.getFileName().toString());
        }
        assertTrue(bad.isEmpty(), "an English \"s\" added in code can't be translated; use Plural.key (#254): " + bad);
    }

    /** Every singular key has its plain partner with the same arguments, so either can be picked. */
    @Test
    void everyOneKeyHasItsPartner() throws IOException {
        JsonObject l = lang();
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : l.entrySet()) {
            String k = e.getKey();
            if (!k.endsWith(Plural.ONE)) continue;
            String plain = k.substring(0, k.length() - Plural.ONE.length());
            if (!l.has(plain)) bad.add(k + ": no " + plain);
            else if (count(l.get(plain).getAsString()) != count(e.getValue().getAsString())) bad.add(k + ": not the same arguments as " + plain);
        }
        assertTrue(bad.isEmpty(), String.join("; ", bad));
    }

    @Test
    void fullPluralKeysInTheCodeHaveBothForms() throws IOException {
        JsonObject l = lang();
        List<String> bad = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = FULL_PLURAL.matcher(Files.readString(p));
                while (m.find()) {
                    seen++;
                    if (!l.has(m.group(1))) bad.add(m.group(1));
                    if (!l.has(m.group(1) + Plural.ONE)) bad.add(m.group(1) + Plural.ONE);
                }
            }
        }
        // #272: 7 (the Field Crystal Info's stats line, one of them, became stats card rows)
        assertTrue(seen >= 7, "the scan finds the plural keys (" + seen + ")");
        assertTrue(bad.isEmpty(), "missing plural keys: " + bad);
    }

    /** The lines the issue names, read in the files that show them. */
    @Test
    void namedLinesUsePluralKeys() throws IOException {
        // #272: the Field Crystal's Info shows these numbers as stats card rows now; its item tooltip keeps the line
        assertTrue(src("fieldcrystal/FieldCrystalBlock.java").contains("Plural.key(\"tooltip.draconicascension.field_crystal.stats\""));
        assertTrue(src("celestial/client/CelestialScreen.java").contains("Plural.key(\"info.skip.days\""));
        assertTrue(src("gadget/client/PedestalPowerPage.java").contains("Plural.key(\"pw.crystal.value\""));
        assertTrue(src("gadget/client/PedestalPointsPage.java").contains("Plural.key(\"count\""));
        assertTrue(src("gadget/client/WeaveView.java").contains("Plural.key(\"sum.net\""));
        assertTrue(src("gadget/client/TabletSettingsPage.java").contains("Plural.key(\"tier.line\""));
    }

    /** #269: the Rift list's filter messages say "1 channel", not "1 channels". */
    @Test
    void riftListFilterMessagesArePlural() throws IOException {
        JsonObject l = lang();
        String p = "screen.draconicascension.rift_list.msg.";
        for (String k : new String[]{"filter_all", "filter_scope"}) {
            assertTrue(l.get(p + k).getAsString().endsWith("channels"), k);
            assertTrue(l.get(p + k + Plural.ONE).getAsString().matches(".*\\bchannel\\b(?!s).*"), k + Plural.ONE);
        }
        assertFalse(l.has(p + "filter_one"), "the old key that read \"1 channels\"");
        String list = src("vault/client/RiftListScreen.java");
        assertTrue(list.contains("tr(Plural.key(\"msg.filter_all\", n), n)"));
        assertTrue(list.contains("tr(Plural.key(\"msg.filter_scope\", n), n, lab)"));
    }

    /** #269: the Rift Crystal network page's full place names the dimension ("Overworld"), not its raw path. */
    @Test
    void riftNetworkPlaceNamesTheDimension() throws IOException {
        String rift = src("rift/client/RiftScreen.java");
        assertTrue(rift.contains("return RiftListLogic.dimName(m.get(\"d\").getAsString()) + \" \""));
        assertEquals("Overworld", dev.restjack.draconicascension.vault.RiftListLogic.dimName("minecraft:overworld"));
        assertEquals("The Nether", dev.restjack.draconicascension.vault.RiftListLogic.dimName("minecraft:the_nether"));
    }

    // ------------------------------------------------------------------ units

    @Test
    void ratesSayOpPerT() throws IOException {
        List<String> bad = scan(Pattern.compile("(?i)(?:OP|RF|\\{E})/tick|(?:OP|RF|\\{E}) per tick"), false);
        assertTrue(bad.isEmpty(), "a rate is \"{E/t}\" (RF/t or OP/t, #301) everywhere (#99, #254): " + bad);
    }

    @Test
    void fuelValueHasOneUnit() throws IOException {
        JsonObject l = lang();
        assertEquals("%s {E/t}", l.get("screen.draconicascension.compact_generator.per_fuel.value").getAsString());
        String gen = src("generator/client/GeneratorScreen.java");
        assertTrue(gen.contains("StatRows.row(TOOLKIT.translate(\"info.fuel\"), TOOLKIT.translate(\"per_fuel.value\""), "the Info line uses the card's unit");
    }

    // ------------------------------------------------------------------ Monitor capitals

    @Test
    void monitorScreenWordsAreSentenceCase() throws IOException {
        JsonObject l = lang();
        for (CoreMonitorLogic.Word w : CoreMonitorLogic.Word.values()) {
            assertTrue(l.has(w.key), w.key);
            assertTrue(l.has(w.screenKey()), "screen word for " + w + ": " + w.screenKey());
            assertFalse(shouts(l.get(w.screenKey()).getAsString()), w.screenKey() + " is in capitals");
        }
        assertEquals("Charging", l.get(CoreMonitorLogic.Word.CHARGING.screenKey()).getAsString());
        for (String k : new String[]{"compact.tier_line", "card.tier", "card.active", "card.inactive", "card.unlinked", "card.unloaded",
                "card.not_built", "tier_now", "tier_n", "stats.live", "stats.offline"}) {
            String v = l.get("screen.draconicascension.core_monitor." + k).getAsString();
            assertFalse(shouts(v), k + " = " + v);
        }
        String gui = src("monitor/CoreMonitorGui.java");
        assertFalse(gui.contains("kw.key") || gui.contains("word.key") || gui.contains("word().key"), "the screen uses screenKey(); key is the wall's");
        assertTrue(gui.contains("RiftListLogic.dimName(tile.linkDim.get())"), "line 2 names the dimension, not its raw path");
        assertEquals("In %s · Out %s %s/t", l.get("screen.draconicascension.core_monitor.rift.flow").getAsString());
    }

    /** Two or more words of three or more capitals ("COMPACT CORE"), or one long one ("CHARGING"). */
    private static boolean shouts(String v) {
        String s = v.replaceAll("%s|OP|RF|FE|ETA", "");
        return Pattern.compile("[A-Z]{4,}").matcher(s).find() || Pattern.compile("[A-Z]{3,}\\W+[A-Z]{3,}").matcher(s).find();
    }

    // ------------------------------------------------------------------ short tags, labels, cards

    @Test
    void overworldTagIsOw() {
        assertEquals("OW", PedestalList.dimLetter("minecraft:overworld"));
        assertEquals("N", PedestalList.dimLetter("minecraft:the_nether"));
        assertEquals("E", PedestalList.dimLetter("minecraft:the_end"));
    }

    /** #254: the cooldown has its label; #272: as a stats card row ("Cooldown" | "30 s after each portal"). */
    @Test
    void tabletInfoCooldownHasItsLabel() throws IOException {
        assertTrue(src("gadget/client/TabletView.java").contains("StatRows.row(tr(\"info.row.cd\"), tr(\"info.row.cd.value\""));
    }

    @Test
    void riftAboutIsAStatRowsCard() throws IOException {
        String rift = src("rift/client/RiftScreen.java");
        assertTrue(rift.contains("StatRows.create(page, this::aboutRows)"));
        JsonObject l = lang();
        for (String k : new String[]{"tier", "rate", "range", "cross", "fee", "tierfee", "buffer", "owner"})
            assertEquals(0, count(l.get("screen.draconicascension.rift.about." + k).getAsString()), "about." + k + " is a row name only");
    }

    // ------------------------------------------------------------------ bound keys (#255)

    /** JEI's info pages are built once at load, so they can't follow a rebind; the rest of the lang file must. */
    @Test
    void noFixedHotkeyNames() throws IOException {
        List<String> bad = scan(FIXED_KEY, true);
        assertTrue(bad.isEmpty(), "show a rebindable key as bound (getTranslatedKeyMessage), not \"Alt+T\" (#255): " + bad);
    }

    /** #269: a JEI page can't show the bound key, so it names the key and its default, never a bare "Alt+V". */
    @Test
    void jeiTabletPageNamesTheKeyAndItsDefault() throws IOException {
        String v = lang().get("jei.draconicascension.info.rift_tablet").getAsString();
        assertTrue(v.contains("the Vault Tablet key, Alt+V by default"), v);
        Matcher m = FIXED_KEY.matcher(v);
        int n = 0;
        while (m.find()) n++;
        assertEquals(1, n, "Alt+V once, with \"by default\"");
    }

    @Test
    void hotkeyLinesTakeTheKeyAsAnArgument() throws IOException {
        JsonObject l = lang();
        assertEquals(2, count(l.get("screen.draconicascension.dislocator_tablet.info.open").getAsString()));
        assertEquals(1, count(l.get("screen.draconicascension.dislocator_tablet.wheel.no_active").getAsString()));
        assertEquals(1, count(l.get("screen.draconicascension.rift_charger.info.others").getAsString()));
        assertTrue(src("gadget/client/TabletView.java").contains(
                "tr(\"info.open\", TabletClient.OPEN.getTranslatedKeyMessage(), TabletClient.keyName(TabletClient.WHEEL))"));
        assertTrue(src("gadget/client/TabletWheelView.java").contains("tr(\"wheel.no_active\", TabletClient.OPEN.getTranslatedKeyMessage())"));
        assertTrue(src("riftcharge/client/ChargerScreen.java").contains("TOOLKIT.translate(\"info.others\", ChargeClient.pageKeyName())"));
    }

    private static int count(String v) {
        Matcher m = PLACEHOLDER.matcher(v);
        int n = 0;
        while (m.find()) n++;
        return n;
    }
}
