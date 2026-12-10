package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #249: the status box sits at the bottom of the screen (style guide "Status box"): on the Rift Charger right above the
 * player inventory, under the channel row, the area grid and the card list; on the Rift Magnet at the bottom edge,
 * under the filter list and the right column. Read from the source (the test classpath has no Brandon's Core).
 */
class StatusBottomTest {
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");
    /** {@code GuiSlots.player}: three rows and the hotbar (18 px each, 4 px gap), its title 10 px above. */
    private static final int INV_H = 76, INV_TITLE = 10;

    private static String read(String rel) throws IOException {
        return Files.readString(MAIN.resolve(rel)).replace("\r\n", "\n");
    }

    /** The value of {@code static final int ... NAME = n} (a number, or {@code H - n} with {@code H} from the file). */
    private static int constant(String src, String name) {
        Matcher m = Pattern.compile("\\b" + name + " = (H - )?(\\d+)[,;]").matcher(src);
        assertTrue(m.find(), "missing " + name);
        int v = Integer.parseInt(m.group(2));
        return m.group(1) == null ? v : constant(src, "H") - v;
    }

    @Test
    void chargerStatusBoxIsAtTheBottom() throws IOException {
        String src = read("riftcharge/client/ChargerScreen.java");
        int h = constant(src, "H"), ch = constant(src, "CHANNEL_Y"), area = constant(src, "AREA_Y"), list = constant(src, "LIST_Y"),
                listH = constant(src, "LIST_H"), status = constant(src, "STATUS_Y"), statusH = constant(src, "STATUS_H");
        assertTrue(ch < area && area < list, "channel row, then the area grid, then the card list");
        assertTrue(list + listH < status, "the status box is under the card list");
        int invTop = h - 7 - INV_H; // placeInside(..., BOTTOM_CENTER, 9, -7)
        assertTrue(src.contains("LayoutPos.BOTTOM_CENTER, 9, -7)"), "the player inventory's place changed: update this test");
        assertTrue(status + statusH <= invTop - INV_TITLE, "the status box ends above the inventory's title");
        assertTrue(status + statusH >= invTop - INV_TITLE - 6, "the status box sits right above the inventory, not higher up");
        assertTrue(src.contains("place(info, root, 24, STATUS_Y, W - 29, STATUS_H);"), "the status box uses STATUS_Y");
        assertTrue(src.contains("relative(root.get(TOP), LIST_Y)"), "the card list uses LIST_Y");
    }

    /** Every {@code root, x, BODY_Y + n, w, h} spot on the Magnet's main page ends above the status box. */
    @Test
    void magnetStatusBoxIsAtTheBottom() throws IOException {
        String src = read("gadget/client/MagnetView.java");
        int h = constant(src, "H"), body = constant(src, "BODY_Y"), status = constant(src, "STATUS_Y");
        assertEquals(h - 28, status, "the status box's top is H - 28, as the Weave screens (24 high, 4 px from the edge)");
        assertTrue(src.contains("statusBox(root, 24, STATUS_Y, W - 29,"), "the status box uses STATUS_Y");
        List<String> bad = new ArrayList<>();
        Matcher m = Pattern.compile("root, [\\w +]+, BODY_Y(?: \\+ (\\d+))?, \\d+, (\\d+)\\)").matcher(src);
        int n = 0;
        for (; m.find(); n++) {
            int y = body + (m.group(1) == null ? 0 : Integer.parseInt(m.group(1))), end = y + Integer.parseInt(m.group(2));
            if (end > status) bad.add(m.group() + " ends at " + end);
        }
        assertTrue(n >= 10, "found only " + n + " spots; the layout changed: update this test");
        assertEquals(List.of(), bad);
        // the filter list runs down to 4 px above the box; no spot is left on a fixed y under BODY_Y's old rows
        assertTrue(src.contains("STATUS_Y - 4 - (BODY_Y + 30)"), "the filter list ends 4 px above the status box");
        Matcher fixed = Pattern.compile("root, (?:rx|\\d+)(?: \\+ \\d+)?, (\\d+), \\d+, \\d+\\)").matcher(src);
        while (fixed.find()) if (Integer.parseInt(fixed.group(1)) + 9 > status) bad.add(fixed.group());
        assertEquals(List.of(), bad);
    }

    /** The Magnet's line 2 no longer repeats the buffer and pulled counts of the right column. */
    @Test
    void magnetLineTwoRepeatsNoCounts() throws IOException {
        String src = read("gadget/client/MagnetView.java");
        int a = src.indexOf("private Component settingsLine() {");
        assertTrue(a >= 0);
        String body = src.substring(a, src.indexOf("\n    }\n", a));
        assertFalse(body.contains("\"buffer.head\""), "line 2 repeats the buffer count");
        assertFalse(body.contains("\"pulled\""), "line 2 repeats the pulled count");
    }
}
