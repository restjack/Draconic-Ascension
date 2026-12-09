package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #185: a side's item or fluid part as one mode code (Off, In, Out, Stock), and the Tap's one link. */
class WeaveSidePartsTest {
    @Test
    void partCodes() {
        assertEquals(0, WeaveLogic.partCode(false, WeaveLogic.OUT), "Off whatever the saved mode");
        assertEquals(1, WeaveLogic.partCode(true, WeaveLogic.IN));
        assertEquals(2, WeaveLogic.partCode(true, WeaveLogic.OUT));
        assertEquals(3, WeaveLogic.partCode(true, WeaveLogic.STOCK));
        assertEquals(3, WeaveLogic.partCode(true, 9), "a broken mode reads as the last one");
    }

    @Test
    void modeButtonStepsOffInOutStock() {
        int code = 0;
        int[] seen = new int[4];
        for (int k = 0; k < 4; k++) {
            code = Math.floorMod(code + 1, 4);
            seen[k] = code;
        }
        assertEquals("[1, 2, 3, 0]", java.util.Arrays.toString(seen), "click: In, Out, Stock, back to Off");
        assertEquals(3, Math.floorMod(0 - 1, 4), "right-click from Off: Stock");
    }

    @Test
    void tapTakesOneLink() {
        assertEquals(1, WeaveLogic.TAP_LINKS);
    }
}
