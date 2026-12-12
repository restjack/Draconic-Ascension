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
 * Draconic's box in both fonts, also with a long key name. #408: where the line sits, and that it is added on the
 * window's first draw (not at the init event, when Brandon's Core has not put Draconic's box in place yet).
 */
class DrillConfigHintTest {
    @Test
    void hintNamesTheKeyAndFits() throws IOException {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        assertTrue(lang.has(DrillConfigHint.KEY), "missing " + DrillConfigHint.KEY);
        String hint = lang.get(DrillConfigHint.KEY).getAsString();
        assertEquals(1, hint.split("%s", -1).length - 1, "one %s: the wheel's key");
        int room = ConfigHintLayout.BOX_W - 8; // a few pixels clear of the box's edges
        for (String key : new String[]{"V", "Right Control"}) {
            String line = String.format(hint, key);
            assertTrue(FontWidths.pixel(line) <= room, "pixel: \"" + line + "\" " + FontWidths.pixel(line) + " px, room " + room);
            assertTrue(FontWidths.smooth(line) <= room, "smooth: \"" + line + "\" " + FontWidths.smooth(line) + " px, room " + room);
        }
    }

    @Test
    void lineSitsJustAboveTheInventoryPart() {
        // simple view: the box (bottom 300) is taller than its inventory part, so the line is inside the box
        assertEquals(300 - ConfigHintLayout.INVENTORY_H - ConfigHintLayout.LINE, ConfigHintLayout.top(300, 200));
        // minimised view: the box is only its inventory part or less, so the line sits just above the box
        assertEquals(300 - 60 - ConfigHintLayout.LINE, ConfigHintLayout.top(300, 60));
        assertTrue(ConfigHintLayout.top(300, 60) < 300 - 60, "above the box's top");
    }

    @Test
    void boxIsFoundByItsWidth() {
        assertTrue(ConfigHintLayout.isBox(218));
        assertTrue(ConfigHintLayout.isBox(218.4));
        assertFalse(ConfigHintLayout.isBox(176));
        assertFalse(ConfigHintLayout.isBox(0));
    }

    /** #408: the box is looked for on the first draw (a FirstDraw hook), never in the init listener itself. */
    @Test
    void builtOnTheFirstDraw() throws IOException {
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/laserdrill/client/DrillConfigHint.java"));
        assertTrue(src.contains("new FirstDraw(root, DrillConfigHint.class, () -> build(root, menu))"), "the init adds a first-draw hook");
        String attach = src.substring(src.indexOf("public static boolean attach("), src.indexOf("private static void build("));
        assertFalse(attach.contains("getChildren()"), "attach (the init) must not search the root's children: they are still queued");
        String build = src.substring(src.indexOf("private static void build("));
        assertTrue(build.contains("removeOld(root);"), "the build takes out an older line first, so a resize leaves one line");
    }
}
