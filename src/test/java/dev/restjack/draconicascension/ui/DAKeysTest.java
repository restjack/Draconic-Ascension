package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #452: every DA hotkey has a clear name and the Draconic Ascension group in Controls, and no two DA hotkeys share a
 * default key. Reads the {@code new KeyMapping(...)} lines from the source, so a new key is checked without a client.
 */
class DAKeysTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    /** name, optional modifier, key (GLFW name, or {@code InputConstants.UNKNOWN} for unbound), category. */
    private static final Pattern KEY = Pattern.compile("new KeyMapping\\(\"(key\\.draconicascension\\.[a-z_]+)\"[^;]*?"
            + "(?:KeyModifier\\.([A-Z]+),\\s*)?InputConstants\\.Type\\.KEYSYM,\\s*(?:GLFW\\.GLFW_KEY_([A-Z0-9_]+)|InputConstants\\.UNKNOWN\\.getValue\\(\\)),"
            + "\\s*([A-Za-z.]+)\\)", Pattern.DOTALL);

    record Key(String name, String modifier, String key, String category, String file, String source) {}

    static List<Key> keys() throws IOException {
        List<Key> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p);
                Matcher m = KEY.matcher(text);
                while (m.find()) out.add(new Key(m.group(1), m.group(2) == null ? "NONE" : m.group(2),
                        m.group(3) == null ? "UNBOUND" : m.group(3), m.group(4), p.toString(), text));
                int all = text.split("new KeyMapping\\(\"key\\.draconicascension\\.", -1).length - 1;
                long found = out.stream().filter(k -> k.file().equals(p.toString())).count();
                assertEquals(all, found, p + ": a DA KeyMapping this test can't read; keep the one-line form");
            }
        }
        return out;
    }

    @Test
    void elevenKeysAllInTheDaGroup() throws IOException {
        List<Key> keys = keys();
        assertEquals(11, keys.size(), "DA hotkeys (update this test and the #452 table when one is added): " + keys.stream().map(Key::name).toList());
        for (Key k : keys) {
            boolean own = k.category().equals("CATEGORY") && k.source().matches("(?s).*\\bCATEGORY = [a-z.]*DAKeys\\.CATEGORY;.*");
            assertTrue(own || k.category().equals("DAKeys.CATEGORY"), k.name() + " is not in the Draconic Ascension group: " + k.category());
        }
    }

    @Test
    void everyNameAndTheGroupHaveALangLine() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Draconic Ascension", lang.get("key.category.draconicascension.main").getAsString());
        for (Key k : keys()) {
            assertTrue(lang.has(k.name()), k.name() + " has no lang line");
            String v = lang.get(k.name()).getAsString();
            // STYLE-GUIDE "Hotkeys": the thing it works on, a colon, then what it does ("Portal Tablet: open the tablet")
            assertTrue(v.matches("[A-Z][A-Za-z ]+: [a-z].+"), k.name() + " should read \"Thing: what it does\": " + v);
        }
    }

    @Test
    void noTwoKeysShareADefault() throws IOException {
        Map<String, String> seen = new HashMap<>();
        for (Key k : keys()) {
            if (k.key().equals("UNBOUND")) continue;
            String combo = k.modifier() + "+" + k.key();
            String old = seen.put(combo, k.name());
            assertNull(old, old + " and " + k.name() + " both default to " + combo);
        }
    }
}
