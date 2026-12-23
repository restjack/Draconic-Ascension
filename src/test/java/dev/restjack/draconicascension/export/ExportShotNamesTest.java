package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #296: the screen export's shot list (read from the sources, since the shot classes need the game). Every shot named
 * in full is named once, sits in a class {@code ScreenExport} loads, and the shots added for single checks are there
 * and listed in docs/EXPORTS.md. #390: every screen class has a shot (the Laser Drill's screens had none), unless
 * {@link #NO_SHOT} says why not. #391: the channel pick page has its shots now.
 */
class ExportShotNamesTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path EXPORT = SRC.resolve("dev/restjack/draconicascension/monitor/client/ScreenExport.java");
    private static final Pattern SHOT = Pattern.compile("Shot\\(\"([a-z0-9_]+)\",");
    /** #296: a typed mob id, the Vault remote page's title row, and the Weave I/O (asked by #285; its Energy tab #327); #227: Soul Spawner. */
    static final List<String> ADDED = List.of("mob_grinder_filter_ids", "rift_vault_remote_title", "weave_io_items", "weave_io_redstone",
            "weave_io_energy", "soul_spawner_running", "soul_spawner_capped", "soul_spawner_no_power", // #227: the Soul Spawner screen
            "soul_spawner_upgrades", // #313: its upgrade cards
            "weave_io_settings_designs", "weave_io_saved_designs", "weave_design_card_icons", // #351: the Weave Design Card (#318)
            "laser_filter", "laser_filter_settings", "laser_filter_info", "laser_filter_no_module", // #390: the Laser Drill (#375)
            "laser_strip_dig", "laser_strip_items", "laser_strip_sound", // #473: the settings strip (it replaced the V wheel)
            "laser_strip_dig_no_modules", "laser_strip_modules_none",
            "laser_strip_modules", "laser_strip_modules_chaotic", // #400: the Modules tab
            "laser_strip_items_off", // #404: modules switched off, their tiles dimmed
            "laser_strip_modules_creative", "laser_module_guide_creative", // #401: the Creative Laser Drill
            "laser_config_hint", "laser_config_hint_no_modules", // #408: the drill's C-screen line on first open
            "de_tool_config", "de_tool_modules", "de_dislocator", // #409: Draconic Evolution's item screens
            "channel_picker", "channel_picker_empty", // #391: the shared channel pick page
            "enchanter_chaotic", "enchanter_merge", "enchanter_empty", // #422: the Draconic Enchanter
            "repair_station_empty", // #421: the Repair Station with nothing in the slot
            "chaos_lance_icons", // #428: the Chaos Lance icons, the Creative one too
            "repair_station_passed", "repair_station_sides", // #436: a refused item passed on, the pipe sides
            "enchanter_picker", "enchanter_picker_search", // #433: the Enchanter's drop-down list
            "enchanter_working", "enchanter_library", "enchanter_library_fits", // #434: paying over time, the library view
            "enchanter_jobs", "enchanter_jobs_add", "enchanter_sides", "enchanter_auto", // #465: the Enchanter's automation (#435)
            "laser_strip_restore", "laser_strip_restore_chaotic", "laser_strip_restore_store", // #467: the Restore tab (#437, #438)
            "laser_strip_restore_creative", // #471: Restore off on the Creative drill
            "laser_strip_restore_plan", // #478: Restore's preview, short of blocks
            "compact_generator_control", "compact_generator_control_waiting", // #482: the Control panel open, the red Control tab
            "weave_tap", // #491: the Weave Tap, its Control tab
            "disenchanter_empty", "disenchanter_picker", "disenchanter_sides", // #499: the Disenchanter
            "disenchanter_book_split", "disenchanter_drop", "disenchanter_split_picker", // #499 step 2: modes and books
            "disenchanter_filter", // #499 step 3: the block's filter and Feed Enchanter
            "shield_settings", "shield_settings_custom", // #506: the Shield Gauntlet's settings screen
            "quarry_idle", "quarry_running", "quarry_output_full", "quarry_not_formed", "quarry_creative", // #511: the Quarry Controller
            "quarry_box", "quarry_box_flatten", "quarry_tunnel", "quarry_tunnel_short", "quarry_queue", "quarry_forgotten", // #511 part 2
            "quarry_modules", "quarry_modules_creative", // #511 part 4a
            "quarry_finds", "quarry_options", // #511 part 5; #535: the Finds list and the Quarry settings window
            "quarry_control", "quarry_redstone", // #515: the Control panel and the red Control tab
            "quarry_restore", "quarry_sides", // #517: the Restore and Sides tabs
            "quarry_restore_no_module", "quarry_filling", // #527 redesign: the Restore tab without the module, the Jobs tab filling
            "quarry_jobs_card_tip", "quarry_jobs_next_tip", // #582: the Jobs card's tooltip with the ore report, an Up next row's tooltip
            "chrono_running", "chrono_no_power", "chrono_idle", "chrono_creative", "chrono_settings", "chrono_info", // #512: the Chrono Crystal
            "crystal_companion_role", "crystal_companion_farmer", "crystal_companion_crops", "crystal_companion_filter",
            "crystal_companion_behaviour", "crystal_companion_look", "crystal_companion_info", "crystal_companion_settings",
            "crystal_companion_info_window"); // #671: the Crystal Companion's screen
    /** #409: the export's Draconic Evolution shots: only DeShots makes de_ shots, so {@code --only de_} takes them alone. */
    private static final String DE_SHOTS = "dev.restjack.draconicascension.export.client.DeShots";
    /**
     * #390: screen classes with no shot of their own, and why. Every other screen class (a Brandon's Core screen
     * provider or screen) must be named in a file that makes shots, so a new screen is not left out of the export.
     */
    static final Map<String, String> NO_SHOT = Map.of(
            "GadgetView", "the shared base of the gadget screens; each gadget screen has its own shots",
            "DaContainerScreen", "the shared base of the container screens",
            "MonitorGuiBase", "the building blocks of the Monitor screen (#657); CoreMonitorGui has the shots");
    private static final Pattern SCREEN = Pattern.compile(
            "class (\\w+)[^{]*\\b(?:extends (?:ContainerGuiProvider|DaScreen|DaContainerScreen|ModularGuiScreen|ModularGuiContainer)|implements GuiProvider)\\b");

    private static String read(Path p) {
        try {
            return Files.readString(p);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Shot name to the class (dotted) that makes it. */
    private static Map<String, String> shots() throws IOException {
        Map<String, String> out = new HashMap<>();
        List<Path> files;
        try (Stream<Path> all = Files.walk(SRC)) {
            files = all.filter(p -> p.toString().endsWith(".java")).toList();
        }
        for (Path p : files) {
            String cls = SRC.relativize(p).toString().replace('\\', '/').replace('/', '.').replaceAll("\\.java$", "");
            Matcher m = SHOT.matcher(read(p));
            while (m.find()) {
                String before = out.put(m.group(1), cls);
                assertNull(before, "shot " + m.group(1) + " named twice: " + before + ", " + cls);
            }
        }
        return out;
    }

    @Test
    void everyShotComesFromALoadedSource() throws IOException {
        String export = read(EXPORT);
        String self = "dev.restjack.draconicascension.monitor.client.ScreenExport";
        shots().forEach((name, cls) -> assertTrue(cls.equals(self) || export.contains("\"" + cls + "\""),
                name + " is made in " + cls + ", which is not in ScreenExport.SOURCES"));
    }

    @Test
    void everyScreenHasAShot() throws IOException {
        List<Path> files;
        try (Stream<Path> all = Files.walk(SRC)) {
            files = all.filter(p -> p.toString().endsWith(".java")).toList();
        }
        // the files ScreenExport loads shots from (its SOURCES), and ScreenExport itself
        String export = read(EXPORT);
        StringBuilder shotSources = new StringBuilder(export);
        Matcher src = Pattern.compile("\"(dev\\.restjack\\.draconicascension\\.[\\w.]+)\"").matcher(export);
        while (src.find()) {
            Path p = SRC.resolve(src.group(1).replace('.', '/') + ".java");
            if (Files.exists(p)) shotSources.append('\n').append(read(p));
        }
        String made = shotSources.toString();
        List<String> missing = new java.util.ArrayList<>();
        int screens = 0;
        for (Path p : files) {
            Matcher m = SCREEN.matcher(read(p));
            while (m.find()) {
                screens++;
                String cls = m.group(1);
                if (NO_SHOT.containsKey(cls)) continue;
                if (!Pattern.compile("\\b" + cls + "\\b").matcher(made).find()) missing.add(cls + " (" + SRC.relativize(p) + ")");
            }
        }
        assertTrue(screens > 20, "screen classes found: " + screens);
        assertTrue(missing.isEmpty(), "screens with no export shot (add shots, or a reason to NO_SHOT): " + missing);
    }

    @Test
    void deShotsHaveThePrefix() throws IOException {
        Map<String, String> all = shots();
        List<String> de = new java.util.ArrayList<>();
        all.forEach((name, cls) -> {
            if (cls.equals(DE_SHOTS)) {
                assertTrue(name.startsWith("de_"), name + " (a Draconic Evolution shot) starts with de_");
                de.add(name);
            } else {
                assertFalse(name.startsWith("de_"), name + " starts with de_ but is made in " + cls + ", not " + DE_SHOTS);
            }
        });
        assertEquals(3, de.size(), "DE item shots: " + de);
    }

    @Test
    void theAddedShotsAreThereAndDocumented() throws IOException {
        Map<String, String> all = shots();
        String doc = read(Path.of("docs/EXPORTS.md"));
        for (String name : ADDED) {
            assertTrue(all.containsKey(name), name + " is in the shot list");
            assertTrue(doc.contains("`" + name + "`"), name + " is in docs/EXPORTS.md");
        }
    }
}
