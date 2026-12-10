package dev.restjack.draconicascension.ward.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #276: the Wards list's columns never touch (Tier "Draconic" and Chunks "63/100"), and their words fit in both fonts. */
class WardColumnsTest {
    private static final String W = "screen.draconicascension.ward_crystal.";

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void columnsKeepTwoPixelsApart() {
        for (int k = 1; k < WardColumns.X.length; k++) {
            int gap = WardColumns.x(k) - (WardColumns.x(k - 1) + WardColumns.w(k - 1));
            assertTrue(gap >= 2, "column " + k + " starts " + gap + " px after the one before it");
        }
    }

    @Test
    void drawAndStatusHaveAGroupGap() {
        int gap = WardColumns.x(WardColumns.STATE) - (WardColumns.x(WardColumns.DRAW) + WardColumns.w(WardColumns.DRAW));
        assertEquals(WardColumns.DRAW_STATE_GAP, gap);
        assertTrue(gap >= 4 && gap <= 6, "style guide 1b: 4 to 6 px between groups");
    }

    @Test
    void everythingFitsTheRow() {
        assertTrue(WardColumns.x(WardColumns.STATE) + WardColumns.w(WardColumns.STATE) <= WardColumns.ROW_W);
        assertTrue(WardColumns.x(WardColumns.POS) >= 14, "room for the Locate eye at the row's left");
        for (int k = 0; k < WardColumns.X.length; k++) assertEquals(WardColumns.ROW_LEFT + WardColumns.x(k), WardColumns.headerX(k));
        assertEquals(40, WardColumns.headerX(WardColumns.POS), "the Position header did not move");
    }

    /** #283: the scroll bar sits inside the list frame, and Status ends at least 2 px before it. */
    @Test
    void scrollBarSitsInsideTheFrame() {
        assertTrue(WardColumns.BAR_X > WardColumns.FRAME_X && WardColumns.BAR_X + WardColumns.BAR_W < WardColumns.FRAME_X + WardColumns.FRAME_W,
                "the bar is inside the frame");
        assertEquals(WardColumns.FRAME_X + 1, WardColumns.ROW_LEFT);
        int end = WardColumns.x(WardColumns.STATE) + WardColumns.w(WardColumns.STATE);
        assertTrue(WardColumns.BAR_ROW_X - end >= 2, "Status ends " + (WardColumns.BAR_ROW_X - end) + " px before the bar");
    }

    /** Every tier word fits Tier, the default biggest budget fits Chunks, a big draw fits OP/t; headers fit too. */
    @Test
    void columnsHoldTheirWordsInBothFonts() throws IOException {
        JsonObject lang = lang();
        for (String k : new String[]{"0", "1", "2", "3", "creative"}) {
            String t = lang.get(W + "tier." + k).getAsString();
            assertTrue(FontWidths.widest(t) <= WardColumns.w(WardColumns.TIER), t + " is " + FontWidths.widest(t) + " px");
        }
        assertTrue(FontWidths.widest("300/300") <= WardColumns.w(WardColumns.CHUNKS), "the Chaotic default budget");
        assertTrue(FontWidths.widest("3.25k") <= WardColumns.w(WardColumns.DRAW) && FontWidths.widest("12.3M") <= WardColumns.w(WardColumns.DRAW));
        String[] heads = {"wcol.pos", "wcol.tier", "wcol.chunks", "wcol.draw", "wcol.state"};
        for (int k = 0; k < heads.length; k++) {
            String h = lang.get(W + heads[k]).getAsString();
            assertTrue(FontWidths.widest(h) <= WardColumns.w(k), h);
        }
    }

    /** Every short state word with its icon in front (counted 9 px, the widest glyph) fits Status, as NetColumnsTest does. */
    @Test
    void statusHoldsEveryWordWithItsIcon() throws IOException {
        JsonObject lang = lang();
        for (int k = 0; k < 4; k++) {
            String word = "⌛ " + lang.get(W + "ostate.short." + k).getAsString();
            assertTrue(FontWidths.widest(word) <= WardColumns.w(WardColumns.STATE), word + " is " + FontWidths.widest(word) + " px");
        }
    }
}
