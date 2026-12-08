package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Mods list Config screen (NeoForge ConfigurationScreen) names every option, section and file from
 * draconicascension.configuration.* in en_us.json; a missing name shows as the raw key. Reads the option and section
 * names written as literals in the code, the [features] keys and the config file names.
 */
class ConfigLangTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final String PRE = "draconicascension.configuration.";
    private static final Pattern NAME = Pattern.compile("\\.(?:define|defineInRange|defineEnum|defineList|defineListAllowEmpty|push)\\(\"([A-Za-z0-9_]+)\"");
    private static final Pattern FILE = Pattern.compile("registerConfig\\([^;]*?\"(?:draconicascension)?-?([a-z-]+)\\.toml\"");

    @Test
    void everyConfigNameIsInTheLangFile() throws IOException {
        String lang = Files.readString(LANG);
        List<String> missing = new ArrayList<>();
        int names = 0, files = 0;
        try (Stream<Path> all = Files.walk(SRC)) {
            for (Path p : all.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p);
                if (!text.contains("ModConfigSpec") && !text.contains("registerConfig")) continue;
                Matcher m = NAME.matcher(text);
                while (m.find()) {
                    names++;
                    if (!lang.contains("\"" + PRE + m.group(1) + "\"")) missing.add(SRC.relativize(p) + ": " + PRE + m.group(1));
                }
                Matcher f = FILE.matcher(text);
                while (f.find()) {
                    files++;
                    String key = PRE + "section.draconicascension." + f.group(1).replace('-', '.') + ".toml";
                    if (!lang.contains("\"" + key + "\"")) missing.add(SRC.relativize(p) + ": " + key);
                }
            }
        }
        // [features] switches have their own keys (Config.FEATURE_LANG) and a /reload note; crusherOreRecipes is top level
        for (Features.Feature f : Features.ALL) {
            String key = f.key().equals(Features.CRUSHER_ORE_RECIPES) ? PRE + f.key() : PRE + "features." + f.key();
            for (String k : new String[]{key, key + ".tooltip.warning"})
                if (!lang.contains("\"" + k + "\"")) missing.add("Features: " + k);
        }
        String config = Files.readString(SRC.resolve("Config.java"));
        assertTrue(config.contains("FEATURE_LANG = \"" + PRE + "features.\""), "Config.FEATURE_LANG changed: update this test");
        assertTrue(names > 200, "only " + names + " config names found: the pattern no longer matches the code");
        assertTrue(files >= 4, "only " + files + " config files found: the pattern no longer matches the code"); // common, server, client, weave (#134)
        assertTrue(missing.isEmpty(), "missing from en_us.json:\n" + String.join("\n", missing));
    }
}
