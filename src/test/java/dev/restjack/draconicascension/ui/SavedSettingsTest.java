package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Issue #106: one tooltip line for settings kept on a broken block's item, and the loot tables copy components that
 * exist. The GameTests ({@code SavedSettingsGameTests}) break and place the blocks.
 */
class SavedSettingsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path LOOT = Path.of("src/main/resources/data/draconicascension/loot_table/blocks");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    /** Lang stand-in that fills the English text of the three keys and leaves part keys as they are. */
    private static String english(String key, Object[] args) {
        return switch (key) {
            case SavedSettings.LINE -> "Saved settings: " + args[0];
            case SavedSettings.PLAIN -> "Saved settings: back when placed";
            case SavedSettings.AND -> args[0] + SavedSettings.SEPARATOR + args[1];
            default -> args.length == 0 ? key : key + Arrays.toString(args);
        };
    }

    @Test
    void noPartsIsThePlainLine() {
        assertEquals("Saved settings: back when placed", SavedSettings.line(SavedSettingsTest::english));
        assertEquals("Saved settings: back when placed", SavedSettings.line(SavedSettingsTest::english, List.of()));
    }

    @Test
    void partsAreJoinedInOrder() {
        assertEquals("Saved settings: box[3x3x3]", SavedSettings.line(SavedSettingsTest::english, SavedSettings.part("box", "3x3x3")));
        assertEquals("Saved settings: box[3x3x3] · filter[2] · xp",
                SavedSettings.line(SavedSettingsTest::english, SavedSettings.part("box", "3x3x3"), SavedSettings.part("filter", 2),
                        SavedSettings.part("xp")));
    }

    @Test
    void theLangHasTheLineInTheGuideForm() throws IOException {
        JsonObject l = lang();
        assertEquals("Saved settings: %s", l.get(SavedSettings.LINE).getAsString());
        assertTrue(l.get(SavedSettings.PLAIN).getAsString().startsWith("Saved settings: "));
        assertEquals("%s" + SavedSettings.SEPARATOR + "%s", l.get(SavedSettings.AND).getAsString());
    }

    /** The old per-block wordings are gone: no other tooltip says "Settings saved", "Configured:" or "Keeps its settings". */
    @Test
    void noOtherTooltipWordsItItsOwnWay() throws IOException {
        Pattern old = Pattern.compile("(?i)^(saved settings|settings saved|configured:|keeps its (points, )?settings)");
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang().entrySet()) {
            if (!e.getKey().startsWith("tooltip.")) continue;
            if (old.matcher(e.getValue().getAsString()).find()) bad.add(e.getKey());
        }
        assertEquals(List.of(), bad);
    }

    /** Every component a DA loot table copies is registered in the code (a typo would silently drop the settings). */
    @Test
    void lootTablesCopyRegisteredComponents() throws IOException {
        StringBuilder code = new StringBuilder();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) code.append(Files.readString(p));
        }
        Pattern include = Pattern.compile("\"draconicascension:([a-z_]+)\"");
        TreeSet<String> missing = new TreeSet<>();
        int copying = 0;
        try (Stream<Path> files = Files.list(LOOT)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String text = Files.readString(p);
                if (!text.contains("minecraft:copy_components")) continue;
                copying++;
                String inc = text.substring(text.indexOf("\"include\""), text.indexOf(']', text.indexOf("\"include\"")));
                Matcher m = include.matcher(inc);
                while (m.find()) if (!code.toString().contains("register(\"" + m.group(1) + "\"")) missing.add(m.group(1));
            }
        }
        assertTrue(copying > 40, "loot tables that copy settings: " + copying);
        assertEquals(new TreeSet<String>(), missing);
    }

    /** The blocks #106 added keep their settings through the loot table. */
    @Test
    void newKeepersCopyTheirComponent() throws IOException {
        for (String tier : List.of("drake", "wyvern", "draconic", "chaotic")) {
            assertTrue(Files.readString(LOOT.resolve(tier + "_field_crystal.json")).contains("draconicascension:field_crystal_settings"), tier);
            assertTrue(Files.readString(LOOT.resolve(tier + "_solar_crystal.json")).contains("draconicascension:solar_crystal_settings"), tier);
        }
        assertTrue(Files.readString(LOOT.resolve("crystal_catalyst.json")).contains("draconicascension:crystal_catalyst_settings"));
    }
}
