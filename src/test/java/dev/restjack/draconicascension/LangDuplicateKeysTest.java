package dev.restjack.draconicascension;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #533: no lang file names a key twice. A JSON object with a key twice still loads, and the later value wins without a
 * word (the Setup page's Fill tooltip showed the Restore button's text that way).
 */
class LangDuplicateKeysTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets");

    /** The keys of a flat lang object that appear more than once, in file order. */
    static List<String> duplicates(String json) throws IOException {
        List<String> twice = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try (JsonReader r = new JsonReader(new StringReader(json))) {
            r.beginObject();
            while (r.hasNext()) {
                String k = r.nextName();
                if (!seen.add(k)) twice.add(k);
                if (r.peek() == JsonToken.STRING) r.nextString();
                else r.skipValue();
            }
            r.endObject();
        }
        return twice;
    }

    @Test
    void findsAKeyTwice() throws IOException {
        assertEquals(List.of("a"), duplicates("{\"a\": \"1\", \"b\": \"2\", \"a\": \"3\"}"));
        assertEquals(List.of(), duplicates("{\"a\": \"1\", \"b\": \"2\"}"));
    }

    @Test
    void noLangFileHasAKeyTwice() throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.walk(ASSETS)) {
            files = s.filter(p -> p.getParent() != null && p.getParent().getFileName().toString().equals("lang") && p.toString().endsWith(".json"))
                    .sorted().toList();
        }
        assertFalse(files.isEmpty(), "no lang files found");
        List<String> bad = new ArrayList<>();
        for (Path p : files) for (String k : duplicates(Files.readString(p))) bad.add(ASSETS.relativize(p) + ": " + k);
        assertTrue(bad.isEmpty(), "keys named twice:\n" + String.join("\n", bad));
    }
}
