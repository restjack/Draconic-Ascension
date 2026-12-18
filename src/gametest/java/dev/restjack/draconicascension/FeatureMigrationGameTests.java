package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The one-time update of old common files ({@link FeatureMigration}) over a real toml file in a temp folder: NeoForge's
 * correction first (it adds a missing key with its default before DA sees the file), then {@link ConfigFiles#migrateFile},
 * saved and read back. Never touches the game's own config.
 */
public final class FeatureMigrationGameTests {
    private FeatureMigrationGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("config_features_on_once", DAGameTests.AIR_5x4x5, 20, FeatureMigrationGameTests::onOnce),
                new DAGameTests.Test("config_features_new_file", DAGameTests.AIR_5x4x5, 20, FeatureMigrationGameTests::newFile));
    }

    private static final List<String> VERSION = List.of(FeatureMigration.VERSION_KEY);

    private static List<String> feature(String key) {
        return List.of("features", key);
    }

    /** A file from before 1.11.0: the 14 off, decorative off, a ward number changed, no configVersion. */
    static void onOnce(GameTestHelper helper) {
        Path dir = temp();
        Path file = dir.resolve("draconicascension-common.toml");
        try {
            StringBuilder toml = new StringBuilder("[wardCrystal]\n\topPerChunk = 7\n\n[features]\n\tdecorative = false\n\trift = true\n");
            for (String key : FeatureMigration.ON_IN_V1) toml.append('\t').append(key).append(" = false\n");
            Files.writeString(file, toml);

            CommentedConfig c = ConfigMove.readToml(file);
            ConfigFiles.COMMON.correct(c); // what NeoForge does on load
            helper.assertValueEqual(FeatureMigration.version(c.get(VERSION)), 0, "an old file's version after NeoForge's correction");
            FeatureMigration.Result r = ConfigFiles.migrateFile(c);
            helper.assertTrue(r != null && r.switchedOn().equals(FeatureMigration.ON_IN_V1), "switched on: " + (r == null ? null : r.switchedOn()));
            ConfigMove.writeToml(file, c);

            CommentedConfig after = ConfigMove.readToml(file);
            helper.assertTrue(ConfigFiles.COMMON.isCorrect(after), "the saved file is not a correct common file");
            helper.assertValueEqual(FeatureMigration.version(after.get(VERSION)), FeatureMigration.CURRENT, "saved version");
            for (String key : FeatureMigration.ON_IN_V1)
                helper.assertValueEqual(after.get(feature(key)), Boolean.TRUE, key);
            helper.assertValueEqual(after.get(feature("decorative")), Boolean.FALSE, "decorative is not one of the 14");
            helper.assertValueEqual(((Number) after.get(List.of("wardCrystal", "opPerChunk"))).intValue(), 7, "other values kept");

            // the admin switches one off again: the next start keeps it off
            after.set(feature("laserDrill"), false);
            ConfigMove.writeToml(file, after);
            CommentedConfig next = ConfigMove.readToml(file);
            ConfigFiles.COMMON.correct(next);
            helper.assertTrue(ConfigFiles.migrateFile(next) == null, "the update ran a second time");
            helper.assertValueEqual(next.get(feature("laserDrill")), Boolean.FALSE, "a switch turned off after the update");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(dir);
        }
        helper.succeed();
    }

    /** A new file (all defaults): nothing to switch on, only the version is written. */
    static void newFile(GameTestHelper helper) {
        CommentedConfig c = CommentedConfig.inMemory();
        ConfigFiles.COMMON.correct(c);
        FeatureMigration.Result r = ConfigFiles.migrateFile(c);
        helper.assertTrue(r != null && r.switchedOn().isEmpty(), "a new file had switches turned on: " + (r == null ? null : r.switchedOn()));
        helper.assertValueEqual(FeatureMigration.version(c.get(VERSION)), FeatureMigration.CURRENT, "version");
        helper.succeed();
    }

    private static Path temp() {
        try {
            return Files.createTempDirectory("da-featuremigration");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path dir) {
        try (var s = Files.walk(dir)) {
            s.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
        }
    }
}
