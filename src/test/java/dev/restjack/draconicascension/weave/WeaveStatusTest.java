package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #80: the Weave's status line, shared by the screen and Jade (#138), picks the most serious state first. */
class WeaveStatusTest {
    private static void is(StatusLine l, StatusState state, String key, String... args) {
        assertEquals(state, l.state());
        assertEquals(WeaveLogic.SUM + key, l.key());
        assertEquals(List.of(args), l.args());
    }

    @Test
    void mostSeriousFirst() {
        is(WeaveLogic.status(true, 0, 0, 2, 1, 0), StatusState.STOPPED, "problem", "2");
        is(WeaveLogic.status(true, 0, 0, 0, 1, 0), StatusState.WAITING, "held", "1");
        is(WeaveLogic.status(true, 0, 0, 0, 0, 0), StatusState.WAITING, "no_sides");
        is(WeaveLogic.status(true, 0, 2, 0, 0, 0), StatusState.WAITING, "no_links");
        is(WeaveLogic.status(true, 1, 2, 0, 0, 3), StatusState.WORKING, "working", "3");
    }

    @Test
    void anEndWithNothingOnItsColourWaits() {
        is(WeaveLogic.status(true, 1, 1, 0, 0, 1, 1), StatusState.WAITING, "lone", "1");
        is(WeaveLogic.status(true, 0, 1, 0, 0, 1, 1), StatusState.WAITING, "no_links");
    }

    @Test
    void aRelayHasNoSidesToSet() {
        is(WeaveLogic.status(false, 0, 0, 0, 0, 0), StatusState.WAITING, "no_links");
        is(WeaveLogic.status(false, 2, 0, 0, 0, 0), StatusState.WORKING, "working", "0");
    }

    /** #192: a thread stopped by a claim or Ward Crystal says "protected"; any other broken end keeps the plain line. */
    @Test
    void protectedThreadsSaySo() {
        is(WeaveLogic.status(true, 1, 2, 1, 1, 0, 0, 1), StatusState.STOPPED, "protected", "1");
        is(WeaveLogic.status(true, 1, 3, 2, 1, 0, 0, 1), StatusState.STOPPED, "problem", "2");
        is(WeaveLogic.status(true, 1, 2, 0, 0, 0, 0, 1), StatusState.WORKING, "working", "1");
    }
}
