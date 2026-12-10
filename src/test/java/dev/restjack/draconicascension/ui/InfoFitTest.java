package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #204: Info windows size to their text ({@code SidePanel#info}), so the last paragraph is never cut. This checks the
 * wrap count the size comes from, and that the Field Crystal's Info text fits the smallest screen (240 px tall) in both
 * fonts (the pixel font cut its last paragraph before).
 */
class InfoFitTest {
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final ToIntFunction<String> TEN = s -> 10 * s.length();

    @Test
    void wrapCountsWholeWords() {
        assertEquals(1, TextTrim.lineCount(TEN, "", 50));
        assertEquals(1, TextTrim.lineCount(TEN, "ab cd", 50));
        assertEquals(2, TextTrim.lineCount(TEN, "abc def", 50));
        assertEquals(3, TextTrim.lineCount(TEN, "ab cd ef gh ij", 50));
        assertEquals(2, TextTrim.lineCount(TEN, "abcdefgh", 50), "a word longer than the line is broken");
    }

    /** The Field Crystal's Info paragraphs (the window is 240 wide: 232 px of text), as SidePanel lays them out. */
    @Test
    void fieldCrystalInfoFitsTheSmallestScreen() {
        List<String> paras = List.of(
                text("tooltip.draconicascension.field_crystal.what"),
                text("tooltip.draconicascension.field_crystal.how"),
                text("tooltip.draconicascension.field_crystal.stats").replace("%s", "1.2M"),
                text("screen.draconicascension.field_crystal.info.list"),
                text("screen.draconicascension.field_crystal.info.max"),
                text("screen.draconicascension.field_crystal.info.locate"),
                text("screen.draconicascension.field_crystal.info.life"));
        int room = 240 - SidePanel.TITLE - 12 - InfoHeight.GUIDE; // what a 240 px screen leaves before the Info window scrolls (#232), less the Guide row (#256)
        for (ToIntFunction<String> font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            int h = 0, gap = 0;
            for (String p : paras) {
                h += gap + 10 * TextTrim.lineCount(font, p, 232);
                gap = 3;
            }
            assertTrue(h <= room, "Field Crystal Info is " + h + " px, room " + room);
        }
    }

    private static String text(String key) {
        assertTrue(LANG.has(key), "missing " + key);
        return LANG.get(key).getAsString();
    }
}
