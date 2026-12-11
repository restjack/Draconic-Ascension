package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #370: tooltip lines wrap to the room beside the mouse, at most {@link TooltipWidth#MAX}. */
class TooltipWidthTest {
    @Test
    void wideScreenGetsTheCap() {
        assertEquals(TooltipWidth.MAX, TooltipWidth.of(1000, 300));
    }

    @Test
    void nearTheRightEdgeTheLeftSideIsUsed() {
        // a 480 wide screen, mouse at 400: 64 px right, 372 px left: the positioner flips, the cap applies
        assertEquals(TooltipWidth.MAX, TooltipWidth.of(480, 400));
    }

    @Test
    void aNarrowWindowWrapsToTheWiderSide() {
        int w = 240, x = 120, wrap = TooltipWidth.of(w, x);
        assertTrue(wrap < TooltipWidth.MAX);
        // the text fits on one side: right of the mouse or flipped to its left
        boolean right = x + TooltipWidth.RIGHT_GAP + wrap + TooltipWidth.EDGE <= w, left = x - TooltipWidth.LEFT_GAP - wrap - TooltipWidth.EDGE >= 0;
        assertTrue(right || left, "wrap " + wrap);
    }

    @Test
    void neverBelowTheMinimum() {
        assertEquals(TooltipWidth.MIN, TooltipWidth.of(50, 25));
    }
}
