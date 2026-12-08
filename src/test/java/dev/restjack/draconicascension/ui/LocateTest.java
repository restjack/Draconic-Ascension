package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #91: one Locate on every screen. One time (30 s) that the lang lines repeat, the JourneyMap waypoint form, the word
 * "Locate" instead of Ping / Highlight, and every screen going through the shared part (no own timer or colour).
 */
class LocateTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Pattern OLD_WORDS = Pattern.compile("(?i)\\b(ping|pinging|highlight|highlighted|highlighting)\\b");

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void oneTimeForEveryScreen() {
        assertEquals(30, LocateWaypoint.SECONDS, "owner decision on #91: 30 s");
        assertEquals(600, LocateWaypoint.TICKS);
    }

    @Test
    void theSharedLinesSayTheSameTime() throws IOException {
        JsonObject l = lang();
        String s = LocateWaypoint.SECONDS + " s";
        for (String k : List.of(KeyHints.LOCATE, "ui.draconicascension.locate.info", "ui.draconicascension.locate.on")) {
            assertTrue(l.has(k), "missing " + k);
            assertTrue(l.get(k).getAsString().contains(s), k + " should say " + s);
        }
        for (String k : List.of(HINT_STOP, "ui.draconicascension.locate", "ui.draconicascension.locate.off", "ui.draconicascension.locate.chat"))
            assertTrue(l.has(k), "missing " + k);
    }

    /** {@link LocateButton#HINT_STOP}, copied: LocateButton is a client class and does not load in unit tests. */
    private static final String HINT_STOP = "ui.draconicascension.hint.locate_stop";

    @Test
    void hintStopKeyMatchesTheCode() throws IOException {
        String code = Files.readString(SRC.resolve("ui/LocateButton.java"));
        assertTrue(code.contains("\"" + HINT_STOP + "\""));
    }

    @Test
    void waypointInJourneyMapForm() {
        assertEquals("[name:\"Energy Core\", x:12, y:64, z:-30, dim:minecraft:overworld]",
                LocateWaypoint.text("Energy Core", 12, 64, -30, "minecraft:overworld"));
        assertEquals("[name:\"Locate\", x:0, y:1, z:2]", LocateWaypoint.text("", 0, 1, 2, ""));
        assertEquals("[name:\"My 'big' (base)\", x:0, y:1, z:2]", LocateWaypoint.text("My \"big\" [base]", 0, 1, 2, null),
                "a quote or bracket in the name would break the form");
    }

    /** STYLE-GUIDE word list: Ping / Highlight become Locate. */
    @Test
    void noOldWordsInTheLangFile() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang().entrySet())
            if (OLD_WORDS.matcher(e.getValue().getAsString()).find()) bad.add(e.getKey() + " = " + e.getValue().getAsString());
        assertTrue(bad.isEmpty(), "say Locate, not Ping / Highlight (#91): " + bad);
    }

    /** Every screen goes through LocateButton: no screen sets marks itself (own time or colour) or keeps the old class. */
    @Test
    void screensUseTheSharedPart() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                if (p.getParent().endsWith("ui")) continue;
                String text = Files.readString(p);
                if (text.contains("LocateMarks.set") || text.contains("LocateMarks.isOn") || text.contains("FieldHighlight") || text.contains("MonitorHighlight"))
                    bad.add(SRC.relativize(p).toString());
            }
        }
        assertEquals(List.of(), bad, "use LocateButton (#91)");
    }
}
