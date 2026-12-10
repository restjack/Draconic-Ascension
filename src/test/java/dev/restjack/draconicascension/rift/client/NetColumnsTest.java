package dev.restjack.draconicascension.rift.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #238: the network list's columns never touch, and Out and State keep a 4 to 6 px gap. #268: State holds its words. */
class NetColumnsTest {
    @Test
    void columnsKeepTheirOrderAndNeverOverlap() {
        for (int k = 1; k < NetColumns.X.length; k++) {
            int gap = NetColumns.x(k) - (NetColumns.x(k - 1) + NetColumns.w(k - 1));
            assertTrue(gap >= 2, "column " + k + " starts " + gap + " px after the one before it");
        }
    }

    @Test
    void outAndStateHaveAGroupGap() {
        int gap = NetColumns.x(NetColumns.STATE) - (NetColumns.x(NetColumns.OUT) + NetColumns.w(NetColumns.OUT));
        assertEquals(NetColumns.OUT_STATE_GAP, gap);
        assertTrue(gap >= 4 && gap <= 6, "style guide 1b: 4 to 6 px between groups");
    }

    @Test
    void everythingFitsTheRow() {
        int last = NetColumns.STATE;
        assertTrue(NetColumns.x(last) + NetColumns.w(last) <= NetColumns.ROW_W);
        assertTrue(NetColumns.x(NetColumns.WHERE) >= 14, "room for the Locate eye at the row's left");
    }

    @Test
    void headerSitsOverTheRowColumns() {
        for (int k = 0; k < NetColumns.X.length; k++) assertEquals(NetColumns.ROW_LEFT + NetColumns.x(k), NetColumns.headerX(k));
        assertEquals(40, NetColumns.headerX(NetColumns.WHERE), "the Where header did not move");
    }

    @Test
    void columnsHoldTheirLongestWordsInThePixelFont() {
        // pixel font: most letters and digits 5 px plus 1 px spacing; "Draconic" is 44 px, "OW -1234 -5678" 80 px
        assertTrue(NetColumns.w(NetColumns.WHAT) >= FontWidths.pixel("Draconic"));
        assertTrue(NetColumns.w(NetColumns.WHERE) >= FontWidths.pixel("OW -1234 -5678"));
        assertTrue(NetColumns.w(NetColumns.IN) >= 25 && NetColumns.w(NetColumns.OUT) >= 25, "6.82M");
    }

    /** #268: each state word with its icon in front (counted 9 px, the widest glyph) fits State in either font. */
    @Test
    void stateColumnHoldsEveryWordWithItsIcon() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        for (String k : new String[]{"off", "unloaded", "online", "offline"}) {
            String word = "\u231B " + lang.get("screen.draconicascension.rift.state." + k).getAsString();
            assertTrue(FontWidths.widest(word) <= NetColumns.w(NetColumns.STATE), k + " is " + FontWidths.widest(word) + " px");
        }
        assertTrue(NetColumns.w(NetColumns.STATE) >= 60, "the issue's 7 px more than the old 53");
    }
}
