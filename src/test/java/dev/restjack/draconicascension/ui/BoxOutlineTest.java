package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #166: the box outline shows only while "Show area" is on. Opening a box screen alone draws nothing, no screen marks
 * itself open for the outline, and the Show area tooltips say so.
 */
class BoxOutlineTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final List<String> TIPS = List.of(
            "screen.draconicascension.field_crystal.toggle.area.info",
            "screen.draconicascension.rift_charger.toggle.area.info",
            "screen.draconicascension.rift_magnet.toggle.area.info",
            "screen.draconicascension.mob_grinder.show_area.info");

    @Test
    void shownOnlyWithShowArea() {
        assertTrue(BoxOutline.shown(true));
        assertFalse(BoxOutline.shown(false));
    }

    @Test
    void noScreenTurnsTheOutlineOn() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                if (Files.readString(p).contains("BoxOutline.screenOpen")) bad.add(p.getFileName().toString());
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void tooltipsMatchTheToggle() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : TIPS) {
            assertTrue(lang.has(key), key);
            String text = lang.get(key).getAsString();
            assertFalse(text.contains("screen is open"), key + ": " + text);
            assertTrue(text.startsWith("On: "), key + ": " + text);
        }
    }
}
