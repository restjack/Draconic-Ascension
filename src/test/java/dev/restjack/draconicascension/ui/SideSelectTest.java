package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.ui.SideControl.Mode.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** #185: the sides picker's select mode and the one state a face shows for several kinds. */
class SideSelectTest {
    @Test
    void selectModeAlwaysPicks() {
        assertEquals(SideSelect.Action.PICK, SideSelect.action(true, 0));
        assertEquals(SideSelect.Action.PICK, SideSelect.action(true, 1), "right-click picks too, it never steps a state");
        assertEquals(SideSelect.Action.NEXT, SideSelect.action(false, 0), "the Vault and Tank keep next / back");
        assertEquals(SideSelect.Action.BACK, SideSelect.action(false, 1));
    }

    @Test
    void summaryOfKinds() {
        assertEquals(OFF, SideSelect.summary(List.of()));
        assertEquals(OFF, SideSelect.summary(List.of(OFF, OFF, OFF)));
        assertEquals(IN, SideSelect.summary(List.of(IN, OFF, IN)));
        assertEquals(OUT, SideSelect.summary(List.of(OFF, OUT, OFF)));
        assertEquals(BOTH, SideSelect.summary(List.of(IN, OUT, OFF)), "redstone In and items Out");
        assertEquals(BOTH, SideSelect.summary(List.of(BOTH)));
    }
}
