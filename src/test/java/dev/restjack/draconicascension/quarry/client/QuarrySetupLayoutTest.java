package dev.restjack.draconicascension.quarry.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #538: the Setup page ({@link QuarrySetupLayout}, with the screen's own numbers): every shape starts with Shape and
 * Where and ends with Show area, its estimate stays above the Start row, and the row names, the Quick shape names and
 * Mark fit their room in both fonts.
 */
class QuarrySetupLayoutTest {
    private static final String P = "screen.draconicascension.quarry.";
    /** A flat button keeps 3 px a side for its word. */
    private static final int BUTTON_PAD = 6;
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String lang(String key) {
        assertTrue(LANG.has(P + key), "missing " + P + key);
        return LANG.get(P + key).getAsString();
    }

    @Test
    void everyShapeFitsAboveTheStartRow() {
        for (int m = 0; m < QuarryMath.MODES; m++) {
            List<QuarrySetupLayout.Row> rows = QuarrySetupLayout.rows(m);
            assertEquals(QuarrySetupLayout.Row.SHAPE, rows.getFirst(), "Shape first");
            assertEquals(QuarrySetupLayout.Row.WHERE, rows.get(1), "then Where");
            assertEquals(QuarrySetupLayout.Row.SHOW, rows.getLast(), "Show area last");
            assertEquals(rows.size(), rows.stream().distinct().count(), "each row once");
            int bottom = QuarrySetupLayout.bottom(m, QuarryScreen.PAGE_Y);
            assertTrue(bottom <= QuarryScreen.BUTTONS_Y - 1, QuarryMath.MODE_NAMES[m] + ": the estimate ends at " + bottom + ", the Start row is at "
                    + QuarryScreen.BUTTONS_Y);
        }
        assertEquals(-1, QuarrySetupLayout.y(QuarryMath.TUNNEL, QuarrySetupLayout.Row.MINE, QuarryScreen.PAGE_Y), "a Tunnel always digs");
        assertTrue(QuarrySetupLayout.y(QuarryMath.BOX, QuarrySetupLayout.Row.QUICK, QuarryScreen.PAGE_Y) > 0, "a Box has Quick shape");
        assertEquals(-1, QuarrySetupLayout.y(QuarryMath.FLAT, QuarrySetupLayout.Row.MINE, QuarryScreen.PAGE_Y), "a Flatten always digs and fills (#586)");
        assertTrue(QuarrySetupLayout.y(QuarryMath.FLAT, QuarrySetupLayout.Row.LEVEL, QuarryScreen.PAGE_Y) > 0, "a Flatten has Level at Y");
    }

    @Test
    void wordsFitInBothFonts() {
        List<String> bad = new ArrayList<>();
        int label = QuarryScreen.PILL_X - 4, quick = (QuarryScreen.CW - 8) / 3 - BUTTON_PAD, mark = QuarryScreen.CW - QuarryScreen.PILL_X - 100 - BUTTON_PAD;
        for (var font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            for (String k : new String[]{"mode", "where", "after", "length", "size", "tsize", "top", "floor", "ty", "mine", "level"})
                fit(bad, font, lang(k), label, "row name " + k);
            for (String n : QuarryMath.PRESET_NAMES) fit(bad, font, lang("preset." + n), quick, "Quick shape " + n);
            fit(bad, font, lang("mark"), mark, "Mark");
            // #586: four shapes in the Shape strip (each part as wide as its word and a pad each side)
            StringBuilder shapes = new StringBuilder();
            int strip = 0;
            for (String n : QuarryMath.MODE_NAMES) {
                strip += font.applyAsInt(lang("mode." + n)) + 2 * 3; // SegmentStrip.PAD a side
                shapes.append(lang("mode." + n)).append(' ');
            }
            if (strip > QuarryScreen.SHAPE_W) bad.add("Shape strip: \"" + shapes.toString().trim() + "\" is " + strip + " px, room " + QuarryScreen.SHAPE_W);
            fit(bad, font, lang("floor.max"), QuarryScreen.MAX_W - BUTTON_PAD, "Max");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    private static void fit(List<String> bad, ToIntFunction<String> font, String text, int room, String what) {
        int w = font.applyAsInt(text);
        if (w > room) bad.add(what + ": \"" + text + "\" is " + w + " px, room " + room);
    }
}
