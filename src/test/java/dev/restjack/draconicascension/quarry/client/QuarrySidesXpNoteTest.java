package dev.restjack.draconicascension.quarry.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.SidesLayout;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #600: the Sides tab's notes beside the view ("Out and Both sides also send liquids and liquid XP", and the greyed
 * no-liquid-XP note) wrap into their lines in both fonts, sit below the hint, apart, and end above the button row; the
 * XP order tooltip's lines are there.
 */
class QuarrySidesXpNoteTest {
    private static final String P = "screen.draconicascension.quarry.sides.";

    /** Lines {@code text} wraps to in {@code room} pixels, breaking at spaces as the game's splitter does. */
    private static int lines(String text, int room, ToIntFunction<String> width) {
        int n = 1;
        String line = "";
        for (String word : text.split(" ")) {
            assertTrue(width.applyAsInt(word) <= room, "word wider than the column: " + word);
            String next = line.isEmpty() ? word : line + " " + word;
            if (width.applyAsInt(next) <= room || line.isEmpty()) line = next;
            else {
                n++;
                line = word;
            }
        }
        return n;
    }

    @Test
    void notesFitBesideTheView() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        assertEquals("Out and Both sides also send liquids and liquid XP", lang.get(P + "liquids").getAsString());
        assertEquals("no liquid XP mod installed: XP stays in the tank or goes to the Rift Tank", lang.get(P + "no_liquid_xp").getAsString());
        for (String k : new String[]{"xp_order", "xp_order.1", "xp_order.2", "xp_order.3"}) assertTrue(lang.has(P + k), "missing " + k);
        int kw = QuarryScreen.CW - SidesLayout.INLINE - SidesLayout.LIST_GAP;
        for (ToIntFunction<String> font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            int a = lines(lang.get(P + "liquids").getAsString(), kw, font), b = lines(lang.get(P + "no_liquid_xp").getAsString(), kw, font);
            assertTrue(a <= QuarryScreen.SIDES_NOTE_LINES, "liquids note: " + a + " lines");
            assertTrue(b <= QuarryScreen.SIDES_NO_XP_LINES, "no liquid XP note: " + b + " lines");
        }
        assertTrue(QuarryScreen.SIDES_NOTE_Y >= QuarryScreen.SIDES_HINT_Y + 9 + 2, "below the hint");
        assertTrue(QuarryScreen.SIDES_NO_XP_Y >= QuarryScreen.SIDES_NOTE_Y + QuarryScreen.SIDES_NOTE_LINES * 10, "the notes apart");
        assertTrue(QuarryScreen.PAGE_Y + QuarryScreen.SIDES_NO_XP_Y + QuarryScreen.SIDES_NO_XP_LINES * 10 <= QuarryScreen.BUTTONS_Y - 2, "above the buttons");
    }
}
