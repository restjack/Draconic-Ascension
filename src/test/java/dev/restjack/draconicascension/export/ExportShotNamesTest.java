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
 * and listed in docs/EXPORTS.md.
 */
class ExportShotNamesTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path EXPORT = SRC.resolve("dev/restjack/draconicascension/monitor/client/ScreenExport.java");
    private static final Pattern SHOT = Pattern.compile("Shot\\(\"([a-z0-9_]+)\",");
    /** #296: a typed mob id, the Vault remote page's title row, and the Weave I/O (asked by #285; its Energy tab #327); #227: Soul Spawner. */
    static final List<String> ADDED = List.of("mob_grinder_filter_ids", "rift_vault_remote_title", "weave_io_items", "weave_io_redstone",
            "weave_io_energy", "soul_spawner_running", "soul_spawner_capped", "soul_spawner_no_power", // #227: the Soul Spawner screen
            "soul_spawner_upgrades", // #313: its upgrade cards
            "weave_io_settings_designs", "weave_io_saved_designs", "weave_design_card_icons"); // #351: the Weave Design Card (#318)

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
    void theAddedShotsAreThereAndDocumented() throws IOException {
        Map<String, String> all = shots();
        String doc = read(Path.of("docs/EXPORTS.md"));
        for (String name : ADDED) {
            assertTrue(all.containsKey(name), name + " is in the shot list");
            assertTrue(doc.contains("`" + name + "`"), name + " is in docs/EXPORTS.md");
        }
    }
}
