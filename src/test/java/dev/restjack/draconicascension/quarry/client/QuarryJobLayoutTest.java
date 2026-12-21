package dev.restjack.draconicascension.quarry.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
 * #534: the Quarry screen's Jobs tab ({@link QuarryJobLayout}, with the screen's own numbers; #528 started it for the Job
 * page): no part sits on another, with the map and without it; the card's lines stay in the card; every part stays on the
 * page; and the button words, the legend and the list's heading fit their room in both fonts.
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
        // the screen's constants (inlined: no client class is loaded)
        return new QuarryJobLayout(QuarryScreen.X, QuarryScreen.CW, QuarryScreen.PAGE_Y, QuarryScreen.BUTTONS_Y);
    }

    @Test
    void nothingOverlaps() {
        QuarryJobLayout l = layout();
        List<String> bad = new ArrayList<>();
        for (boolean map : new boolean[]{true, false}) {
            List<QuarryJobLayout.Rect> all = l.all(map);
            for (int i = 0; i < all.size(); i++)
                for (int j = i + 1; j < all.size(); j++)
                    if (all.get(i).overlaps(all.get(j))) bad.add((map ? "map: " : "no map: ") + all.get(i) + " on " + all.get(j));
        }
        List<QuarryJobLayout.Rect> card = l.cardParts();
        for (int i = 0; i < card.size(); i++) {
            QuarryJobLayout.Rect r = card.get(i);
            if (r.x() < l.card.x() || r.right() > l.card.right() || r.y() < l.card.y() || r.bottom() > l.card.bottom()) bad.add(r + " outside the card");
            for (int j = i + 1; j < card.size(); j++) if (r.overlaps(card.get(j))) bad.add(r + " on " + card.get(j));
        }
        int[][] rows = {QuarryJobLayout.JOB_BUTTONS, QuarryJobLayout.SETUP_BUTTONS};
        for (int[] row : rows)
            for (int k = 0; k + 1 < row.length; k++) if (l.button(row, k).overlaps(l.button(row, k + 1))) bad.add("button " + k + " on the next");
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void everythingStaysOnThePage() {
        QuarryJobLayout l = layout();
        for (boolean map : new boolean[]{true, false})
            for (QuarryJobLayout.Rect r : l.all(map)) {
                assertTrue(r.x() >= l.x && r.right() <= l.x + l.w, r + " inside the page's width");
                assertTrue(r.y() >= l.pageY && r.bottom() <= l.buttonsY - 2, r + " between the tabs and the button row");
                assertTrue(r.w() > 0 && r.h() > 0, r + " has a size");
            }
        for (int[] row : new int[][]{QuarryJobLayout.JOB_BUTTONS, QuarryJobLayout.SETUP_BUTTONS})
            assertTrue(l.button(row, row.length - 1).right() <= l.x + l.w, "the button row fits the page");
        assertTrue(l.mapBox.h() >= 40, "the map keeps room for its cells: " + l.mapBox.h());
        assertTrue(l.row(0, true).text().w() >= 50, "a queued job keeps room for its words beside the map");
    }

    @Test
    void wordsFitInBothFonts() {
        QuarryJobLayout l = layout();
        List<String> bad = new ArrayList<>();
        int[] jb = QuarryJobLayout.JOB_BUTTONS;
        for (var font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            for (String k : new String[]{"start", "resume"}) fit(bad, font, lang(k), jb[0] - BUTTON_PAD, "Start button");
            fit(bad, font, lang("stop"), jb[1] - BUTTON_PAD, "Stop button");
            fit(bad, font, lang("clear"), jb[2] - BUTTON_PAD, "Cancel job button");
            fit(bad, font, lang("fill"), jb[3] - BUTTON_PAD, "Restore button");
            fit(bad, font, lang("fill.confirm"), jb[3] - BUTTON_PAD, "Restore button (Confirm)");
            int[] sb = QuarryJobLayout.SETUP_BUTTONS;
            for (String k : new String[]{"start", "resume"}) fit(bad, font, lang(k), sb[0] - BUTTON_PAD, "Setup's Start button");
            fit(bad, font, lang("queue.add"), sb[1] - BUTTON_PAD, "Add to queue");
            fit(bad, font, lang("queue.save").replace("%s", "6"), sb[1] - BUTTON_PAD, "Save #6");
            fit(bad, font, lang("queue.n").replace("%s", "6"), l.queueHead(true).w(), "Up next heading");
            fit(bad, font, "45 min", l.row(0, true).time().w(), "a queued job's time");
            // the legend: a square, its space, the word and the space after it, for each entry
            int legend = 0;
            for (String k : new String[]{"done", "working", "waiting", "ores"})
                legend += QuarryJobLayout.TEXT_H - 4 + 3 + font.applyAsInt(lang("map.key." + k)) + 8;
            if (legend > l.legend.w()) bad.add("legend: " + legend + " px, room " + l.legend.w());
            fit(bad, font, lang("card.progress").replace("%s%%", "100%").replace("%s", "23 h 59 min"), l.barText.w(), "progress words");
            fit(bad, font, lang("card.progress.soon").replace("%s%%", "100%"), l.barText.w(), "progress words (soon)");
            fit(bad, font, lang("card.progress.stopped").replace("%s%%", "100%"), l.barText.w(), "progress words (stopped)");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** #534 with #538: Setup's Start and Add to queue sit under every shape's rows and estimate, inside the page. */
    @Test
    void setupButtonsUnderEveryShape() {
        QuarryJobLayout l = layout();
        for (int k = 0; k < QuarryJobLayout.SETUP_BUTTONS.length; k++) {
            QuarryJobLayout.Rect b = l.setupButtons(k);
            assertTrue(b.right() <= QuarryScreen.X + QuarryScreen.CW, b + " past the page");
            for (int m = 0; m < dev.restjack.draconicascension.quarry.QuarryMath.MODES; m++)
                assertTrue(b.y() >= QuarrySetupLayout.bottom(m, QuarryScreen.PAGE_Y) + 1, b + " on shape " + m + "'s estimate");
        }
        assertTrue(!l.setupButtons(0).overlaps(l.setupButtons(1)), "Start on Add to queue");
    }

    /** #535: the Quarry settings window: the labels, the Alerts and Sound volume strips, the switch rows; the card's finds line. */
    @Test
    void settingsWindowWordsFit() {
        List<String> bad = new ArrayList<>();
        int strip = 2 * 3, sw = 20 + 4; // SegmentStrip.PAD each side of a word; a switch (FlatButton.SWITCH_W) and the space after it
        for (var font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            fit(bad, font, lang("alerts"), QuarrySettingsLayout.LABEL_W - 2, "Alerts label");
            fit(bad, font, lang("volume.label"), QuarrySettingsLayout.LABEL_W - 2, "Sound label");
            fit(bad, font, lang("heads.label"), QuarrySettingsLayout.LABEL_W - 2, "Heads label"); // #554
            fit(bad, font, lang("access.label"), QuarrySettingsLayout.LABEL_W - 2, "Access label"); // #584
            int access = 0;
            for (String k : dev.restjack.draconicascension.quarry.QuarryAccess.KEYS) access += font.applyAsInt(lang("access." + k)) + strip;
            if (access > QuarrySettingsLayout.STRIP_W) bad.add("Access strip: " + access + " px, room " + QuarrySettingsLayout.STRIP_W);
            int alerts = 0;
            for (int k = 0; k < 3; k++) alerts += font.applyAsInt(lang("alerts." + k)) + strip;
            if (alerts > QuarrySettingsLayout.STRIP_W) bad.add("Alerts strip: " + alerts + " px, room " + QuarrySettingsLayout.STRIP_W);
            int vol = font.applyAsInt(lang("off")) + strip;
            for (int v : new int[]{100, 50, 20}) vol += font.applyAsInt(lang("volume.step").replace("%s%%", v + "%")) + strip;
            if (vol > QuarrySettingsLayout.STRIP_W) bad.add("Sound strip: " + vol + " px, room " + QuarrySettingsLayout.STRIP_W);
            fit(bad, font, lang("beacon"), QuarrySettingsLayout.BODY_W - sw, "Beacon row");
            fit(bad, font, lang("keep"), QuarrySettingsLayout.BODY_W - sw, "Keep structures and geodes row");
            fit(bad, font, lang("worldmap"), QuarrySettingsLayout.BODY_W - sw, "Show on map row"); // #583
            fit(bad, font, lang("throttle"), QuarrySettingsLayout.BODY_W - sw, "Auto-throttle row"); // #520 option 5
            fit(bad, font, lang("power_cap.label"), QuarrySettingsLayout.LABEL_W - 2, "Power cap label"); // #520 option 6
            fit(bad, font, lang("power_cap.none"), QuarrySettingsLayout.CAP_BOX_W - 4, "Power cap box");
            int note = QuarrySettingsLayout.LABEL_W + 33 + QuarrySettingsLayout.CAP_BOX_W;
            fit(bad, font, lang("power_cap.note.capped").replace("%1$s", "OP/t").replace("%2$s%%", "99%"), QuarrySettingsLayout.BODY_W - note, "Power cap note");
            fit(bad, font, lang("comparator.label"), QuarrySettingsLayout.CMP_LABEL_W - 2, "Comparator label"); // #520 option 8
            int cmp = 0;
            for (String k : dev.restjack.draconicascension.quarry.QuarryComparator.KEYS) cmp += font.applyAsInt(lang("comparator." + k)) + strip;
            if (cmp > QuarrySettingsLayout.CMP_STRIP_W) bad.add("Comparator strip: " + cmp + " px, room " + QuarrySettingsLayout.CMP_STRIP_W);
            fit(bad, font, lang("card.finds").replaceFirst("%s", "12").replaceFirst("%s", "Spawner at -1234 -20 1234"), layout().lines[4].w(),
                    "the card's finds line");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /**
     * #520 option 8: the Quarry settings window (now 10 rows, 204 px) fits the block window under its title band, so it
     * opens whole without a scroll at any GUI scale the 320x240 block window fits (GUI scale 3 on a 1080p screen: 360 px).
     */
    @Test
    void settingsWindowFitsTheBlockWindow() {
        assertTrue(QuarrySettingsLayout.H <= 240 - dev.restjack.draconicascension.ui.InfoScroll.BAND,
                "Quarry settings " + QuarrySettingsLayout.H + " px, room " + (240 - dev.restjack.draconicascension.ui.InfoScroll.BAND));
        assertTrue(QuarrySettingsLayout.H >= 18 + (QuarrySettingsLayout.COMPARATOR_ROW + 1) * 18 + 6, "every row inside the window");
    }

    private static void fit(List<String> bad, ToIntFunction<String> font, String text, int room, String where) {
        int w = font.applyAsInt(text);
        if (w > room) bad.add(where + ": \"" + text + "\" is " + w + " px, room " + room);
    }
}
