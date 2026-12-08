package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #130: the DA-wide message choice. One of the status line and the pop-ups always shows. */
class MessageStyleTest {
    @Test
    void switchesNeverTurnBothOff() {
        for (MessageStyle s : MessageStyle.values()) {
            for (boolean on : new boolean[]{false, true}) {
                MessageStyle a = s.withLine(on), b = s.withPopup(on);
                assertTrue(a.line() || a.popup(), s + " line " + on);
                assertTrue(b.line() || b.popup(), s + " popup " + on);
                assertEquals(on, a.line(), "the line switch does what was asked");
                assertEquals(on, b.popup(), "the pop-up switch does what was asked");
            }
        }
        assertEquals(MessageStyle.POPUP, MessageStyle.LINE.withLine(false), "line off: the pop-ups come back");
        assertEquals(MessageStyle.LINE, MessageStyle.POPUP.withPopup(false), "pop-ups off: the line comes on");
        assertEquals(MessageStyle.BOTH, MessageStyle.POPUP.withLine(true), "the other one stays on");
        assertEquals(MessageStyle.POPUP, MessageStyle.BOTH.withLine(false));
    }

    @Test
    void ofReadsTwoSwitches() {
        assertEquals(MessageStyle.POPUP, MessageStyle.of(false, true));
        assertEquals(MessageStyle.LINE, MessageStyle.of(true, false));
        assertEquals(MessageStyle.BOTH, MessageStyle.of(true, true));
        assertEquals(MessageStyle.POPUP, MessageStyle.of(false, false), "both off reads as pop-ups");
        assertEquals(MessageStyle.POPUP, MessageStyle.DEFAULT, "the Vault's old default");
    }
}
