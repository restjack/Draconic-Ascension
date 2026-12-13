package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.celestial.CelestialLogic;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static dev.restjack.draconicascension.ui.RedstoneControl.Mode.*;
import static dev.restjack.draconicascension.ui.RedstoneControl.State.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #482: the shared Control tab and panel. The state per mode and signal, the tab red only while it waits for redstone
 * (never for Always off: the player chose it), the reasons and idle lines, the 1-9 keys and the steps a pick sends.
 */
class ControlStateTest {
    private static final RedstoneControl S = RedstoneControl.STANDARD, C = RedstoneControl.CONDUCTOR, CEL = CelestialLogic.RS;
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUI = Path.of("src/main/resources/assets/draconicascension/textures/gui");

    private static int code(RedstoneControl c, RedstoneControl.Choice m) {
        return c.code(m);
    }

    @Test
    void statePerModeAndSignal() {
        for (int sig = 0; sig <= 15; sig++) {
            boolean on = sig > 0;
            assertEquals(RUNNING, S.state(code(S, ALWAYS_ON), sig));
            assertEquals(on ? RUNNING : WAITING, S.state(code(S, WITH_SIGNAL), sig));
            assertEquals(on ? WAITING : RUNNING, S.state(code(S, WITHOUT_SIGNAL), sig));
            assertEquals(OFF, S.state(code(S, ALWAYS_OFF), sig));
            assertEquals(OWN, C.state(code(C, PULSE), sig), "Pulse: the block counts pulses itself");
        }
    }

    @Test
    void redOnlyWhileWaitingForRedstone() {
        for (int sig : new int[]{0, 1, 9, 15}) {
            for (int c = 0; c < S.size(); c++) {
                boolean shouldBeRed = !S.runs(c, sig > 0) && S.mode(c) != ALWAYS_OFF;
                assertEquals(shouldBeRed, S.red(c, sig), S.mode(c) + " signal " + sig);
            }
            assertFalse(S.red(code(S, ALWAYS_OFF), sig), "Always off is the player's choice: never red");
            assertFalse(S.red(code(S, ALWAYS_ON), sig));
            assertFalse(C.red(code(C, PULSE), sig), "Pulse is never red");
            for (int c = 0; c < CEL.size(); c++) assertFalse(CEL.red(c, sig), "a block's own mode is never red");
        }
        assertTrue(S.red(code(S, WITH_SIGNAL), 0));
        assertTrue(S.red(code(S, WITHOUT_SIGNAL), 9));
    }

    @Test
    void stateMatchesRuns() {
        for (int c = 0; c < S.size(); c++)
            for (int sig : new int[]{0, 7}) assertEquals(S.runs(c, sig > 0), S.state(c, sig) == RUNNING, S.mode(c) + " " + sig);
    }

    @Test
    void reasonsAndIdleLines() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Ignores redstone", word(lang, S.reasonKey(code(S, ALWAYS_ON), 0)));
        assertEquals("Has a signal", word(lang, S.reasonKey(code(S, WITH_SIGNAL), 12)));
        assertEquals("Needs a signal", word(lang, S.reasonKey(code(S, WITH_SIGNAL), 0)));
        assertEquals("No signal", word(lang, S.reasonKey(code(S, WITHOUT_SIGNAL), 0)));
        assertEquals("Needs no signal", word(lang, S.reasonKey(code(S, WITHOUT_SIGNAL), 9)));
        assertEquals("Set to Always off", word(lang, S.reasonKey(code(S, ALWAYS_OFF), 5)));
        assertEquals("One job per pulse", word(lang, C.reasonKey(code(C, PULSE), 0)));

        assertNull(S.idleKey(code(S, ALWAYS_ON), 0), "running: the block keeps its own line");
        assertNull(S.idleKey(code(S, WITH_SIGNAL), 3));
        assertEquals("Off (Always off)", word(lang, S.idleKey(code(S, ALWAYS_OFF), 0)));
        assertEquals("Waiting for redstone (needs a signal)", word(lang, S.idleKey(code(S, WITH_SIGNAL), 0)));
        assertEquals("Waiting for redstone (needs no signal)", word(lang, S.idleKey(code(S, WITHOUT_SIGNAL), 4)));

