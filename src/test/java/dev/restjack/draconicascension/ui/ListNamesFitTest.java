package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #207: names in lists that were cut with "..." while the row had room now wrap to a second line of the 18 px row (Portal
 * Tablet Points, both Rift Charger lists) or keep their room (the Rift Crystal's joined row shows the tick without the
 * word). Widths from {@link FontWidths} in both looks; the screens are read as source (Brandon's Core is not on the unit
 * test classpath).
 */
class ListNamesFitTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final List<ToIntFunction<String>> FONTS = List.of(FontWidths::pixel, FontWidths::smooth);

    private static String src(String file) throws IOException {
        return Files.readString(SRC.resolve(file));
    }

    /** Tablet Points: the name column is FAR_X - NAME_X - 2 = 55 px (LIST_W 152, COL_W 30, NAME_X 30). */
    @Test
    void tabletPointNamesWrapWhole() throws IOException {
        String page = src("gadget/client/TabletPointsPage.java");
        assertTrue(page.contains("LIST_W = 152") && page.contains("COL_W = 30, USED_X = LIST_W - COL_W - 4, FAR_X = USED_X - COL_W - 1")
                && page.contains("NAME_X = 30"), "the Points columns changed: update the width here");
        assertTrue(page.contains("PointText.drawRowName(r, name, x + NAME_X, ry, FAR_X - NAME_X - 2"), "names drawn on one trimmed line");
        int room = 152 - 30 - 4 - 30 - 1 - 30 - 2;
        List<String> bad = new ArrayList<>();
        for (String name : new String[]{"★Birch Forest", "★⌂Main Base", "★Nether Hub", "★Ocean Monument",
                "★Witch Hut", "Desert Temple", "★End City"})
            for (ToIntFunction<String> f : FONTS)
                for (String line : TextTrim.twoLines(f, name, room))
                    if (line.endsWith(TextTrim.ELLIPSIS)) bad.add(name + " -> " + line);
        assertEquals(List.of(), bad);
    }

    /**
     * #303: Pedestal Points wraps long names the same way: the name column starts at x 17 and ends at 116 less the spot
     * ("#7") and a 3 px gap, so 99 px with no spot and 99 - "#7" - 3 with one.
     */
    @Test
    void pedestalPointNamesWrapWhole() throws IOException {
        String page = src("gadget/client/PedestalPointsPage.java");
        assertTrue(page.contains("PointText.drawRowName(r, (jb(p, \"fav\") ? \"★\" : \"\") + js(p, \"n\"), x + 17, ry, 99 - sw - (sw > 0 ? 3 : 0), text)"),
                "Pedestal Points names drawn on one trimmed line");
        assertFalse(page.contains("PedestalBase.drawTrim(r, (jb(p, \"fav\")"), "the old one-line trim is back");
        List<String> bad = new ArrayList<>();
        for (ToIntFunction<String> f : FONTS) {
            int room = 99 - f.applyAsInt("#7") - 3;
            for (String name : new String[]{"★Birch Forest Village", "★Ocean Monument North", "Desert Temple Base",
                    "★Nether Hub Main", "Witch Hut Swamp"})
                for (String line : TextTrim.twoLines(f, name, room))
                    if (line.endsWith(TextTrim.ELLIPSIS)) bad.add(name + " -> " + line);
        }
        assertEquals(List.of(), bad);
    }

    /** Two 9 px lines in an 18 px row: 1 px from the top and 1 px from the bottom, the same on every list. */
    @Test
    void twoLineRowsFitTheRow() throws IOException {
        assertTrue(src("gadget/client/PointText.java").contains("ROW_LINE1 = 1, ROW_LINE2 = 10"));
        assertTrue(src("riftcharge/client/RiftUi.java").contains("LINE1 = 1, LINE2 = 10"));
        assertTrue(10 + 8 <= 18, "the second line ends inside the row");
    }

    /**
     * Rift Charger: the paired-cards row gives the player name its own line when it would be cut beside the code and the
     * rate (room 137 px: list 251 px less the P / B, priority and cross 48 px and the state word 66 px); the charging
     * page puts the place under "name  owner" (room 181 px).
     */
    @Test
    void chargerListsKeepNamesWhole() throws IOException {
        String charger = src("riftcharge/client/ChargerScreen.java"), page = src("riftcharge/client/ChargePageScreen.java");
        assertTrue(charger.contains("RiftUi.oneLine(font, who, \"  \" + tail, room)"));
        assertTrue(page.contains("RiftUi.oneLine(font, name + \"  \" + owner, \"  \" + where, room)"));
        for (ToIntFunction<String> f : FONTS) {
            assertTrue(f.applyAsInt("Player") <= 137 && f.applyAsInt("99DF-6EEC  480k OP/t") <= 137);
            assertTrue(f.applyAsInt("Draconic Rift Charger  Builder") <= 181, "charging page names on their own line");
        }
    }

    /** Rift Crystal: the joined row keeps the tick but drops the word "Joined" when the name would be cut beside it. */
    @Test
    void joinedRowGivesWayToTheName() throws IOException {
        String list = src("ui/ChannelList.java");
        assertTrue(list.contains("boolean word = "), "the joined badge always takes the word's room");
        assertTrue(list.contains("badge(r, font, x + 15 + names, y, word)"));
    }

    /** Core Monitor Alerts: the way's name 102 px and Test 30 px (were 98 and 34), ending at x 148 as before. */
    @Test
    void monitorAlertRowKeepsItsEnd() throws IOException {
        String gui = src("monitor/CoreMonitorGui.java");
        assertTrue(gui.contains("ALERT_NAME_W = 102, ALERT_TEST_W = 30"));
        assertEquals(148, 14 + 102 + 2 + 30);
    }

    /** A status box's line 2 wraps onto the rows line 1 left free (the Fusion Conductor's speed line). */
    @Test
    void softStatusLineTwoWraps() throws IOException {
        String box = src("ui/SoftStatus.java");
        assertTrue(box.contains("more.size() <= left"), "line 2 is always trimmed to one row");
    }
}
