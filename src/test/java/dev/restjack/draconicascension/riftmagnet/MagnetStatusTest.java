package dev.restjack.draconicascension.riftmagnet;

import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #101: the magnet's state codes get the shared status box states. */
class MagnetStatusTest {
    @Test
    void codesMapToStates() {
        assertEquals(StatusState.WORKING, MagnetLogic.statusState("running"));
        assertEquals(StatusState.WAITING, MagnetLogic.statusState("full"));
        assertEquals(StatusState.WAITING, MagnetLogic.statusState("no_channel_power"));
        assertEquals(StatusState.STOPPED, MagnetLogic.statusState("no_power"));
        assertEquals(StatusState.STOPPED, MagnetLogic.statusState("redstone"));
        assertEquals(StatusState.STOPPED, MagnetLogic.statusState("off"));
    }
}
