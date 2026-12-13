package dev.restjack.draconicascension.rift;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.RedstoneControl;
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

    /** #490: a member row carries its redstone mode code only with a redstone stop, so the list can name the stop. */
    @Test
    void memberRowCarriesRedstoneCode() {
        JsonObject stopped = new JsonObject();
        RiftLogic.memberStatus(stopped, "redstone", 3);
        assertEquals("redstone", RiftLogic.memberStatusCode(stopped));
        assertEquals(3, RiftLogic.memberRedstone(stopped));

        JsonObject running = new JsonObject();
        RiftLogic.memberStatus(running, "running", 3);
        assertFalse(running.has(RiftLogic.MEMBER_RS), "no code on a row the Control does not stop: the packet stays small");
        assertEquals(0, RiftLogic.memberRedstone(running));

        JsonObject unloaded = new JsonObject();
        RiftLogic.memberStatus(unloaded, "redstone", 1);
        unloaded.addProperty("ld", false);
        assertEquals("unloaded", RiftLogic.memberStatusCode(unloaded), "an unloaded member says unloaded");
        assertEquals("unloaded", RiftLogic.memberStatusCode(new JsonObject()), "a row without a status reads as unloaded");
    }

    /** #490: the member list and the device HUD use the Control panel's words for a redstone stop. */
    @Test
    void redstoneStopUsesControlWords() {
        RedstoneControl rc = RedstoneControl.STANDARD;
        int off = rc.code(RedstoneControl.Mode.ALWAYS_OFF), with = rc.code(RedstoneControl.Mode.WITH_SIGNAL),
                without = rc.code(RedstoneControl.Mode.WITHOUT_SIGNAL);
        assertEquals(RedstoneControl.CONTROL + ".idle.off", RiftLogic.statusKey("redstone", off));
        assertEquals(RedstoneControl.CONTROL + ".idle.needs_signal", RiftLogic.statusKey("redstone", with));
        assertEquals(RedstoneControl.CONTROL + ".idle.needs_no_signal", RiftLogic.statusKey("redstone", without));
        assertEquals(StatusState.STOPPED, RiftLogic.statusState("redstone", off), "Always off is red");
        assertEquals(StatusState.WAITING, RiftLogic.statusState("redstone", with), "waiting for redstone is amber");
        assertEquals(RiftLogic.STATUS + "running", RiftLogic.statusKey("running", off), "other statuses keep their words");

        JsonObject row = new JsonObject();
        RiftLogic.memberStatus(row, "redstone", without);
        assertEquals(RedstoneControl.CONTROL + ".idle.needs_no_signal",
                RiftLogic.statusKey(RiftLogic.memberStatusCode(row), RiftLogic.memberRedstone(row)));
    }

    /** #490: the old "Stopped (redstone control)" Rift word is gone; nothing may name it again. */
    @Test
    void oldRedstoneWordGone() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        assertFalse(lang.contains("\"hud.draconicascension.rift.status.redstone\""));
    }
}
