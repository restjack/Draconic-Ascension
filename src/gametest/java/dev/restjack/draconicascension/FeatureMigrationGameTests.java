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
 * saved and read back. #673: the marks' Reset. Never touches the game's own config.
 */
public final class FeatureMigrationGameTests {
    private FeatureMigrationGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("config_features_on_once", DAGameTests.AIR_5x4x5, 20, FeatureMigrationGameTests::onOnce),
                new DAGameTests.Test("config_features_new_file", DAGameTests.AIR_5x4x5, 20, FeatureMigrationGameTests::newFile),
                new DAGameTests.Test("config_reset_keeps_updates", DAGameTests.AIR_5x4x5, 20, FeatureMigrationGameTests::resetKeepsUpdates));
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

    /** The spec's default of a version mark (what the config screen's Reset puts back). */
    private static Object markDefault(net.neoforged.neoforge.common.ModConfigSpec spec, List<String> path) {
        return spec.getSpec().get(path) instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs ? vs.getDefault() : null;
    }

    /**
     * #673: the four version marks default to the current version, so Reset changes nothing, and NeoForge's correction
     * does not add a missing mark, so an old file is still updated. Files already at the current version, with every
     * mark reset (or at the 0 that the old Reset wrote) and values the owner set since that equal the old defaults, are
     * not updated again. In-memory files only, never the game's config.
     */
    static void resetKeepsUpdates(GameTestHelper helper) {
        var common = ConfigFiles.COMMON;
        var server = ConfigFiles.SERVER;
        List<String> laser = List.of("laserDrill", dev.restjack.draconicascension.laserdrill.LaserLinkMigration.VERSION_KEY),
                quarry = List.of("crystalQuarry", dev.restjack.draconicascension.quarry.QuarrySpeedMigration.VERSION_KEY),
                repair = List.of("repairStation", dev.restjack.draconicascension.repair.RepairRulesMigration.VERSION_KEY);
        helper.assertValueEqual(markDefault(common, VERSION), FeatureMigration.CURRENT, "common mark default");
        helper.assertValueEqual(markDefault(server, laser), dev.restjack.draconicascension.laserdrill.LaserLinkMigration.CURRENT, "laser mark default");
        helper.assertValueEqual(markDefault(server, quarry), dev.restjack.draconicascension.quarry.QuarrySpeedMigration.CURRENT, "quarry mark default");
        helper.assertValueEqual(markDefault(server, repair), dev.restjack.draconicascension.repair.RepairRulesMigration.CURRENT, "repair mark default");

        // common: an updated file, an admin turned two switches off, then pressed Reset (or had the old Reset's 0)
        for (Object reset : new Object[]{markDefault(common, VERSION), 0}) {
            CommentedConfig c = CommentedConfig.inMemory();
            common.correct(c);
            helper.assertTrue(!c.contains(VERSION), "NeoForge's correction added the common mark");
            helper.assertTrue(ConfigFiles.migrateFile(c) != null, "a file with no mark is updated");
            c.set(feature("laserDrill"), false);
            c.set(feature("enchanter"), false);
            c.set(VERSION, reset);
            common.correct(c);
            helper.assertTrue(ConfigFiles.migrateFile(c) == null, "the common update ran again after Reset to " + reset);
            helper.assertValueEqual(c.get(feature("laserDrill")), Boolean.FALSE, "a switch turned off stays off (" + reset + ")");
            helper.assertValueEqual(c.get(feature("enchanter")), Boolean.FALSE, "enchanter stays off (" + reset + ")");
        }

        // server: values the owner set since that equal an old default
        List<String> drakeSpeed = List.of("crystalQuarry", "drake", "blocksPerSecond"), rules = List.of("repairStation", "tierRules"),
                wyvernRange = List.of("laserDrill", "wyvern", "linkRange");
        for (boolean updated : new boolean[]{true, false}) {
            CommentedConfig c = CommentedConfig.inMemory();
            server.correct(c);
            helper.assertTrue(!c.contains(laser) && !c.contains(quarry) && !c.contains(repair), "NeoForge's correction added a server mark");
            c.set(drakeSpeed, 2.0);
            c.set(rules, new java.util.ArrayList<>(dev.restjack.draconicascension.repair.RepairLogic.Tuning.OLD_DEFAULT_RULES));
            c.set(wyvernRange, 256);
            if (updated) {
                c.set(laser, markDefault(server, laser));
                c.set(quarry, markDefault(server, quarry));
                c.set(repair, 0); // the old Reset's value
            }
            server.correct(c);
            var q = ConfigFiles.migrateServerFile(c);
            var r = ConfigFiles.migrateRepairFile(c);
            var l = ConfigFiles.migrateLaserLinkFile(c);
            if (updated) {
                helper.assertTrue(q == null && r == null && l == null, "a server update ran again after Reset: " + q + " " + r + " " + l);
                helper.assertValueEqual(((Number) c.get(drakeSpeed)).doubleValue(), 2.0, "the owner's quarry speed");
                helper.assertValueEqual(c.get(rules), dev.restjack.draconicascension.repair.RepairLogic.Tuning.OLD_DEFAULT_RULES, "the owner's repair rules");
                helper.assertValueEqual(((Number) c.get(wyvernRange)).intValue(), 256, "the owner's link range");
            } else {
                helper.assertTrue(q != null && q.changed().contains("drake"), "an old file's quarry speed is updated");
                helper.assertTrue(r != null && r.changed(), "an old file's repair rules are updated");
                helper.assertTrue(l != null && l.ranges().contains("wyvern"), "an old file's link range is updated");
                helper.assertTrue(server.isCorrect(c), "the updated server file is not correct");
            }
        }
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
