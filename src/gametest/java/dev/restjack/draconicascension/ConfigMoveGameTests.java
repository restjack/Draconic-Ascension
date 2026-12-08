package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * #134: the old per-feature config files move into the common, server and client files once, and no setting is lost.
 * The fixtures in {@code configmove/} are the files DA wrote before #134 (server and common: written by the GameTest
 * server at that version; client: written by hand from the code).
 */
public final class ConfigMoveGameTests {
    private ConfigMoveGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("config_move_keeps_every_value", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::keepsEveryValue),
                new DAGameTests.Test("config_move_pack_defaults", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::packDefaults),
                new DAGameTests.Test("config_move_world_overrides", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::worldOverrides));
    }

    private static ModConfigSpec spec(ConfigMove.Target t) {
        return switch (t) {
            case COMMON -> ConfigFiles.COMMON;
            case SERVER -> ConfigFiles.SERVER;
            case CLIENT -> ConfigFiles.CLIENT;
        };
    }

    /** Every old file (plus the old common file) and some changed values; moved twice. */
    static void keepsEveryValue(GameTestHelper helper) {
        Path dir = temp();
        try {
            for (ConfigMove.OldFile f : ConfigMove.OLD_FILES) copyFixture(f.name(), dir);
            copyFixture(ConfigMove.Target.COMMON.file, dir);
            // values an admin changed (not the defaults)
            set(dir, "draconicascension-common.toml", List.of("features", "riftVault"), false);
            set(dir, "draconicascension-vault.toml", List.of("riftVault", "drake", "slots"), 75);
            set(dir, "draconicascension-soulbound.toml", List.of("opPerTrigger"), 123_456L);
            set(dir, "draconicascension-drake-gear.toml", List.of("pickaxe", "miningSpeed"), 11.5);
            set(dir, "draconicascension-gadgets.toml", List.of("wardCrystal", "allowOxygen"), false);
            set(dir, "draconicascension-rift-charging.toml", List.of("riftCharging", "feeModel"), "FLAT");

            // every old value, by new path and target
            List<String> problems = new ArrayList<>();
            int count = 0;
            for (ConfigMove.OldFile f : ConfigMove.OLD_FILES) {
                Map<List<String>, Object> old = ConfigMove.leaves(ConfigMove.readToml(dir.resolve(f.name())));
                helper.assertTrue(!old.isEmpty(), "fixture " + f.name() + " is empty");
                for (var e : old.entrySet()) {
                    List<String> p = f.newPath(e.getKey());
                    if (!(spec(f.target()).getSpec().get(p) instanceof ModConfigSpec.ValueSpec vs) || !vs.test(e.getValue()))
                        problems.add(f.name() + " " + e.getKey() + " -> " + f.target() + " " + p);
                    count++;
                }
            }
            helper.assertTrue(problems.isEmpty(), "old values the new files would drop: " + problems);

            List<String> errors = new ArrayList<>();
            List<ConfigMove.Result> results = ConfigMove.moveAll(dir, null, errors);
            helper.assertTrue(errors.isEmpty(), "move errors: " + errors);
            int moved = results.stream().mapToInt(r -> r.values().size()).sum();
            helper.assertTrue(moved == count, "moved " + moved + " values, the old files had " + count);
            for (ConfigMove.OldFile f : ConfigMove.OLD_FILES) {
                helper.assertFalse(Files.exists(dir.resolve(f.name())), f.name() + " still there after the move");
                helper.assertTrue(Files.exists(dir.resolve(f.name() + ConfigMove.MOVED)), f.name() + " not kept as " + ConfigMove.MOVED);
            }
            CommentedConfig common = ConfigMove.readToml(dir.resolve(ConfigMove.Target.COMMON.file));
            CommentedConfig server = ConfigMove.readToml(dir.resolve(ConfigMove.Target.SERVER.file));
            CommentedConfig client = ConfigMove.readToml(dir.resolve(ConfigMove.Target.CLIENT.file));
            helper.assertValueEqual(common.<Boolean>get(List.of("features", "riftVault")), false, "common file lost its own value");
            helper.assertValueEqual(common.<Boolean>get(List.of("wardCrystal", "allowOxygen")), false, "gadgets ward value");
            helper.assertTrue(common.get(List.of("wardCrystal", "opPerChunk")) != null, "common ward values gone");
            helper.assertValueEqual(((Number) server.get(List.of("riftVault", "drake", "slots"))).intValue(), 75, "vault slots");
            helper.assertValueEqual(((Number) server.get(List.of("soulbound", "opPerTrigger"))).longValue(), 123_456L, "soulbound cost");
            helper.assertValueEqual(((Number) server.get(List.of("drakeGear", "pickaxe", "miningSpeed"))).doubleValue(), 11.5, "drake pickaxe");
            helper.assertValueEqual(String.valueOf(server.<Object>get(List.of("riftCharging", "feeModel"))), "FLAT", "charger fee model");
            helper.assertValueEqual(server.<Object>get(List.of("guardianRespawn", "cooldownHours")) != null, true, "guardian section");
            helper.assertValueEqual(String.valueOf(client.<Object>get(List.of("riftVault", "sortOrder"))), "count_desc", "vault sort");
            helper.assertValueEqual(client.<List<?>>get(List.of("riftVault", "recentSearches")), List.of("diamond", "ingot"), "recent searches");
            helper.assertValueEqual(((Number) client.get(List.of("pictures", "width"))).intValue(), 256, "picture width");

            // read once: a second start moves nothing and changes nothing
            set(dir, ConfigMove.Target.SERVER.file, List.of("riftVault", "drake", "slots"), 80);
            List<ConfigMove.Result> again = ConfigMove.moveAll(dir, null, errors);
            helper.assertTrue(again.stream().noneMatch(ConfigMove.Result::moved), "a second start moved files again");
            helper.assertValueEqual(((Number) ConfigMove.readToml(dir.resolve(ConfigMove.Target.SERVER.file))
                    .get(List.of("riftVault", "drake", "slots"))).intValue(), 80, "a later edit was overwritten");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(dir);
        }
        helper.succeed();
    }

    /** A pack's defaultconfigs/ with old files gets a new default file; the pack's old files stay. */
    static void packDefaults(GameTestHelper helper) {
        Path dir = temp();
        try {
            Path defaults = Files.createDirectories(dir.resolve("defaultconfigs")), config = Files.createDirectories(dir.resolve("config"));
            copyFixture("draconicascension-vault.toml", defaults);
            set(defaults, "draconicascension-vault.toml", List.of("riftVault", "drake", "slots"), 70);
            copyFixture("draconicascension-sensor.toml", config);
            List<String> errors = new ArrayList<>();
            ConfigMove.moveAll(config, defaults, errors);
            helper.assertTrue(errors.isEmpty(), "move errors: " + errors);
            helper.assertTrue(Files.exists(defaults.resolve("draconicascension-vault.toml")), "the pack's old file was removed");
            CommentedConfig d = ConfigMove.readToml(defaults.resolve(ConfigMove.Target.SERVER.file));
            helper.assertValueEqual(((Number) d.get(List.of("riftVault", "drake", "slots"))).intValue(), 70, "pack default");
            // the install had no new server file yet: it starts from the pack's, then its own old files go on top
            CommentedConfig s = ConfigMove.readToml(config.resolve(ConfigMove.Target.SERVER.file));
            helper.assertValueEqual(((Number) s.get(List.of("riftVault", "drake", "slots"))).intValue(), 70, "pack default in the new file");
            helper.assertTrue(s.get(List.of("sensor")) != null, "the install's own sensor values");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(dir);
        }
        helper.succeed();
    }

    /** Old files in a world's serverconfig/ move into the world's own server file and into the loaded values. */
    static void worldOverrides(GameTestHelper helper) {
        Path dir = temp();
        try {
            copyFixture("draconicascension-sensor.toml", dir);
            set(dir, "draconicascension-sensor.toml", List.of("sensor", "wardMaxChunks"), 7);
            CommentedConfig live = CommentedConfig.inMemory();
            ConfigFiles.SERVER.correct(live);
            ConfigMove.Result r = ConfigFiles.moveWorld(dir, live, ConfigFiles.SERVER);
            helper.assertTrue(r.moved(), "nothing moved");
            helper.assertValueEqual(((Number) live.get(List.of("sensor", "wardMaxChunks"))).intValue(), 7, "loaded value");
            CommentedConfig world = ConfigMove.readToml(dir.resolve(ConfigMove.Target.SERVER.file));
            helper.assertValueEqual(((Number) world.get(List.of("sensor", "wardMaxChunks"))).intValue(), 7, "world file value");
            helper.assertTrue(world.get(List.of("riftVault")) != null, "world file is missing the other sections");
            helper.assertTrue(Files.exists(dir.resolve("draconicascension-sensor.toml" + ConfigMove.MOVED)), "old world file not renamed");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(dir);
        }
        helper.succeed();
    }

    private static void set(Path dir, String file, List<String> path, Object value) throws IOException {
        CommentedConfig c = ConfigMove.readToml(dir.resolve(file));
        c.set(path, value);
        ConfigMove.writeToml(dir.resolve(file), c);
    }

    private static void copyFixture(String name, Path dir) throws IOException {
        try (InputStream in = ConfigMoveGameTests.class.getResourceAsStream("/configmove/" + name)) {
            if (in == null) throw new IOException("no fixture " + name);
            Files.copy(in, dir.resolve(name));
        }
    }

    private static Path temp() {
        try {
            return Files.createTempDirectory("da-configmove");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path dir) {
        try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
        }
    }
}
