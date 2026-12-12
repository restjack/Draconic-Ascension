package dev.restjack.draconicascension;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.restjack.draconicascension.DraconicAscension.LOG;

/**
 * The Draconic Ascension pack's installer: our quest chapter, the Chaos Island spacing in Draconic's config, and our
 * retired KubeJS scripts. Runs once per game start from the mod constructor, which loads AFTER Draconic Evolution
 * (neoforge.mods.toml {@code ordering="AFTER"}; the Chaos Island patch lands in the file for the next start, and
 * {@link #applyDraconicRuntime} sets the live value at world start).
 * Managed files are overwritten whenever they differ from the copy inside this jar, so edit them here, not in game.
 * The previous version of each replaced file is kept in config/draconicascension/backup/.
 * <p>
 * Audit L33: off unless {@code packInstaller = true} in {@code config/draconicascension-startup.toml} (a STARTUP
 * config: NeoForge loads it as soon as it is registered, so the constructor can read it). Our pack ships that file;
 * an instance the pack set up before 1.8.0 gets it written once ({@link InstallFlag#migrate}). Anyone else using the
 * mod on its own keeps their quests, configs and scripts as they are.
 */
final class Installer {
    static final int CHAOS_ISLAND_SEPARATION = 2000; // fits the End world border on our server
    private static final Pattern CHAOS_LINE = Pattern.compile("(I:\"chaosIslandSeparation\"=)(-?\\d+)");
    /** Our old KubeJS versions of what this mod now does. Renamed, not deleted, so they can be put back. */
    private static final List<String> OLD_KUBEJS = List.of(
            "kubejs/startup_scripts/retrogen_hook.js",
            "kubejs/server_scripts/systems/retrogen.js",
            "kubejs/server_scripts/recipes/draconic_mystical_compat.js");
    private static final String OLD_KUBEJS_MARKER = "2026-11-25"; // in the header of all three; FTB's own scripts don't have it

    private Installer() {}

    private static final net.neoforged.neoforge.common.ModConfigSpec.Builder B = new net.neoforged.neoforge.common.ModConfigSpec.Builder();
    private static final net.neoforged.neoforge.common.ModConfigSpec.BooleanValue PACK_INSTALLER = B
            .comment("Draconic Ascension pack only: install our quest chapter, set Draconic's chaosIslandSeparation to 2000",
                    "and retire our old KubeJS scripts at every start. Leave false when using the mod on its own.",
                    "Read when the game starts: a change needs a game restart.")
            .gameRestart().define("packInstaller", false);
    private static final net.neoforged.neoforge.common.ModConfigSpec.BooleanValue QUEST_CHAPTER = B
            .comment("With FTB Quests: copy the Draconic Ascension Path quest chapter into config/ftbquests/quests/ once.",
                    "It is never overwritten, and once deleted it stays deleted. Not with packInstaller (the pack has its own chapter).",
                    "Off by default: set true to add the chapter. Read when the game starts: a change needs a game restart.")
            .gameRestart().define("questChapter", false);
    private static final net.neoforged.neoforge.common.ModConfigSpec SPEC = B.build();
    private static boolean enabled;

    /** The start-up file's spec, for {@code /da config} (#75). */
    static net.neoforged.neoforge.common.ModConfigSpec spec() {
        return SPEC;
    }

