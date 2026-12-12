package dev.restjack.draconicascension.laserdrill.client;

import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #395: the "More drill settings: hold V" line added to Draconic's item config screen names the wheel's key and fits
 * Draconic's box in both fonts, also with a long key name.
 */
class DrillConfigHintTest {
    @Test
    void hintNamesTheKeyAndFits() throws IOException {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        assertTrue(lang.has(DrillConfigHint.KEY), "missing " + DrillConfigHint.KEY);
        String hint = lang.get(DrillConfigHint.KEY).getAsString();
        assertEquals(1, hint.split("%s", -1).length - 1, "one %s: the wheel's key");
        int room = DrillConfigHint.BOX_W - 8; // a few pixels clear of the box's edges
        for (String key : new String[]{"V", "Right Control"}) {
            String line = String.format(hint, key);
            assertTrue(FontWidths.pixel(line) <= room, "pixel: \"" + line + "\" " + FontWidths.pixel(line) + " px, room " + room);
            assertTrue(FontWidths.smooth(line) <= room, "smooth: \"" + line + "\" " + FontWidths.smooth(line) + " px, room " + room);
        }
    }
}
