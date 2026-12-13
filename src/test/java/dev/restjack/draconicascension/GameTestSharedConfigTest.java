package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #484: GameTests must not change the shared config. NeoForge reloads the server config on its own thread about half a
 * second after the file is saved, and some config GameTests save it; the reload puts the file's values back in the
 * middle of any other test that changed one, even within one tick (#483). Tests give the block, the player or the call
 * its own GameTest-only value instead (the #432 / #483 pattern: e.g. {@code SoulSpawnerTile.testTuning},
 * {@code LaserDrills.State.testExtras}, {@code NexusLinks.withSwitchForTest}).
 *
 * <p>Only the tests whose subject is editing or saving the config itself may change it: {@link #ALLOWED}.
 */
class GameTestSharedConfigTest {
    private static final Path GAMETEST = Path.of("src/gametest/java/dev/restjack/draconicascension");

    /** GameTest files that test config editing and saving themselves (relative to {@link #GAMETEST}). */
    static final Set<String> ALLOWED = Set.of(
            "ConfigCommandGameTests.java",   // /da config set: saves both files
            "ConfigMoveGameTests.java",      // worldEditSavesToWorld: an in-game change saves to the world's file
            "FeatureCommandGameTests.java"); // /da feature: changes the live switch

    /** {@code SOME_VALUE.set(}: a config constant (they are all upper case). */
    static final Pattern CONSTANT_SET = Pattern.compile("\\b[A-Z][A-Z0-9_]*\\.set\\(");
    /** {@code featureValue("x").set(}. */
    static final Pattern FEATURE_SET = Pattern.compile("featureValue\\([^)]*\\)\\s*\\.set\\(");
    /** A local holding a config value: from {@code featureValue(}, a config constant, or declared with a config value type. */
    static final Pattern CONFIG_LOCAL = Pattern.compile(
            "(?:\\b(?:var|\\w*Value(?:<[^>]*>)?)\\s+(\\w+)\\s*=\\s*[^;]*?(?:featureValue\\(|\\b\\w*Config\\.[A-Z][A-Z0-9_]*\\b))"
                    + "|(?:\\b(?:ModConfigSpec\\.)?(?:Boolean|Int|Long|Double|Enum|Config)Value(?:<[^>]*>)?\\s+(\\w+)\\s*[=;])");
    /** Config swap helpers, e.g. the old {@code LaserDrillConfig.testExtras(} or {@code SpawnerConfig.swapForTest(}. */
    static final Pattern CONFIG_HELPER = Pattern.compile("\\b\\w*Config\\.(?:test[A-Z]\\w*|\\w*[Ff]orTest\\w*|swap\\w*)\\(");
    /** Commands that change and save the config. */
    static final Pattern CONFIG_COMMAND = Pattern.compile("\"/?da (?:config set|feature) ");

    /** What in {@code source} changes shared config (empty = nothing). */
    static List<String> findings(String source) {
        List<String> out = new ArrayList<>();
        for (Pattern p : List.of(CONSTANT_SET, FEATURE_SET, CONFIG_HELPER, CONFIG_COMMAND)) {
            Matcher m = p.matcher(source);
            while (m.find()) out.add(m.group());
        }
        Set<String> locals = new HashSet<>();
        Matcher d = CONFIG_LOCAL.matcher(source);
        while (d.find()) locals.add(d.group(1) != null ? d.group(1) : d.group(2));
        for (String name : locals) {
            Matcher m = Pattern.compile("\\b" + Pattern.quote(name) + "\\.set\\(").matcher(source);
            while (m.find()) out.add(m.group());
        }
        return out;
    }

    @Test
    void noGameTestChangesSharedConfig() throws IOException {
        List<String> bad = new ArrayList<>();
        Set<String> allowedSeen = new TreeSet<>();
        try (Stream<Path> files = Files.walk(GAMETEST)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String rel = GAMETEST.relativize(p).toString().replace('\\', '/');
                List<String> found = findings(Files.readString(p));
                if (found.isEmpty()) continue;
                if (ALLOWED.contains(rel)) allowedSeen.add(rel);
                else bad.add(rel + " changes shared config: " + found
                        + " (give the block, player or call its own GameTest-only value instead, #484)");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
        // the allow list stays tight: every file on it still edits the config (else take it off)
        assertEquals(new TreeSet<>(ALLOWED), allowedSeen, "allow-list entries that no longer change config");
    }

    @Test
    void theCheckCatchesTheOldWays() {
        // the lines #484 moved off the shared config
        assertFalse(findings("Config.DECO_CONNECT.set(false);").isEmpty(), "a config constant");
        assertFalse(findings("dev.restjack.draconicascension.sensor.SensorConfig.WARD_MAX_CHUNKS.set(before + 5);").isEmpty(), "a full name");
        assertFalse(findings("Config.featureValue(\"riftVault\").set(before);").isEmpty(), "a feature switch");
        assertFalse(findings("var v = Config.featureValue(NexusLinks.FEATURE);\n v.set(on);").isEmpty(), "a feature switch in a local");
        assertFalse(findings("ModConfigSpec.ConfigValue<Long> opening = value(ConfigFiles.COMMON, OPENING);\n opening.set(1L);").isEmpty(), "a typed local");
        assertFalse(findings("LaserDrillConfig.testExtras(on);").isEmpty(), "a config swap helper");
        assertFalse(findings("SpawnerConfig.swapForTest(t, () -> {});").isEmpty(), "a swap helper");
        assertFalse(findings("run(helper, true, \"da config set common x 1\");").isEmpty(), "the config command");
        // things that are not config
        assertTrue(findings("t.singleItem.set(true);").isEmpty(), "a tile's synced field");
        assertTrue(findings("rules.set(GameRules.KEEP_INVENTORY, true, server);").isEmpty(), "a game rule (put back by the test)");
        assertTrue(findings("stack.set(LaserDrills.SETTINGS.get(), s);").isEmpty(), "an item component");
        assertTrue(findings("LaserDrills.of(p).testExtras = on;").isEmpty(), "the player's own GameTest value");
        assertTrue(findings("LaserDrillConfig.extras().pingCost()").isEmpty(), "reading the config");
    }
}
