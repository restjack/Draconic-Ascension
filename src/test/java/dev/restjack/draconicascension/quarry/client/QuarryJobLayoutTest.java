package dev.restjack.draconicascension.quarry.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.InfoHeight;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #528: the Quarry screen's Job page ({@link QuarryJobLayout}, with the screen's own numbers): no part sits on another
 * (the #527 Restore button sat on the "Stop at finds" name), every part stays on the page, and the switch names and the
 * Restore / Confirm words fit their room in both fonts. The parts never move with the job's state, so this covers
 * running, stopped, finished, found and the rest.
 */
class QuarryJobLayoutTest {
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

    private static QuarryJobLayout layout() {
        // the screen's constants (inlined: no client class is loaded) and StatRows.height(5)
        return new QuarryJobLayout(QuarryScreen.X, QuarryScreen.CW, QuarryScreen.PAGE_Y, QuarryScreen.BUTTONS_Y, InfoHeight.stats(5));
    }

    @Test
    void nothingOverlaps() {
        QuarryJobLayout l = layout();
        List<String> bad = new ArrayList<>();
        List<QuarryJobLayout.Rect> all = l.all();
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++)
                if (all.get(i).overlaps(all.get(j))) bad.add(all.get(i) + " on " + all.get(j));
        assertTrue(bad.isEmpty(), String.join("\n", bad));
        assertFalse(l.fill.overlaps(l.findsName), "the Restore button is off the Stop at finds name");
    }

    @Test
    void everythingStaysOnThePage() {
        QuarryJobLayout l = layout();
        for (QuarryJobLayout.Rect r : l.all()) {
            assertTrue(r.x() >= l.x && r.right() <= l.x + l.w, r + " inside the page's width");
            assertTrue(r.y() >= l.pageY && r.bottom() <= l.buttonsY - 2, r + " between the heading and the Start row");
            assertTrue(r.w() > 0 && r.h() > 0, r + " has a size");
        }
        assertTrue(l.mapBox.h() >= 40, "the map keeps room for its cells: " + l.mapBox.h());
    }

    @Test
    void wordsFitInBothFonts() {
        QuarryJobLayout l = layout();
        List<String> bad = new ArrayList<>();
        for (var font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            fit(bad, font, lang("alerts"), l.alertsName.w(), "Alerts");
            fit(bad, font, lang("beacon"), l.beaconName.w(), "Beacon");
            fit(bad, font, lang("finds"), l.findsName.w(), "Stop at finds");
            fit(bad, font, lang("fill"), l.fill.w() - BUTTON_PAD, "Restore button");
            fit(bad, font, lang("fill.confirm"), l.fill.w() - BUTTON_PAD, "Restore button (Confirm)");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    private static void fit(List<String> bad, ToIntFunction<String> font, String text, int room, String where) {
        int w = font.applyAsInt(text);
        if (w > room) bad.add(where + ": \"" + text + "\" is " + w + " px, room " + room);
    }
}
