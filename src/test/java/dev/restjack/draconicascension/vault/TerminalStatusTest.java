package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #119: the Vault Terminal's status line: power draw, no power, and the 8-block limit. */
class TerminalStatusTest {
    private static final String K = "screen.draconicascension.rift_list.status.";

    @Test
    void readyShowsTheDraw() {
        StatusLine l = TerminalStatus.of(1_000_000, 100, 9);
        assertEquals(StatusState.WORKING, l.state());
        assertEquals(K + "ready", l.key());
        assertEquals(List.of("100"), l.args());
        assertEquals(List.of("1.5k"), TerminalStatus.of(1_000_000, 1_500, 0).args());
    }

    @Test
    void noPowerWinsOverDistance() {
        // the same rule as the open refusal: less than one tick's use is no power
        assertEquals(K + "no_power", TerminalStatus.of(99, 100, 0).key());
        assertEquals(K + "no_power", TerminalStatus.of(0, 0, 0).key());
        assertEquals(K + "no_power", TerminalStatus.of(0, 100, 100 * 100).key());
        assertEquals(StatusState.STOPPED, TerminalStatus.of(0, 100, 0).state());
    }

    @Test
    void warnsNearTheLimitThenStops() {
        assertEquals(StatusState.WORKING, TerminalStatus.of(1000, 100, 6 * 6).state());
        StatusLine near = TerminalStatus.of(1000, 100, 7 * 7);
        assertEquals(StatusState.WAITING, near.state());
        assertEquals(K + "near", near.key());
        assertEquals(List.of("8"), near.args());
        assertEquals(StatusState.WAITING, TerminalStatus.of(1000, 100, 64).state()); // exactly 8 blocks still works
        StatusLine far = TerminalStatus.of(1000, 100, 64.01);
        assertEquals(StatusState.STOPPED, far.state());
        assertEquals(K + "too_far", far.key());
    }

    @Test
    void reachMatchesTheServer() {
        assertEquals(64, TerminalStatus.REACH_SQ);
    }

    @Test
    void distanceAloneForTheVaultScreen() { // #176: a vault screen the terminal opened warns too
        assertEquals(null, TerminalStatus.distance(6 * 6));
        assertEquals(K + "near", TerminalStatus.distance(7 * 7).key());
        assertEquals(K + "too_far", TerminalStatus.distance(9 * 9).key());
        assertEquals(StatusState.STOPPED, TerminalStatus.distance(9 * 9).state());
    }
}
