package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.config.ModConfig;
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
                new DAGameTests.Test("config_move_world_overrides", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::worldOverrides),
                new DAGameTests.Test("config_move_renamed_keys", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::renamedKeys),
                new DAGameTests.Test("config_move_weave_world", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::weaveWorld),
                new DAGameTests.Test("config_world_edit_saves_to_world", DAGameTests.AIR_5x4x5, 20, ConfigMoveGameTests::worldEditSavesToWorld));
    }

    private static ModConfigSpec spec(ConfigMove.Target t) {
        return switch (t) {
            case COMMON -> ConfigFiles.COMMON;
            case SERVER -> ConfigFiles.SERVER;
            case CLIENT -> ConfigFiles.CLIENT;
        };
    }

    /** Old keys removed from the config on purpose (#542: riftVault.showViewers was never used): the new file drops them. */
    private static final java.util.Set<List<String>> DROPPED = java.util.Set.of(List.of("riftVault", "showViewers"));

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
            set(dir, "draconicascension-weave.toml", List.of("weave", "wyvern", "range"), 40);
            set(dir, "draconicascension-weave.toml", List.of("weave", "clockLimit"), 6);

            // every old value, by new path and target
            List<String> problems = new ArrayList<>();
            int count = 0;
            for (ConfigMove.OldFile f : ConfigMove.OLD_FILES) {
                Map<List<String>, Object> old = ConfigMove.leaves(ConfigMove.readToml(dir.resolve(f.name())));
                helper.assertTrue(!old.isEmpty(), "fixture " + f.name() + " is empty");
                for (var e : old.entrySet()) {
                    List<String> p = ConfigMove.renamed(f.target(), f.newPath(e.getKey()));
                    if (DROPPED.contains(p)) { count++; continue; } // a key removed since, on purpose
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
            // #165: the old top-level crusherOreRecipes and the pedestal file's [pedestal] / [tablet] land under their new names
            helper.assertValueEqual(common.<Boolean>get(List.of("features", "crusherOreRecipes")), true, "crusherOreRecipes in [features]");
            helper.assertFalse(common.contains(List.of("crusherOreRecipes")), "crusherOreRecipes still at the top level");
            helper.assertTrue(common.contains(List.of("portalPedestal")) && common.contains(List.of("portalTablet")), "no [portalPedestal] / [portalTablet]");
            helper.assertFalse(common.contains(List.of("pedestal")) || common.contains(List.of("tablet")), "old [pedestal] / [tablet] left");
            helper.assertValueEqual(common.<Boolean>get(List.of("wardCrystal", "allowOxygen")), false, "gadgets ward value");
            helper.assertTrue(common.get(List.of("wardCrystal", "opPerChunk")) != null, "common ward values gone");
            helper.assertValueEqual(((Number) server.get(List.of("riftVault", "drake", "slots"))).intValue(), 75, "vault slots");
            helper.assertValueEqual(((Number) server.get(List.of("soulbound", "opPerTrigger"))).longValue(), 123_456L, "soulbound cost");
            helper.assertValueEqual(((Number) server.get(List.of("drakeGear", "pickaxe", "miningSpeed"))).doubleValue(), 11.5, "drake pickaxe");
            helper.assertValueEqual(String.valueOf(server.<Object>get(List.of("riftCharging", "feeModel"))), "FLAT", "charger fee model");
            helper.assertValueEqual(server.<Object>get(List.of("guardianRespawn", "cooldownHours")) != null, true, "guardian section");
            // #80: the Crystal Weave file joined the server file, [weave] at the same path
            helper.assertValueEqual(((Number) server.get(List.of("weave", "wyvern", "range"))).intValue(), 40, "weave range");
            helper.assertValueEqual(((Number) server.get(List.of("weave", "clockLimit"))).intValue(), 6, "weave clock guard");
            helper.assertValueEqual(((Number) server.get(List.of("weave", "chaotic", "colours"))).intValue(), 16, "weave default kept");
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

    /**
     * #80: a world that had its own Crystal Weave file ({@code serverconfig/draconicascension-weave.toml}) keeps its
     * values: they go into the world's server file and into the loaded values, and the Weave reads them.
     */
    static void weaveWorld(GameTestHelper helper) {
        Path dir = temp();
        try {
            copyFixture("draconicascension-weave.toml", dir);
            set(dir, "draconicascension-weave.toml", List.of("weave", "drake", "links"), 5);
            CommentedConfig live = CommentedConfig.inMemory();
            ConfigFiles.SERVER.correct(live);
            ConfigMove.Result r = ConfigFiles.moveWorld(dir, live, ConfigFiles.SERVER);
            helper.assertTrue(r.moved() && r.files().contains("draconicascension-weave.toml"), "the Weave file did not move");
            helper.assertValueEqual(((Number) live.get(List.of("weave", "drake", "links"))).intValue(), 5, "loaded value");
            CommentedConfig world = ConfigMove.readToml(dir.resolve(ConfigMove.Target.SERVER.file));
            helper.assertValueEqual(((Number) world.get(List.of("weave", "drake", "links"))).intValue(), 5, "world file value");
            helper.assertTrue(Files.exists(dir.resolve("draconicascension-weave.toml" + ConfigMove.MOVED)), "old Weave file not renamed");
            // the spec knows every old Weave value at its old path
            for (var e : ConfigMove.leaves(ConfigMove.readToml(dir.resolve("draconicascension-weave.toml" + ConfigMove.MOVED))).entrySet())
                helper.assertTrue(ConfigFiles.SERVER.getSpec().get(e.getKey()) instanceof ModConfigSpec.ValueSpec, "unknown Weave key " + e.getKey());
            // the running server reads the Weave's numbers from the server file
            helper.assertTrue(ConfigFiles.SERVER.isLoaded(), "server file not loaded");
            helper.assertValueEqual(dev.restjack.draconicascension.weave.WeaveConfig.tuning().links()[0],
                    ((Number) ConfigMove.readToml(ConfigFiles.serverConfig().getFullPath()).get(List.of("weave", "drake", "links"))).intValue(),
                    "WeaveConfig.tuning() reads the server file");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(dir);
        }
        helper.succeed();
    }

    /**
     * #165: a common file written before the renames ([pedestal], [tablet], crusherOreRecipes at the top) keeps every
     * value under the new names, in config/ and in a pack's defaultconfigs/, and a second start changes nothing.
     */
    static void renamedKeys(GameTestHelper helper) {
        Path dir = temp();
        try {
            Path defaults = Files.createDirectories(dir.resolve("defaultconfigs")), config = Files.createDirectories(dir.resolve("config"));
            for (Path d : List.of(defaults, config)) {
                CommentedConfig old = ConfigMove.newConfig();
                old.set(List.of("crusherOreRecipes"), false);
                old.set(List.of("features", "riftVault"), false);
                old.set(List.of("pedestal", "loading", "ticketRadius"), 2);
                old.set(List.of("pedestal", "rules", "maxPoints"), 321);
                old.set(List.of("tablet", "cooldownTicks"), 55);
                ConfigMove.writeToml(d.resolve(ConfigMove.Target.COMMON.file), old);
            }
            List<String> errors = new ArrayList<>();
            ConfigMove.moveAll(config, defaults, errors);
            helper.assertTrue(errors.isEmpty(), "move errors: " + errors);
            for (Path d : List.of(config, defaults)) {
                CommentedConfig c = ConfigMove.readToml(d.resolve(ConfigMove.Target.COMMON.file));
                String where = dir.relativize(d) + ": ";
                helper.assertValueEqual(c.<Boolean>get(List.of("features", "crusherOreRecipes")), false, where + "crusherOreRecipes");
                helper.assertValueEqual(c.<Boolean>get(List.of("features", "riftVault")), false, where + "features.riftVault");
                helper.assertValueEqual(((Number) c.get(List.of("portalPedestal", "loading", "ticketRadius"))).intValue(), 2, where + "ticketRadius");
                helper.assertValueEqual(((Number) c.get(List.of("portalPedestal", "rules", "maxPoints"))).intValue(), 321, where + "maxPoints");
                helper.assertValueEqual(((Number) c.get(List.of("portalTablet", "cooldownTicks"))).intValue(), 55, where + "tablet cooldown");
                for (String gone : List.of("crusherOreRecipes", "pedestal", "tablet"))
                    helper.assertFalse(c.contains(List.of(gone)), where + gone + " still there");
                // every renamed path is one the spec knows
                for (var e : ConfigMove.leaves(c).entrySet())
                    helper.assertTrue(ConfigFiles.COMMON.getSpec().get(e.getKey()) instanceof ModConfigSpec.ValueSpec, where + "unknown key " + e.getKey());
            }
            // a second start: nothing left to rename
            helper.assertTrue(ConfigMove.renameFile(config.resolve(ConfigMove.Target.COMMON.file), ConfigMove.Target.COMMON) == 0, "renamed twice");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(dir);
        }
        helper.succeed();
    }

    /**
     * #165: the first session after a world's old files moved, NeoForge has the server file open from config/. Once the
     * world has its own file the server file is opened from there: its values load, an in-game change saves there, and
     * config/ (every world's file) stays as it was. Then the run's own file is opened again.
     */
    static void worldEditSavesToWorld(GameTestHelper helper) {
        ModConfig mc = ConfigFiles.serverConfig();
        helper.assertTrue(mc != null && mc.getFullPath() != null, "no server config loaded");
        Path configDir = mc.getFullPath().getParent(), global = mc.getFullPath();
        Path world = temp();
        try {
            String globalBefore = Files.readString(global);
            int before = dev.restjack.draconicascension.sensor.SensorConfig.WARD_MAX_CHUNKS.get();
            CommentedConfig own = ConfigMove.readToml(global);
            own.set(List.of("sensor", "wardMaxChunks"), before + 3); // the world's moved value
            ConfigMove.writeToml(world.resolve(ConfigMove.Target.SERVER.file), own);
            helper.assertTrue(ConfigFiles.reopen(mc, configDir, world), "could not open the world file");
            helper.assertTrue(Files.isSameFile(mc.getFullPath(), world.resolve(ConfigMove.Target.SERVER.file)), "opened " + mc.getFullPath());
            helper.assertValueEqual(dev.restjack.draconicascension.sensor.SensorConfig.WARD_MAX_CHUNKS.get(), before + 3, "the world's value is loaded");
            dev.restjack.draconicascension.sensor.SensorConfig.WARD_MAX_CHUNKS.set(before + 5); // the Config screen's change
            ConfigFiles.SERVER.save();
            helper.assertValueEqual(((Number) ConfigMove.readToml(world.resolve(ConfigMove.Target.SERVER.file))
                    .get(List.of("sensor", "wardMaxChunks"))).intValue(), before + 5, "the change in the world file");
            helper.assertValueEqual(Files.readString(global), globalBefore, "the file in config/ changed");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            ConfigFiles.reopen(mc, configDir, null);
            delete(world);
        }
        helper.assertTrue(mc.getFullPath().equals(global), "not back on " + global + ": " + mc.getFullPath());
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
