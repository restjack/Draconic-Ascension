package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The one-time update of old common config files: the 14 features that were off by default go on once. The test over a
 * real toml file is the GameTest {@code config_features_on_once} (night-config is not on the unit-test classpath).
 */
class FeatureMigrationTest {
    @Test
    void theListMatchesTheDefaults() {
        assertEquals(14, FeatureMigration.ON_IN_V1.size());
        for (String key : FeatureMigration.ON_IN_V1) {
            assertNotNull(Features.get(key), key + " is not a feature switch");
            assertTrue(Features.get(key).defaultOn(), key + " is off by default: the update would switch on a feature new files leave off");
        }
    }

    @Test
    void oldFileGetsThemOnOnce() {
        Map<String, Object> f = new HashMap<>();
        for (String key : FeatureMigration.ON_IN_V1) f.put(key, false);
        f.put("decorative", false);
        f.put("rift", false);
        FeatureMigration.Result r = FeatureMigration.migrate(0, f);
        assertEquals(FeatureMigration.CURRENT, r.version());
        assertEquals(FeatureMigration.ON_IN_V1, r.switchedOn());
        for (String key : FeatureMigration.ON_IN_V1) assertEquals(true, f.get(key), key);
        assertEquals(false, f.get("decorative"), "other switches are not touched");
        assertEquals(false, f.get("rift"), "other switches are not touched");
    }

    @Test
    void onlyTheOnesThatAreOffAreListed() {
        Map<String, Object> f = new HashMap<>();
        f.put("crystalQuarry", false);
        f.put("chronoCrystal", true);
        f.put("enchanter", "nonsense");
        FeatureMigration.Result r = FeatureMigration.migrate(0, f);
        assertEquals(List.of("crystalQuarry"), r.switchedOn());
        assertEquals("nonsense", f.get("enchanter"), "a value that is not a boolean is left alone");
        assertFalse(f.containsKey("laserDrill"), "a missing key is not added");
    }

    @Test
    void currentFileIsNotTouched() {
        Map<String, Object> f = new HashMap<>();
        f.put("crystalQuarry", false); // an admin switched it off after the update
        FeatureMigration.Result r = FeatureMigration.migrate(FeatureMigration.CURRENT, f);
        assertEquals(FeatureMigration.CURRENT, r.version());
        assertTrue(r.switchedOn().isEmpty());
        assertEquals(false, f.get("crystalQuarry"));
        assertTrue(FeatureMigration.migrate(FeatureMigration.CURRENT + 5, f).switchedOn().isEmpty(), "a newer file is not touched either");
    }

    @Test
    void versionReadsMissingAsZero() {
        assertEquals(0, FeatureMigration.version(null));
        assertEquals(0, FeatureMigration.version("1"));
        assertEquals(1, FeatureMigration.version(1));
        assertEquals(1, FeatureMigration.version(1L));
        assertEquals(1, FeatureMigration.version(0), "#673: a stored 0 came from the old Reset, after the update ran");
    }

    @Test
    void logLineNamesTheSwitchesAndHowToUndo() {
        String line = FeatureMigration.logLine(new FeatureMigration.Result(1, List.of("crystalQuarry", "enchanter")));
        assertTrue(line.contains("crystalQuarry, enchanter") && line.contains("/da feature") && line.contains("stays off"), line);
    }

    @Test
    void configKeepsTheVersionKeyAtTheTopLevel() throws IOException {
        String config = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/Config.java"));
        assertTrue(config.contains("versionMark(") && config.contains("FeatureMigration.VERSION_KEY, FeatureMigration.CURRENT)"),
                "#673: configVersion is a version mark with the current version as its default (a missing key stays missing, so an old file reads as 0)");
    }
}
