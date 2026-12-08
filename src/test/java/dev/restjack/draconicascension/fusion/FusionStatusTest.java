package dev.restjack.draconicascension.fusion;

import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** #101, #156: the Fusion Conductor's status texts map to status box states, picked on the server. */
class FusionStatusTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension/fusion");

    private static StatusState of(String word) {
        return FusionStatus.state(FusionStatus.PREFIX + word, false);
    }

    @Test
    void keysMapToStates() {
        for (String w : new String[]{"waiting", "rs_wait_high", "rs_wait_pulse", "output_full", "batch_done"})
            assertEquals(StatusState.WAITING, of(w), w);
        for (String w : new String[]{"disabled", "no_core", "paused", "rs_wait_low", "rs_wait_off", "return_full", "hand_catalyst",
                "foreign", "missing", "injectors", "no_recipe"})
            assertEquals(StatusState.STOPPED, of(w), w);
    }

    @Test
    void craftingIsWorkingWhateverTheText() {
        assertEquals(StatusState.WORKING, FusionStatus.state("", true));
        assertEquals(StatusState.WORKING, FusionStatus.state(FusionStatus.PREFIX + "no_core", true));
    }

    @Test
    void otherTextsAreStopped() {
        assertEquals(StatusState.STOPPED, FusionStatus.state("", false)); // the core's own refusal text
        assertEquals(StatusState.STOPPED, FusionStatus.state(null, false));
        assertEquals(StatusState.STOPPED, FusionStatus.state("fusion_status.draconicevolution.charging", false));
    }

    /** Every status word the tile sets has its state listed above (a new one must be placed on purpose). */
    @Test
    void everyStatusTheTileSetsIsKnown() throws IOException {
        String tile = Files.readString(SRC.resolve("TileFusionConductor.java"));
        Matcher m = Pattern.compile("\"" + Pattern.quote(FusionStatus.PREFIX) + "(\\w+)\"").matcher(tile);
        java.util.Set<String> known = java.util.Set.of("waiting", "rs_wait_high", "rs_wait_pulse", "output_full", "batch_done", "disabled",
                "no_core", "paused", "rs_wait_low", "rs_wait_off", "return_full", "hand_catalyst", "foreign", "missing", "injectors", "no_recipe");
        int n = 0;
        while (m.find()) {
            n++;
            assertTrue(known.contains(m.group(1)), "status " + m.group(1) + " has no tested state");
        }
        assertTrue(n >= 15, "status keys found: " + n);
    }

    /** The tile sends the state ("ss") and no own colours; the screen's Auto / Push / Power words use the theme colours. */
    @Test
    void serverPicksTheStateAndScreenUsesThemeColours() throws IOException {
        String tile = Files.readString(SRC.resolve("TileFusionConductor.java"));
        assertTrue(tile.contains("new ManagedString(StatusState.JSON"), "tile syncs the state under \"ss\"");
        assertTrue(tile.contains("FusionStatus.state("), "tile picks the state");
        for (String line : tile.split("\n"))
            if (line.contains(FusionStatus.PREFIX)) assertFalse(line.contains("withStyle(ChatFormatting."), "status with its own colour: " + line.strip());
        String gui = Files.readString(SRC.resolve("FusionConductorGui.java"));
        assertFalse(gui.contains("on ? ChatFormatting.GREEN : ChatFormatting.RED"), "toggle words use raw GREEN / RED");
        assertTrue(gui.contains("tile.statusState.get()"), "screen reads the server's state");
    }
}
