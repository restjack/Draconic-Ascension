package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** #101: every Rift status code has a status box state; the words say the state first, the reason in brackets. */
class RiftStatusTest {
    @Test
    void codesMapToStates() {
        for (String w : new String[]{"running", "rate_limit", "void"}) assertEquals(StatusState.WORKING, RiftLogic.statusState(w), w);
        for (String w : new String[]{"no_channel", "no_input", "no_output", "other_unloaded", "out_of_range", "no_power", "full", "empty",
                "outputs_full", "balanced", "alone", "unloaded"}) assertEquals(StatusState.WAITING, RiftLogic.statusState(w), w);
        for (String w : new String[]{"channel_gone", "no_access", "disabled", "redstone", "forbidden"}) assertEquals(StatusState.STOPPED, RiftLogic.statusState(w), w);
    }

    @Test
    void wordsHaveNoColonReasons() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        Matcher m = Pattern.compile("\"hud\\.draconicascension\\.rift\\.status\\.(\\w+)\": \"([^\"]*)\"").matcher(lang);
        int n = 0;
        while (m.find()) {
            n++;
            assertFalse(m.group(2).contains(": "), m.group(1) + ": reason after a colon, use brackets");
        }
        assertTrue(n >= 18, "status words found: " + n);
    }
}
