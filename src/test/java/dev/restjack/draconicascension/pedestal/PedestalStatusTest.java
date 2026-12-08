package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #101: the pedestal's status box line. */
class PedestalStatusTest {
    private static final String S = "screen.draconicascension.dislocator_pedestal.";

    private static void is(StatusState state, String key, StatusLine line) {
        assertEquals(state, line.state(), key);
        assertEquals(S + key, line.key());
    }

    @Test
    void linesInOrder() {
        is(StatusState.STOPPED, "locked", PedestalLogic.summary(false, "Ann", 3, true, false, 0));
        assertEquals("Ann", PedestalLogic.summary(false, "Ann", 3, true, false, 0).args().get(0));
        is(StatusState.WAITING, "sum.no_points", PedestalLogic.summary(true, "", 0, false, false, 0));
        is(StatusState.WORKING, "sum.open", PedestalLogic.summary(true, "", 2, true, true, -1));
        is(StatusState.WAITING, "sum.loading", PedestalLogic.summary(true, "", 2, false, true, -1));
        is(StatusState.STOPPED, "eta.never", PedestalLogic.summary(true, "", 2, false, false, -1));
        is(StatusState.WAITING, "eta.wait", PedestalLogic.summary(true, "", 2, false, false, 40));
        is(StatusState.WORKING, "sum.idle", PedestalLogic.summary(true, "", 2, false, false, 0));
        is(StatusState.WORKING, "sum.idle", PedestalLogic.summary(true, "", 2, false, false, Long.MAX_VALUE));
    }
}
