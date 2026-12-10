package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.monitor.CoreMonitorLayout.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #257: the Core Monitor's settings pages keep 2 px between rows and chips and between the last row and its card's edge
 * (style guide 1b), and 4 px above the status box ({@link CoreMonitorLayout}).
 */
class CoreMonitorRowsTest {
    private static final int GAP = 2, GROUP_GAP = 4, TIERS = 8, STEPPER_H = 12;

    @Test
    void pickRowsHaveAGap() {
        assertTrue(PICK_STEP - PICK_H >= GAP, "pick rows touch");
    }

    /** Alerts: the ways and their Test buttons (the buttons were 12 px on a 12 px step). */
    @Test
    void alertRowsFitTheirCard() {
        int ways = Alerts.Channel.values().length;
        int lastBottom = ALERT_ROW_Y + (ways - 1) * PICK_STEP + PICK_H;
        assertTrue(lastBottom <= ALERTS_Y + ALERTS_H - GAP, "last Test button on the card edge: " + lastBottom);
    }

    /** Control: "All tiers" T1-T8 chips in two columns (were 11 px on a 12 px step). */
    @Test
    void tierChipsClearTheStatusBox() {
        int lastBottom = TIER_Y + (TIERS / 2 - 1) * PICK_STEP + PICK_H;
        assertTrue(lastBottom <= STATUS_Y - GROUP_GAP, "tier chips reach the status box: " + lastBottom);
    }

    /** Redstone: "Alarm works" under "Redstone output", both cards with 2 px under their last row. */
    @Test
    void alarmWorksRowsFitTheirCard() {
        int outBottom = REDSTONE_Y + 12 + RedstoneOutput.MONITOR.size() * REDSTONE_ROW;
        assertTrue(outBottom + GROUP_GAP <= ALARM_Y, "Redstone output card runs into Alarm works");
        int n = RedstoneControl.STANDARD.size();
        int lastBottom = ALARM_ROW_Y + (n - 1) * PICK_STEP + PICK_H, cardBottom = ALARM_Y + 12 + n * PICK_STEP;
        assertTrue(lastBottom <= cardBottom - GAP, "last Alarm works row on the card edge");
        assertTrue(cardBottom <= STATUS_Y - GROUP_GAP, "Alarm works card reaches the status box: " + cardBottom);
    }

    /** Pylons: the Rate limits steppers clear the card's bottom edge (they sat on it). */
    @Test
    void rateLimitsClearTheirCard() {
        int rowsBottom = PYLON_ROW_Y + PYLON_ROWS * PYLON_ROW;
        assertTrue(rowsBottom <= PYLONS_Y + PYLONS_H - GAP, "pylon rows run past their card");
        assertTrue(PYLONS_Y + PYLONS_H + GROUP_GAP <= LIM_Y, "Pylons card runs into Rate limits");
        assertTrue(LIM_STEP_Y + STEPPER_H <= LIM_Y + LIM_H - GAP, "steppers on the Rate limits card's edge");
        assertTrue(LIM_Y + LIM_H <= STATUS_Y - GROUP_GAP, "Rate limits card reaches the status box");
    }
}