        assertEquals("Running", word(lang, RUNNING.key()));
        assertEquals("Waiting for redstone", word(lang, WAITING.key()));
        assertEquals("Off", word(lang, OFF.key()));
        assertTrue(lang.has(RedstoneControl.State.OWN.key()));
        for (int c = 0; c < CEL.size(); c++) assertTrue(lang.has(celReason(c)), "the Celestial mode's reason " + c);
        // the house words (#98, STYLE-GUIDE section 3)
        assertEquals("Always on", word(lang, ALWAYS_ON.key()));
        assertEquals("With signal", word(lang, WITH_SIGNAL.key()));
        assertEquals("Without signal", word(lang, WITHOUT_SIGNAL.key()));
        assertEquals("Always off", word(lang, ALWAYS_OFF.key()));
    }

    private static String celReason(int c) {
        return CEL.reasonKey(c, 0);
    }

    private static String word(JsonObject lang, String key) {
        assertTrue(lang.has(key), "missing lang " + key);
        return lang.get(key).getAsString();
    }

    @Test
    void tabIconsAreTheNewSetAndExist() {
        assertEquals(UiIcons.CONTROL_ON.sprite(), RedstoneControl.tabIcon(ALWAYS_ON));
        assertEquals(UiIcons.CONTROL_WITH.sprite(), RedstoneControl.tabIcon(WITH_SIGNAL));
        assertEquals(UiIcons.CONTROL_WITHOUT.sprite(), RedstoneControl.tabIcon(WITHOUT_SIGNAL));
        assertEquals(UiIcons.CONTROL_OFF.sprite(), RedstoneControl.tabIcon(ALWAYS_OFF));
        for (RedstoneControl.Choice c : CEL.choices()) assertNotNull(RedstoneControl.tabIcon(c));
        for (RedstoneControl.Choice c : C.choices())
            assertTrue(Files.isRegularFile(GUI.resolve(RedstoneControl.tabIcon(c) + ".png")), c + ": its tab icon file");
    }

    /** #488: the panel's rows show each mode's own icon ({@link RedstoneControl.Choice#sprite}): the tab's, the new set. */
    @Test
    void rowsShowTheTabsIcons() {
        for (RedstoneControl.Choice c : C.choices()) assertEquals(RedstoneControl.tabIcon(c), c.sprite(), c + ": row and tab");
        for (RedstoneControl.Choice c : CEL.choices()) {
            if (c instanceof RedstoneControl.Mode) assertEquals(RedstoneControl.tabIcon(c), c.sprite(), c + ": row and tab");
            else assertNull(c.sprite(), c + ": a block's own mode keeps its word");
        }
        assertEquals(UiIcons.REDSTONE_PULSE.sprite(), PULSE.sprite(), "Pulse keeps its icon");
        for (RedstoneControl.Mode m : new RedstoneControl.Mode[]{ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL, ALWAYS_OFF})
            assertTrue(m.sprite().startsWith("ui/control_"), m + ": the owner's pick, not the first set (" + m.sprite() + ")");
    }

    /** #488: {@link RedstoneControl#stops} is exactly Off or Waiting, the states a screen's status line shows over its own. */
    @Test
    void stopsIsOffOrWaiting() {
        for (RedstoneControl t : new RedstoneControl[]{S, C, CEL})
            for (int code = 0; code < t.size(); code++)
                for (int sig = 0; sig <= 15; sig++) {
                    RedstoneControl.State st = t.state(code, sig);
                    assertEquals(st == RedstoneControl.State.OFF || st == RedstoneControl.State.WAITING, t.stops(code, sig), code + " / " + sig);
                    assertEquals(t.stops(code, sig), t.idleKey(code, sig) != null, "the status line has words whenever it stops");
                }
        assertTrue(S.stops(code(S, WITH_SIGNAL), 0), "the export shot: With signal, no signal: waiting");
        assertFalse(S.stops(code(S, WITH_SIGNAL), 7));
    }

    @Test
    void keysPickRowsInTheShownOrder() {
        assertEquals(code(S, ALWAYS_ON), S.byKey(1));
        assertEquals(code(S, WITH_SIGNAL), S.byKey(2));
        assertEquals(code(S, WITHOUT_SIGNAL), S.byKey(3));
        assertEquals(code(S, ALWAYS_OFF), S.byKey(4));
        assertEquals(-1, S.byKey(5));
        assertEquals(-1, S.byKey(0));
        // the Fusion Conductor: Pulse is the fifth row, though its saved int is 3
        assertEquals(code(C, ALWAYS_OFF), C.byKey(4));
        assertEquals(code(C, PULSE), C.byKey(5));
        for (int k = 1; k <= CEL.size(); k++) assertEquals(CEL.code(CEL.choices().get(k - 1)), CEL.byKey(k));
    }

    @Test
    void aPickIsTheStepsFromTheModeNow() {
        for (RedstoneControl c : new RedstoneControl[]{S, C, CEL, RedstoneControl.LIGHT})
            for (int from = 0; from < c.size(); from++)
                for (int to = 0; to < c.size(); to++) {
                    int d = c.delta(from, to);
                    assertEquals(to, c.step(from, d), "from " + from + " to " + to);
                    if (from == to) assertEquals(0, d);
                }
    }

    /** #487: the stop line a block shows while its server says the control stops it agrees with the idle line. */
    @Test
    void stopLineMatchesIdleLine() {
        for (RedstoneControl.Mode m : S.modes()) {
            int code = code(S, m);
            for (int sig : new int[]{0, 15})
                if (S.idleKey(code, sig) != null) {
                    assertEquals(S.idleKey(code, sig), S.stopKey(code), m.id + " signal " + sig);
                    assertEquals(S.state(code, sig).status, S.stopState(code), m.id + " signal " + sig);
                    assertEquals(S.stopKey(code), S.stopLine(code).key());
                }
        }
        assertEquals(RedstoneControl.CONTROL + ".idle.off", S.stopKey(code(S, ALWAYS_OFF)));
        assertEquals(StatusState.STOPPED, S.stopState(code(S, ALWAYS_OFF)));
        assertEquals(StatusState.WAITING, S.stopState(code(S, WITH_SIGNAL)));
        assertFalse(S.stopKey(code(S, WITH_SIGNAL)).contains("redstone control"));
    }
}
