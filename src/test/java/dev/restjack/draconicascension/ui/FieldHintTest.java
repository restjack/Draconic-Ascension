package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #235: Brandon's Core draws a text field's hint (suggestion) with a shadow unless told not to, which smears it on the
 * light theme. Every DA field with a hint turns the shadow off: {@link FlatButton#flatten} (and so {@code field}) does it,
 * and a file that sets a hint on a field it made itself must do it too.
 */
class FieldHintTest {
    private static final Path FLAT = Path.of("src/main/java/dev/restjack/draconicascension/ui/FlatButton.java");
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");

    @Test
    void flattenDrawsTheHintSoft() throws IOException {
        String src = Files.readString(FLAT);
        int at = src.indexOf("TextField flatten(");
        String body = src.substring(at, src.indexOf("return tf;", at));
        assertTrue(body.contains("setSuggestionShadow(false)"), "flatten must turn the hint shadow off");
        assertTrue(body.contains("setSuggestionColour(FlatButton::hint)"), "flatten must give the hint the shared grey");
    }

    @Test
    void everyHintIsDrawnWithoutAShadow() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p);
                if (!src.contains(".setSuggestion(") || p.endsWith("FlatButton.java")) continue;
                int hints = count(src, ".setSuggestion("), soft = count(src, "setSuggestionShadow(false)");
                // a hint on a FlatButton field is soft already; fields made by hand need their own call
                boolean flat = src.contains("FlatButton.field(") || src.contains("FlatButton.flatten(");
                if (soft < hints && !flat) bad.add(MAIN.relativize(p).toString());
            }
        }
        assertEquals(List.of(), bad, "a field hint is drawn with Brandon's Core's shadow (#235): call setSuggestionShadow(false)");
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) n++;
        return n;
    }
}
