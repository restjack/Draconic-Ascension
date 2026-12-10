package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/** #288: the Sides list cuts every row's detail alike and keeps a gap before the red "!". */
class SideRowFitTest {
    private static final List<String> NAMES = List.of("Up", "Down", "North", "South", "West", "East");
    private static final List<String> WORDS = List.of("Off", "In", "Out", "Both");
    private static final String DETAIL = "? mB/t · any fluid";

    private static int widest(ToIntFunction<String> font, List<String> texts) {
        return texts.stream().mapToInt(font::applyAsInt).max().orElse(0);
    }

    @Test
    void everyRowIsCutAlike() {
        for (ToIntFunction<String> font : List.<ToIntFunction<String>>of(TextTrimTest.FONT, FontWidths::smooth)) {
            for (int rowW = 90; rowW <= 140; rowW++) {
                SideRowFit.Columns c = SideRowFit.of(rowW, 10, widest(font, NAMES), widest(font, WORDS), font.applyAsInt("!"), true);
                Set<String> cuts = new HashSet<>();
                for (String ignored : NAMES) cuts.add(TextTrim.trim(font, DETAIL, c.detailW()));
                assertEquals(1, cuts.size(), "one cut for every row at " + rowW);
                String cut = cuts.iterator().next();
                // the issue's rows read "any f..!" and "any fl...!": the cut never reaches the "!" column
                assertTrue(c.detailX() + font.applyAsInt(cut) + SideRowFit.GAP <= c.warnX(), rowW + ": " + cut);
            }
        }
    }

    @Test
    void columnsKeepTheirGaps() {
        ToIntFunction<String> font = TextTrimTest.FONT;
        int name = widest(font, NAMES), word = widest(font, WORDS), warn = font.applyAsInt("!");
        SideRowFit.Columns c = SideRowFit.of(120, 10, name, word, warn, true);
        assertEquals(10 + name + SideRowFit.GAP, c.detailX(), "the detail starts after the widest name");
        assertEquals(120 - SideRowFit.GAP - word - SideRowFit.GAP - warn, c.warnX(), "the \"!\" sits a gap before the widest word");
        assertEquals(c.warnX() - SideRowFit.GAP, c.detailX() + c.detailW(), "the detail ends a gap before the \"!\"");
        // no row warns: the detail gets the "!" column's room too
        SideRowFit.Columns none = SideRowFit.of(120, 10, name, word, warn, false);
        assertEquals(c.detailW() + warn + SideRowFit.GAP, none.detailW());
        // a row too narrow for any detail
        assertEquals(0, SideRowFit.of(30, 10, name, word, warn, true).detailW());
    }
}
