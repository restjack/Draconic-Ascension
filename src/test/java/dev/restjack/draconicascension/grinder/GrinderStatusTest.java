package dev.restjack.draconicascension.grinder;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static dev.restjack.draconicascension.grinder.GrinderLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** #101, #156: the grinder's status codes (GrinderLogic.ST_*, shared with the tile) get the shared status box states and words. */
class GrinderStatusTest {
    private static final int[] CODES = {ST_IDLE, ST_RUNNING, ST_NO_POWER, ST_OFF, ST_DISABLED};

    @Test
    void codesMapToStates() {
        assertEquals(StatusState.WORKING, statusState(ST_RUNNING));
        assertEquals(StatusState.WAITING, statusState(ST_IDLE));
        assertEquals(StatusState.STOPPED, statusState(ST_NO_POWER));
        assertEquals(StatusState.STOPPED, statusState(ST_OFF));
        assertEquals(StatusState.STOPPED, statusState(ST_DISABLED));
    }

    @Test
    void codesAreDistinctAndHaveWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        java.util.Set<String> words = new java.util.HashSet<>();
        for (int c : CODES) {
            String w = stateKey(c);
            assertTrue(words.add(w), "two codes share the word " + w);
            assertTrue(lang.has("screen.draconicascension.mob_grinder.state." + w), "no lang word for code " + c + " (" + w + ")");
        }
        assertEquals("idle", stateKey(-1), "unknown code reads as idle");
        assertEquals("idle", stateKey(99), "unknown code reads as idle");
    }
}
