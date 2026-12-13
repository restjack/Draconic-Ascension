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
            String key = lineKey(c, 1);
            if (c == ST_OFF) continue; // #497: a Control stop has the Control panel's words (controlStopUsesTheControlPanelWords)
            assertEquals("screen.draconicascension.mob_grinder.state." + w, key);
            assertTrue(lang.has(key), "no lang word for code " + c + " (" + w + ")");
        }
        assertEquals("idle", stateKey(-1), "unknown code reads as idle");
        assertEquals("idle", stateKey(99), "unknown code reads as idle");
    }

    /** #497: stopped by the Control, the line (screen and Jade) says what the Control panel says, as the Soul Spawner (#494). */
    @Test
    void controlStopUsesTheControlPanelWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        int withSignal = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITH_SIGNAL);
        int withoutSignal = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITHOUT_SIGNAL);
        int alwaysOff = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.ALWAYS_OFF);
        assertEquals("ui.draconicascension.control.idle.needs_signal", lineKey(ST_OFF, withSignal));
        assertEquals(StatusState.WAITING, lineState(ST_OFF, withSignal));
        assertEquals("ui.draconicascension.control.idle.needs_no_signal", lineKey(ST_OFF, withoutSignal));
        assertEquals(StatusState.WAITING, lineState(ST_OFF, withoutSignal));
        assertEquals("ui.draconicascension.control.idle.off", lineKey(ST_OFF, alwaysOff));
        assertEquals(StatusState.STOPPED, lineState(ST_OFF, alwaysOff));
        for (int rs : new int[]{withSignal, withoutSignal, alwaysOff}) assertTrue(lang.has(lineKey(ST_OFF, rs)), "no lang for " + lineKey(ST_OFF, rs));
        assertEquals("screen.draconicascension.mob_grinder.state.running", lineKey(ST_RUNNING, withSignal));
        assertEquals(StatusState.WORKING, lineState(ST_RUNNING, withSignal));
        assertEquals(StatusState.STOPPED, lineState(ST_DISABLED, withSignal), "off in the config keeps its own words and colour");
        assertFalse(lang.has("screen.draconicascension.mob_grinder.state.off"), "the old \"Stopped by its Control\" words are gone");
    }
}
