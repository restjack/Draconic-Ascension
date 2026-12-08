package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #101: the grinder's status codes (MobGrinderTile.ST_*, 0 to 4) get the shared status box states. */
class GrinderStatusTest {
    @Test
    void codesMapToStates() {
        assertEquals(StatusState.WORKING, GrinderLogic.statusState(1));
        assertEquals(StatusState.WAITING, GrinderLogic.statusState(0));
        assertEquals(StatusState.STOPPED, GrinderLogic.statusState(2));
        assertEquals(StatusState.STOPPED, GrinderLogic.statusState(3));
        assertEquals(StatusState.STOPPED, GrinderLogic.statusState(4));
    }
}
