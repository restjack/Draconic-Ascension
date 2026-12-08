package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #101: the shared status box states and lines. */
class StatusStateTest {
    @Test
    void coloursFollowTheStyleGuide() {
        assertEquals(0x55FF55, StatusState.WORKING.colour(true));
        assertEquals(0x00AA00, StatusState.WORKING.colour(false));
        assertEquals(0xFFAA00, StatusState.WAITING.colour(true));
        assertEquals(0xB06000, StatusState.WAITING.colour(false));
        assertEquals(0xFF5555, StatusState.STOPPED.colour(true));
        assertEquals(0xAA0000, StatusState.STOPPED.colour(false));
    }

    @Test
    void idsReadBackAndUnknownFallsBack() {
        for (StatusState s : StatusState.values()) assertEquals(s, StatusState.of(s.id, null));
        assertEquals(StatusState.WORKING, StatusState.of("WORKING", StatusState.STOPPED));
        assertEquals(StatusState.WAITING, StatusState.of(null, StatusState.WAITING));
        assertEquals(StatusState.STOPPED, StatusState.of("broken", StatusState.STOPPED));
    }

    @Test
    void onAndWorst() {
        assertEquals(StatusState.WORKING, StatusState.on(true));
        assertEquals(StatusState.STOPPED, StatusState.on(false));
        assertEquals(StatusState.WAITING, StatusState.WORKING.worst(StatusState.WAITING));
        assertEquals(StatusState.STOPPED, StatusState.STOPPED.worst(StatusState.WORKING));
    }

    @Test
    void aLineGoesThroughJson() {
        StatusLine line = StatusLine.of(StatusState.WAITING, "some.key", 4, "Wyvern+");
        JsonObject o = new JsonObject();
        line.write(o);
        assertEquals("waiting", o.get(StatusState.JSON).getAsString());
        StatusLine back = StatusLine.read(JsonParser.parseString(o.toString()).getAsJsonObject());
        assertEquals(line, back);
        assertEquals(List.of("4", "Wyvern+"), back.args());
        assertNull(StatusLine.read(new JsonObject()));
    }

    @Test
    void everyStateHasItsWord() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (StatusState s : StatusState.values()) assertTrue(lang.contains("\"" + s.key() + "\""), s.key());
    }
}
