package dev.restjack.draconicascension.ui;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #415: the channel pick page's empty text ("No channels you may use: make one at a Rift Crystal.") shows when there
 * are no channels, under the always-there "No channel" row, and fits its two lines in both fonts. The Rift Crystal's
 * list (no "No channel" row) keeps its one line at the old place.
 */
class ChannelEmptyNoteTest {
    @Test
    void showsOnlyWithNoChannels() {
        assertTrue(ChannelEmptyNote.shows(0), "no channels: the hint shows, even with the \"No channel\" row");
        assertFalse(ChannelEmptyNote.shows(1), "one channel to pick: no hint");
        assertFalse(ChannelEmptyNote.shows(6));
    }

    @Test
    void sitsUnderTheNoChannelRow() {
        assertEquals(ChannelEmptyNote.TOP, ChannelEmptyNote.top(false), "no \"No channel\" row: where it always was");
        assertEquals(1, ChannelEmptyNote.lines(false), "the Rift Crystal's list keeps one line");
        int top = ChannelEmptyNote.top(true);
        assertTrue(top >= 1 + ChannelEmptyNote.ROW, "below the \"No channel\" row (1 px frame + one row)");
        assertEquals(ChannelEmptyNote.TOP + ChannelEmptyNote.ROW, top, "the same gap under the row as in an empty box");
        assertEquals(2, ChannelEmptyNote.lines(true));
        assertEquals(ChannelPicker.LIST_W - 8, ChannelEmptyNote.width(ChannelPicker.LIST_W));
    }

    @Test
    void pickerHintFitsTwoLinesInBothFonts() throws IOException {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        String key = ChannelList.P + "picker.empty";
        assertTrue(lang.has(key), "missing " + key);
        String hint = lang.get(key).getAsString();
        int room = ChannelEmptyNote.width(ChannelPicker.LIST_W);
        check("pixel", FontWidths::pixel, hint, room);
        check("smooth", FontWidths::smooth, hint, room);
    }

    private static void check(String font, ToIntFunction<String> widthOf, String hint, int room) {
        String[] lines = TextTrim.twoLines(widthOf, hint, room);
        assertTrue(lines.length <= 2);
        for (String l : lines) {
            assertFalse(l.endsWith(TextTrim.ELLIPSIS), font + ": \"" + l + "\" is cut, room " + room);
            assertTrue(widthOf.applyAsInt(l) <= room, font + ": \"" + l + "\" " + widthOf.applyAsInt(l) + " px, room " + room);
        }
        assertEquals(hint, String.join(" ", lines), font + ": nothing lost");
    }
}
