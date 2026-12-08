package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #113: the Crystal Network Monitor (block id {@code crystal_catalyst}) is the one place that reads a crystal network,
 * shows rates in OP/t only, and keeps its id while its shown name changed.
 */
class NetworkMonitorFilesTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path CAT = SRC.resolve("catalyst");

    /** One network view: only the Monitor's tile walks a network; other views read its snapshot. */
    @Test
    void onlyTheMonitorWalksANetwork() throws IOException {
        List<String> callers = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (p.getFileName().toString().equals("CatalystWalk.java")) continue;
                if (Files.readString(p).contains("CatalystWalk.walk(")) callers.add(SRC.relativize(p).toString());
            }
        }
        assertEquals(List.of("catalyst/CatalystTile.java"), callers.stream().map(c -> c.replace('\\', '/')).toList(),
                "only the Monitor's tile walks a crystal network (STYLE-GUIDE, \"Crystal networks\")");
    }

    /** Owner, #113: the OP/s toggle is gone; rates are OP/t. */
    @Test
    void ratesAreOpPerTickOnly() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(CAT)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String text = Files.readString(p);
                if (text.contains("OP/s") || text.contains("perSecond")) bad.add(CAT.relativize(p).toString());
            }
        }
        assertTrue(bad.isEmpty(), "OP/s or a unit toggle in: " + bad);
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String k : new String[]{"toggle.unit", "toggle.unit.info", "msg.unit"})
            assertFalse(lang.has("screen.draconicascension.crystal_catalyst." + k), "unit toggle key came back: " + k);
    }

    /** Shown name only: the lang says the new name, the ids stay. */
    @Test
    void renamedButSameId() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Crystal Network Monitor", lang.get("block.draconicascension.crystal_catalyst").getAsString());
        assertEquals("Crystal Network Monitor", lang.get("screen.draconicascension.crystal_catalyst").getAsString());
        assertEquals("crystal_catalyst", Catalyst.NAME, "the block id stays (owner rule 5)");
        String reg = Files.readString(CAT.resolve("Catalyst.java"));
        assertTrue(reg.contains("\"crystal_catalyst_settings\""), "the saved-settings component id stays");
        String tile = Files.readString(CAT.resolve("CatalystTile.java"));
        for (String tag : new String[]{"\"cc_red\"", "\"cc_owner\"", "\"cc_owner_name\"", "\"red\""})
            assertTrue(tile.contains(tag), "saved tag " + tag + " stays");
    }

    /** Jade shows the Monitor with the screen's lines (#105, #113). */
    @Test
    void jadeShowsTheScreensLines() throws IOException {
        String dajade = Files.readString(SRC.resolve("compat/DAJade.java"));
        assertTrue(dajade.contains("DAJadeCatalyst.register(") && dajade.contains("DAJadeCatalyst.registerClient("), "DAJadeCatalyst is registered");
        String jade = Files.readString(SRC.resolve("compat/DAJadeCatalyst.java"));
        for (String s : new String[]{"CatalystLogic.countKey(", "\"sum.head\"", "\"sum.no_link\"", "\"sum.red\"", "CatalystLogic.statusState(", "JadeLines.stored(", "JadeLines.flow("})
            assertTrue(jade.contains(s), "DAJadeCatalyst uses " + s);
        String screen = Files.readString(CAT.resolve("client/CatalystScreen.java"));
        assertTrue(screen.contains("CatalystLogic.statusState(") && screen.contains("CatalystLogic.countKey("), "the screen uses the same status rule");
    }

    /** "1 warning", "1 crystal", "1 machine" (#159, #160): a count of one picks the singular key, the rest the plural. */
    @Test
    void oneIsSingular() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String p = "screen.draconicascension.crystal_catalyst.";
        assertEquals("%s · %s · %s", lang.get(p + "sum.head").getAsString());
        String[][] words = {{"crystals", "crystal"}, {"machines", "machine"}, {"warnings", "warning"}};
        for (String[] w : words) {
            assertEquals("sum." + w[0] + "_one", CatalystLogic.countKey(w[0], 1));
            assertEquals("sum." + w[0], CatalystLogic.countKey(w[0], 0));
            assertEquals("sum." + w[0], CatalystLogic.countKey(w[0], 2));
            assertEquals("%s " + w[1], lang.get(p + "sum." + w[0] + "_one").getAsString(), "singular " + w[1]);
            assertEquals("%s " + w[0], lang.get(p + "sum." + w[0]).getAsString(), "plural " + w[0]);
        }
    }
}
