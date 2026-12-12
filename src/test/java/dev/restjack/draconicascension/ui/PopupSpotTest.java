package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #439: the Sides popup is centred on its window and always kept on the screen. */
class PopupSpotTest {
    @Test
    void fitsInsideTheWindowCentred() {
        // a 300 px popup on a 400 px window at 120: 50 px each side
        assertEquals(170, PopupSpot.at(120, 400, 300, 640));
    }

    @Test
    void widerThanTheWindowIsCentredWhenTheScreenHasRoom() {
        // the Repair Station case: the popup overhangs the window on both sides, but the screen holds it
        assertEquals(170, PopupSpot.at(220, 200, 300, 640));
    }

    @Test
    void smallScreenMovesItBackOnTheScreen() {
        // the window near the left edge of a narrow screen: centred would start at -30
        assertEquals(0, PopupSpot.at(20, 200, 300, 320));
        // near the right edge: centred would end past 320
        assertEquals(20, PopupSpot.at(150, 200, 300, 320));
    }

    @Test
    void popupBiggerThanTheScreenStartsAtTheEdge() {
        assertEquals(0, PopupSpot.at(10, 200, 400, 320));
    }

    @Test
    void staysWholeOnTheScreen() {
        for (int screen = 200; screen <= 700; screen += 7)
            for (int x = -50; x <= screen; x += 13) {
                double at = PopupSpot.at(x, 176, 290, screen);
                assertTrue(at >= 0, "left edge on screen");
                if (290 <= screen) assertTrue(at + 290 <= screen, "right edge on screen");
            }
    }
}
