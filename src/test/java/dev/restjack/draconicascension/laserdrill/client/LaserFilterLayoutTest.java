package dev.restjack.draconicascension.laserdrill.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #392: on the Laser Drill filter screen the "Other drops" label and its Keep / Void / Chest pill never overlap, and the
 * Filter switch's name ends before Preset, in both fonts (Minecraft's pixel font and the smooth font, {@link FontWidths}),
 * with {@link LaserFilterLayout}'s numbers as the screen uses them.
 */
class LaserFilterLayoutTest {
    private static final String P = "screen.draconicascension.laser_filter.";
    /** {@code SegmentStrip.PAD} (the test classpath has no client classes). */
    private static final int STRIP_PAD = 3;
    /** {@code FlatButton.SWITCH_W}. */
    private static final int SWITCH_W = 20;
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

    private static int pillNeed(ToIntFunction<String> font) {
        int w = 0;
        for (String a : new String[]{"keep", "void", "chest"}) w += font.applyAsInt(lang("action." + a)) + 2 * STRIP_PAD;
        return w;
    }

    @Test
    void otherLabelFitsBesideItsPill() {
        for (var font : fonts()) {
            int label = font.width.applyAsInt(lang("other")), need = pillNeed(font.width);
            int[] row = LaserFilterLayout.otherRow(label, need);
            String where = font.name + ": label " + label + " px, pill needs " + need + " px, row " + java.util.Arrays.toString(row);
            assertTrue(label <= row[2], "label trimmed: " + where);
            assertTrue(row[2] + LaserFilterLayout.GAP <= row[0], "label runs under the pill: " + where);
            assertTrue(row[1] >= need, "pill squeezes its words: " + where);
            assertEquals(LaserFilterLayout.ROW_W, row[0] + row[1], "pill ends at the row's right end: " + where);
        }
    }

    @Test
    void otherRowNeverOverlapsWhenShort() {
        // too long a label: the pill keeps its words' room, the label trims left of it
        int[] row = LaserFilterLayout.otherRow(200, 90);
        assertEquals(90, row[1]);
        assertEquals(LaserFilterLayout.ROW_W - 90, row[0]);
        assertEquals(row[0] - LaserFilterLayout.GAP, row[2]);
    }

    @Test
    void switchNameAndButtonsFit() {
        for (var font : fonts()) {
            int name = font.width.applyAsInt(lang("on.row"));
            assertTrue(name <= LaserFilterLayout.switchLabelRoom(SWITCH_W),
                    font.name + ": \"" + lang("on.row") + "\" " + name + " px, room " + LaserFilterLayout.switchLabelRoom(SWITCH_W));
            for (String b : new String[]{"preset", "clear"}) {
                int w = font.width.applyAsInt(lang(b)) + BUTTON_PAD;
                assertTrue(w <= LaserFilterLayout.BUTTON_W, font.name + ": " + b + " " + w + " px, button " + LaserFilterLayout.BUTTON_W);
            }
        }
    }

    @Test
    void pickedRowFits() {
        // the picked box's pill (PILL_W) and its Item / Tag button (the rest of the row, 4 px after)
        for (var font : fonts()) {
            assertTrue(pillNeed(font.width) <= LaserFilterLayout.PICKED_PILL_W, font.name + " picked pill");
            int button = LaserFilterLayout.ROW_W - LaserFilterLayout.PICKED_PILL_W - 4;
            for (String k : new String[]{"kind.item", "kind.tag"})
                assertTrue(font.width.applyAsInt(lang(k)) + BUTTON_PAD <= button, font.name + " " + k);
        }
    }

    /**
     * #393: the green "filter on" status line fits its box in one row in both fonts, at the worst case: every box of a
     * Chaotic drill filled (two-digit counts), the widest other-drops word, and the state icon in front.
     */
    @Test
    void statusLineFits() {
        // the screen's status box: W - 10 wide, text from StatusBox.SOFT_TEXT_X (7) to 3 px short of the right edge
        int room = (LaserFilterScreen.W - 10) - 7 - 3;
        int boxes = dev.restjack.draconicascension.laserdrill.LaserFilter.slots(3);
        assertEquals(27, boxes, "Chaotic box count");
        for (var font : fonts()) {
            for (String a : new String[]{"keep", "void", "chest"}) {
                for (int n : new int[]{boxes, dev.restjack.draconicascension.laserdrill.LaserFilter.slots(2)}) {
                    String line = "\u2714 " + String.format(lang("state.on"), n, boxes, lang("action." + a));
                    int w = font.width.applyAsInt(line);
                    assertTrue(w <= room, font.name + ": \"" + line + "\" " + w + " px, room " + room);
                }
            }
            for (String k : new String[]{"state.off", "state.no_module"}) {
                String line = "\u2714 " + lang(k);
                assertTrue(font.width.applyAsInt(line) <= room, font.name + ": \"" + line + "\"");
            }
        }
    }

    private record Font(String name, ToIntFunction<String> width) {
    }

    private static Font[] fonts() {
        return new Font[]{new Font("pixel", FontWidths::pixel), new Font("smooth", FontWidths::smooth)};
    }
}
