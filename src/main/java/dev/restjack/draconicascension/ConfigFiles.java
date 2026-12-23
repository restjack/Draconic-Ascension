package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * DA's config files (#134): one common, one server and one client file instead of one file per feature. Every
 * feature keeps its own top-level section. Old per-feature files are moved in once ({@link ConfigMove}).
 * <p>
 * The start-up file stays on its own ({@link Installer}, read before anything else). The Crystal Weave joined the
 * server file in #80.
 * <p>
 * Layout rules for every section: the section is named after the block or item (camelCase of its shown name); its
 * comment says what the feature is, then {@link #LIVE}; an option that needs a restart is marked {@code .worldRestart()}
 * and ends its comment with {@link #WORLD_RESTART} (#77).
 */
public final class ConfigFiles {
    private ConfigFiles() {}

    /** The last line of every section comment. */
    public static final String LIVE = "Changes apply when the file is saved, also while the game runs, unless an option says otherwise.";

    /**
     * Comment line of an option marked {@code .worldRestart()} (#77): placed blocks read it once (an energy buffer made
     * when the block loads, chunks already held), so the new value waits for the next world or server start. NeoForge
     * keeps such a value as it was until then, and the Config screen asks to restart after a change.
     */
    public static final String WORLD_RESTART = "Needs a world or server restart: placed blocks keep the old value until then.";

    /** Common file, in file order. */
    public static final ModConfigSpec COMMON = build(ConfigBuilders.COMMON, Config.class,
            dev.restjack.draconicascension.gadget.GadgetConfig.class,
            dev.restjack.draconicascension.rift.RiftConfig.class,
            dev.restjack.draconicascension.solar.SolarConfig.class,
            dev.restjack.draconicascension.pedestal.PedestalConfig.class,
            dev.restjack.draconicascension.chaoscrop.CropConfig.class);

    /** Server file, in file order. */
    public static final ModConfigSpec SERVER = build(ConfigBuilders.SERVER,
            dev.restjack.draconicascension.team.TeamConfig.class,
            dev.restjack.draconicascension.riftcharge.ChargeConfig.class,
            dev.restjack.draconicascension.vault.VaultConfig.class,
            dev.restjack.draconicascension.generator.GeneratorConfig.class,
            dev.restjack.draconicascension.grinder.GrinderConfig.class,
            dev.restjack.draconicascension.spawner.SpawnerConfig.class,
            dev.restjack.draconicascension.enchanter.EnchanterConfig.class, // #422
            dev.restjack.draconicascension.celestial.CelestialConfig.class,
            dev.restjack.draconicascension.sensor.SensorConfig.class,
            dev.restjack.draconicascension.launchpad.LaunchConfig.class, // #357
            dev.restjack.draconicascension.elevator.ElevatorConfig.class, // #358
            dev.restjack.draconicascension.lance.LanceConfig.class, // #374
            dev.restjack.draconicascension.laserdrill.LaserDrillConfig.class, // #375
            dev.restjack.draconicascension.repair.RepairConfig.class, // #421
            dev.restjack.draconicascension.disenchanter.DisenchanterConfig.class, // #499
            dev.restjack.draconicascension.shield.ShieldConfig.class, // #500
            dev.restjack.draconicascension.quarry.QuarryConfig.class, // #511
            dev.restjack.draconicascension.chrono.ChronoConfig.class, // #512
            dev.restjack.draconicascension.companion.CompanionConfig.class, // #613
            dev.restjack.draconicascension.weave.WeaveConfig.class,
            dev.restjack.draconicascension.tank.TankConfig.class,
            dev.restjack.draconicascension.nexus.NexusConfig.class, // #12
            dev.restjack.draconicascension.drakegear.DrakeConfig.class,
            dev.restjack.draconicascension.scythe.ScytheConfig.class,
            dev.restjack.draconicascension.soulbound.Soulbound.class,
            dev.restjack.draconicascension.respawn.GuardianRespawn.class);

    /** Client file, in file order. */
    public static final ModConfigSpec CLIENT = build(ConfigBuilders.CLIENT,
            ScreenConfig.class,
            dev.restjack.draconicascension.vault.VaultClientConfig.class,
            dev.restjack.draconicascension.picture.PictureConfig.class,
            LookConfig.class,
            UnitConfig.class); // #301

    /** Loads each class (its static code adds its section to the builder), then builds the file. */
    private static ModConfigSpec build(ModConfigSpec.Builder builder, Class<?>... parts) {
        for (Class<?> c : parts) {
            try {
                Class.forName(c.getName(), true, c.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
        return builder.build();
    }

    /** Moves old files in, then registers the three files. Called first thing in the mod's constructor. */
    public static void register(ModContainer container, IEventBus modBus) {
        Path configDir = FMLPaths.CONFIGDIR.get();
        List<String> errors = new ArrayList<>();
        log(ConfigMove.moveAll(configDir, FMLPaths.GAMEDIR.get().resolve(FMLConfig.defaultConfigPath()), errors), errors, configDir);
        container.registerConfig(ModConfig.Type.COMMON, COMMON, "draconicascension-common.toml");
        container.registerConfig(ModConfig.Type.SERVER, SERVER, "draconicascension-server.toml");
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT, "draconicascension-client.toml");
        // before the features' own listeners, so they read the moved values
        modBus.addListener(EventPriority.HIGHEST, ModConfigEvent.Loading.class, ConfigFiles::onLoading);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ConfigFiles::onAboutToStart);
    }

    private static void log(List<ConfigMove.Result> results, List<String> errors, Path configDir) {
        for (ConfigMove.Result r : results)
            if (r.moved())
                DraconicAscension.LOG.info("Config: moved {} values from {} into {} (old files renamed to *{})", r.values().size(),
                        String.join(", ", r.files()), configDir.relativize(r.file()), ConfigMove.MOVED);
        for (String e : errors) DraconicAscension.LOG.error("Config: could not move the old config files into {}; they stay as they are", e);
    }

    /**
     * A world's own server-config overrides ({@code <world>/serverconfig/}, NeoForge reads a file there instead of the
     * one in config/): old DA files there move into a {@code draconicascension-server.toml} there, and this run uses
     * their values straight away.
     */
    private static void onLoading(ModConfigEvent.Loading e) {
        if (e.getConfig().getSpec() == COMMON) migrateCommon(e.getConfig());
        if (e.getConfig().getSpec() != SERVER) return;
        serverConfig = e.getConfig();
        migrateServer(e.getConfig());
        migrateRepair(e.getConfig()); // #602
        migrateLaserLink(e.getConfig()); // #608
        var server = ServerLifecycleHooks.getCurrentServer();
        var loaded = e.getConfig().getLoadedConfig();
        if (server == null || loaded == null) return;
        Path worldDir = server.getWorldPath(new LevelResource("serverconfig"));
        try {
            if (Files.isSameFile(worldDir, FMLPaths.CONFIGDIR.get())) return;
        } catch (IOException ex) {
            return; // no world folder: nothing to move
        }
        try {
            ConfigMove.Result r = moveWorld(worldDir, loaded.config(), SERVER);
            if (!r.moved()) return;
            DraconicAscension.LOG.info("Config: moved {} world values from {} into {} (old files renamed to *{})", r.values().size(),
                    String.join(", ", r.files()), r.file(), ConfigMove.MOVED);
            if (!sameFile(e.getConfig().getFullPath(), r.file())) reopenIn = worldDir;
            SERVER.afterReload();
        } catch (IOException | RuntimeException ex) {
            DraconicAscension.LOG.error("Config: could not move the world's old config files in {}; they stay as they are", worldDir, ex);
        }
    }

    /**
     * The common file's one-time updates ({@link FeatureMigration}): a file from before 1.11.0 gets the 14 features that
     * were off by default switched on, and its new version saved, so this runs once. The common file loads right after
     * the mods are built, long before recipes load, and this listener runs before the features' own, so recipes and
     * features see the new values on this first start; no /reload or restart is needed.
     */
    private static void migrateCommon(ModConfig mc) {
        var loaded = mc.getLoadedConfig();
        if (loaded == null) return;
        try {
            FeatureMigration.Result r = migrateFile(loaded.config());
            if (r == null) return;
            COMMON.afterReload(); // drop the values read before the update
            loaded.save();
            if (!r.switchedOn().isEmpty()) DraconicAscension.LOG.info(FeatureMigration.logLine(r));
        } catch (RuntimeException ex) {
            DraconicAscension.LOG.error("Config: could not update {} to config version {}; it stays as it is", mc.getFileName(), FeatureMigration.CURRENT, ex);
        }
    }

    /**
     * #572: the server file's one-time update ({@link dev.restjack.draconicascension.quarry.QuarrySpeedMigration}): Crystal
     * Quarry speeds still at the old defaults move to the new ones, and the section's version is saved, so this runs once.
     * This listener runs before the quarry's own, so the quarry reads the new values straight away.
     */
    private static void migrateServer(ModConfig mc) {
        var loaded = mc.getLoadedConfig();
        if (loaded == null) return;
        try {
            var r = migrateServerFile(loaded.config());
            if (r == null) return;
            SERVER.afterReload();
            loaded.save();
            if (!r.changed().isEmpty()) DraconicAscension.LOG.info(dev.restjack.draconicascension.quarry.QuarrySpeedMigration.logLine(r));
        } catch (RuntimeException ex) {
            DraconicAscension.LOG.error("Config: could not update the Crystal Quarry speeds in {}; they stay as they are", mc.getFileName(), ex);
        }
    }

    /**
     * #602: the server file's Repair Station tier rules ({@link dev.restjack.draconicascension.repair.RepairRulesMigration}):
     * rules still exactly at the old default (no Drake) move to the new default once, and the section's version is saved.
     * This listener runs before the station's own, so it reads the new rules straight away.
     */
    private static void migrateRepair(ModConfig mc) {
        var loaded = mc.getLoadedConfig();
        if (loaded == null) return;
        try {
            var r = migrateRepairFile(loaded.config());
            if (r == null) return;
            SERVER.afterReload();
            loaded.save();
            if (r.changed()) DraconicAscension.LOG.info(dev.restjack.draconicascension.repair.RepairRulesMigration.logLine());
        } catch (RuntimeException ex) {
            DraconicAscension.LOG.error("Config: could not update the Repair Station tier rules in {}; they stay as they are", mc.getFileName(), ex);
        }
    }

    /**
     * #608 round 2: the server file's Laser Drill Rift Link ranges ({@link dev.restjack.draconicascension.laserdrill.LaserLinkMigration}):
     * each tier's linkRange still at its old default moves to 0 (no limit) once, a range an owner set keeps its tier in its
     * own dimension (#640), a tier with linkVaultAnywhere off keeps its range (#641), and the section's version is saved.
     * This listener runs before the drill's own, so it reads the new values straight away.
     */
    private static void migrateLaserLink(ModConfig mc) {
        var loaded = mc.getLoadedConfig();
        if (loaded == null) return;
        try {
            var r = migrateLaserLinkFile(loaded.config());
            if (r == null) return;
            SERVER.afterReload();
            loaded.save();
            if (r.changed()) DraconicAscension.LOG.info(dev.restjack.draconicascension.laserdrill.LaserLinkMigration.logLine(r));
        } catch (RuntimeException ex) {
            DraconicAscension.LOG.error("Config: could not update the Laser Drill Rift Link ranges in {}; they stay as they are", mc.getFileName(), ex);
        }
    }

    /** #608 round 2: runs the Rift Link range update on a loaded server file. Null when it was already current (nothing written). */
    public static dev.restjack.draconicascension.laserdrill.LaserLinkMigration.Result migrateLaserLinkFile(CommentedConfig file) {
        String sec = "laserDrill";
        int version = dev.restjack.draconicascension.laserdrill.LaserLinkMigration.version(
                file.get(List.of(sec, dev.restjack.draconicascension.laserdrill.LaserLinkMigration.VERSION_KEY)));
        if (version >= dev.restjack.draconicascension.laserdrill.LaserLinkMigration.CURRENT) return null;
        Map<String, Object> ranges = new java.util.LinkedHashMap<>(), dims = new java.util.LinkedHashMap<>(), vault = new java.util.LinkedHashMap<>();
        for (String tier : dev.restjack.draconicascension.laserdrill.LaserDrillMath.TIER_NAMES) {
            ranges.put(tier, file.get(List.of(sec, tier, "linkRange")));
            dims.put(tier, file.get(List.of(sec, tier, "linkDimensions")));
            vault.put(tier, file.get(List.of(sec, tier, "linkVaultAnywhere"))); // #641
        }
        var r = dev.restjack.draconicascension.laserdrill.LaserLinkMigration.migrate(version, ranges, dims, vault);
        for (String tier : r.ranges()) file.set(List.of(sec, tier, "linkRange"), ranges.get(tier));
        for (String tier : r.dimensions()) file.set(List.of(sec, tier, "linkDimensions"), dims.get(tier));
        file.set(List.of(sec, dev.restjack.draconicascension.laserdrill.LaserLinkMigration.VERSION_KEY), r.version());
        return r;
    }

    /** #602: runs the tier rule update on a loaded server file. Null when it was already current (nothing written). */
    public static dev.restjack.draconicascension.repair.RepairRulesMigration.Result migrateRepairFile(CommentedConfig file) {
        String sec = "repairStation";
        int version = dev.restjack.draconicascension.repair.RepairRulesMigration.version(
                file.get(List.of(sec, dev.restjack.draconicascension.repair.RepairRulesMigration.VERSION_KEY)));
        if (version >= dev.restjack.draconicascension.repair.RepairRulesMigration.CURRENT) return null;
        var r = dev.restjack.draconicascension.repair.RepairRulesMigration.migrate(version, file.get(List.of(sec, "tierRules")));
        if (r.changed()) file.set(List.of(sec, "tierRules"), new ArrayList<>(r.newRules()));
        file.set(List.of(sec, dev.restjack.draconicascension.repair.RepairRulesMigration.VERSION_KEY), r.version());
        return r;
    }

    /** #572: runs the speed update on a loaded server file. Null when it was already current (nothing written). */
    public static dev.restjack.draconicascension.quarry.QuarrySpeedMigration.Result migrateServerFile(CommentedConfig file) {
        String q = "crystalQuarry";
        int version = dev.restjack.draconicascension.quarry.QuarrySpeedMigration.version(
                file.get(List.of(q, dev.restjack.draconicascension.quarry.QuarrySpeedMigration.VERSION_KEY)));
        if (version >= dev.restjack.draconicascension.quarry.QuarrySpeedMigration.CURRENT) return null;
        Map<String, Object> speeds = new java.util.LinkedHashMap<>();
        for (String tier : dev.restjack.draconicascension.quarry.QuarryMath.TIER_NAMES) speeds.put(tier, file.get(List.of(q, tier, "blocksPerSecond")));
        var r = dev.restjack.draconicascension.quarry.QuarrySpeedMigration.migrate(version, speeds);
        for (String tier : r.changed()) file.set(List.of(q, tier, "blocksPerSecond"), speeds.get(tier));
        file.set(List.of(q, dev.restjack.draconicascension.quarry.QuarrySpeedMigration.VERSION_KEY), r.version());
        return r;
    }

    /**
     * Runs {@link FeatureMigration#migrate} on a loaded common file and writes the switched values and the new version
     * into it. Null when the file was already current (nothing written, nothing to save).
     */
    public static FeatureMigration.Result migrateFile(CommentedConfig file) {
        int version = FeatureMigration.version(file.get(List.of(FeatureMigration.VERSION_KEY)));
        if (version >= FeatureMigration.CURRENT) return null;
        Map<String, Object> features = new java.util.LinkedHashMap<>();
        for (String key : FeatureMigration.ON_IN_V1) features.put(key, file.get(List.of("features", key)));
        FeatureMigration.Result r = FeatureMigration.migrate(version, features);
        for (String key : r.switchedOn()) file.set(List.of("features", key), Boolean.TRUE);
        file.set(List.of(FeatureMigration.VERSION_KEY), r.version());
        return r;
    }

    /** The server file's ModConfig, kept from its last Loading event (#165). */
    private static volatile ModConfig serverConfig;
    /** #165: the world's serverconfig/ folder to open the server file from once loading is done, or null. */
    private static volatile Path reopenIn;

    public static ModConfig serverConfig() {
        return serverConfig;
    }

    /**
     * #165: NeoForge opened the server file from config/ because the world had only old files when it loaded. Now
     * that the world has its own file, open that one, as NeoForge does from the next start. Without this an in-game
     * config change in this first session would save the world's values into config/ (every world's file), and an
     * edit of config/ would reload over them. Runs right after NeoForge loaded the server configs.
     */
    private static void onAboutToStart(net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) {
        Path dir = reopenIn;
        reopenIn = null;
        ModConfig mc = serverConfig;
        if (dir == null || mc == null) return;
        if (reopen(mc, FMLPaths.CONFIGDIR.get(), dir))
            DraconicAscension.LOG.info("Config: the server config now loads from and saves to {}", mc.getFullPath());
    }

    /**
     * Opens {@code mc} again from {@code worldDir} when it holds the file, else from {@code configDir}: the old file's
     * watcher goes, the new one is watched. NeoForge has no public call for one file, so this calls its own
     * ConfigTracker.openConfig. False (and the config stays as it was) when that fails.
     */
    public static boolean reopen(ModConfig mc, Path configDir, Path worldDir) {
        try {
            var open = net.neoforged.fml.config.ConfigTracker.class.getDeclaredMethod("openConfig", ModConfig.class, Path.class, Path.class);
            open.setAccessible(true);
            Path old = mc.getFullPath();
            if (old != null) com.electronwill.nightconfig.core.file.FileWatcher.defaultInstance().removeWatch(old);
            open.invoke(null, mc, configDir, worldDir);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            DraconicAscension.LOG.warn("Config: could not open {} from the world folder; restart before changing server settings in game", mc.getFileName(), ex);
            return false;
        }
    }

    /**
     * Moves a world folder's old server files into its own new server file (started from {@code live}, the loaded
     * config, when the world had none), and puts every value the spec accepts into {@code live}.
     */
    public static ConfigMove.Result moveWorld(Path worldDir, CommentedConfig live, ModConfigSpec spec) throws IOException {
        ConfigMove.Result r = ConfigMove.move(worldDir, ConfigMove.Target.SERVER, live);
        if (r.moved()) apply(r.values(), live, spec);
        return r;
    }

    private static boolean sameFile(Path a, Path b) {
        try {
            return a != null && Files.exists(a) && Files.isSameFile(a, b);
        } catch (IOException ex) {
            return false;
        }
    }

    /** Puts each value the spec knows and accepts into {@code config}; returns how many. */
    public static int apply(Map<List<String>, Object> values, CommentedConfig config, ModConfigSpec spec) {
        int n = 0;
        for (var v : values.entrySet()) {
            if (spec.getSpec().get(v.getKey()) instanceof ModConfigSpec.ValueSpec vs && vs.test(v.getValue())) {
                config.set(v.getKey(), v.getValue());
                n++;
            }
        }
        return n;
    }
}