    /** Registers the startup config (writing it once for an older pack instance) and reads the flag. */
    static boolean setup(net.neoforged.fml.ModContainer container, Path gameDir, Path configDir) {
        Path toml = configDir.resolve(InstallFlag.FILE);
        boolean exists = Files.exists(toml);
        if (InstallFlag.migrate(exists, Files.isDirectory(configDir.resolve("draconicascension/backup")),
                Files.isRegularFile(configDir.resolve("ftbquests/quests/chapters/draconic_ascension.json5")))) {
            try {
                write(toml, InstallFlag.migratedToml().getBytes(StandardCharsets.UTF_8));
                LOG.info("Found an instance set up by the Draconic Ascension pack: wrote {} with packInstaller = true", InstallFlag.FILE);
            } catch (IOException e) {
                LOG.warn("Could not write {}; the pack installer stays off", InstallFlag.FILE, e);
            }
        }
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.STARTUP, SPEC, InstallFlag.FILE);
        enabled = PACK_INSTALLER.get();
        LOG.info("Pack installer {}", enabled ? "on (packInstaller = true)" : "off (packInstaller = false)");
        return enabled;
    }

    static void run(Path gameDir) {
        if (!enabled) return;
        try {
            installFiles(gameDir);
            patchDraconicConfig(gameDir.resolve("config/brandon3055/DraconicEvolution.cfg"));
            retireOldKubeJs(gameDir);
        } catch (IOException e) {
            LOG.error("Install step failed; the game still starts, but quests/config may be stale", e);
        }
    }

    /** Issue #445: the quest chapter for any pack with FTB Quests ({@link QuestChapter}); a failure never stops the game. */
    static void installQuestChapter(Path gameDir, boolean ftbQuests) {
        try {
            for (String rel : QuestChapter.install(gameDir, ftbQuests, enabled, QUEST_CHAPTER.get()))
                LOG.info("Installed quest file {}/{}", QuestChapter.QUEST_DIR, rel);
        } catch (IOException e) {
            LOG.warn("Could not copy the Draconic Ascension Path quest chapter", e);
        }
    }

    private static void installFiles(Path gameDir) throws IOException {
        String index = new String(resource("draconicascension/install.index"), StandardCharsets.UTF_8);
        int written = 0;
        for (String rel : index.split("\n")) {
            if (rel.isBlank()) continue;
            byte[] want = resource("draconicascension/install/" + rel);
            Path target = gameDir.resolve(rel);
            if (Files.isRegularFile(target) && Arrays.equals(Files.readAllBytes(target), want)) continue;
            if (Files.isRegularFile(target)) {
                Path backup = gameDir.resolve("config/draconicascension/backup").resolve(rel);
                Files.createDirectories(backup.getParent());
                Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
            }
            write(target, want);
            written++;
            LOG.info("Installed {}", rel);
        }
        LOG.info("Managed files: {} up to date, {} written", index.split("\n").length - written, written);
    }

    private static void patchDraconicConfig(Path cfg) throws IOException {
        // Missing on the very first start: Draconic writes its default, applyDraconicRuntime() covers that session.
        if (!Files.isRegularFile(cfg)) return;
        String text = Files.readString(cfg, StandardCharsets.UTF_8);
        Matcher m = CHAOS_LINE.matcher(text);
        if (!m.find() || m.group(2).equals(String.valueOf(CHAOS_ISLAND_SEPARATION))) return;
        write(cfg, m.replaceFirst("$1" + CHAOS_ISLAND_SEPARATION).getBytes(StandardCharsets.UTF_8));
        LOG.info("DraconicEvolution.cfg: chaosIslandSeparation {} -> {}", m.group(2), CHAOS_ISLAND_SEPARATION);
    }

    private static void retireOldKubeJs(Path gameDir) throws IOException {
        for (String rel : OLD_KUBEJS) {
            Path f = gameDir.resolve(rel);
            if (!Files.isRegularFile(f) || !Files.readString(f, StandardCharsets.UTF_8).contains(OLD_KUBEJS_MARKER)) continue;
            Files.move(f, f.resolveSibling(f.getFileName() + ".disabled-by-draconicascension"), StandardCopyOption.REPLACE_EXISTING);
            LOG.info("Disabled old KubeJS script {} (this mod does its job now)", rel);
        }
    }

    /** Belt and braces for the config patch: sets Draconic's live value in case it read the file first. */
    static void applyDraconicRuntime() {
        if (!enabled) return;
        try {
            Field f = Class.forName("com.brandon3055.draconicevolution.DEConfig").getField("chaosIslandSeparation");
            if (f.getInt(null) != CHAOS_ISLAND_SEPARATION) {
                LOG.info("Draconic chaosIslandSeparation {} -> {} (runtime)", f.getInt(null), CHAOS_ISLAND_SEPARATION);
                f.setInt(null, CHAOS_ISLAND_SEPARATION);
            }
        } catch (ClassNotFoundException e) {
            // Draconic Evolution not installed.
        } catch (ReflectiveOperationException e) {
            LOG.warn("Could not set Draconic chaosIslandSeparation", e);
        }
    }

    private static byte[] resource(String path) throws IOException {
        try (InputStream in = Installer.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IOException("missing in jar: " + path);
            return in.readAllBytes();
        }
    }

    private static void write(Path target, byte[] bytes) throws IOException {
        Files.createDirectories(target.getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".draconicascension-tmp");
        Files.write(tmp, bytes);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
