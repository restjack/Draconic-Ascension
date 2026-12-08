package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Issue #92: one set of flow words (STYLE-GUIDE.md, word list, "Flow"). Totals say Sent / Received, live rates
 * say In / Out. "Got" and "Recv" are gone, and a rate line (OP/t) never says sent, received or sending.
 */
class FlowWordsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Pattern OLD = Pattern.compile("(?i)\\b(got|recv)\\b");
    private static final Pattern TOTAL_WORDS = Pattern.compile("(?i)\\b(sent|received|sending|receiving)\\b");

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    @Test
    void noOldFlowWords() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang().entrySet())
            if (OLD.matcher(e.getValue().getAsString()).find()) bad.add(e.getKey() + " = " + e.getValue().getAsString());
        assertTrue(bad.isEmpty(), "\"Got\" / \"Recv\" go (use Received for a total, In / Out for a rate): " + bad);
    }

    @Test
    void ratesSayInAndOut() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang().entrySet()) {
            String v = e.getValue().getAsString();
            if (v.contains("OP/t") && TOTAL_WORDS.matcher(v).find()) bad.add(e.getKey() + " = " + v);
        }
        assertTrue(bad.isEmpty(), "a rate (OP/t) says In / Out, not sent / received: " + bad);
    }

    /** The Rift lines named in the issue, so a later edit can't bring the old pair back under another word. */
    @Test
    void riftFlowLines() throws IOException {
        JsonObject l = lang();
        assertEquals("Channel: in %s · out %s OP/t", l.get("jade.draconicascension.rift.flow").getAsString());
        assertEquals("Channel: in %s · out %s", l.get("screen.draconicascension.rift.flow.channel").getAsString());
        assertEquals("In", l.get("screen.draconicascension.rift.ncol.in").getAsString());
        assertEquals("Out", l.get("screen.draconicascension.rift.ncol.out").getAsString());
    }
}
