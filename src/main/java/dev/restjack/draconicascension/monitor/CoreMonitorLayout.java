package dev.restjack.draconicascension.monitor;

/**
 * #257: the Core Monitor settings pages' layout (window-relative px), 2 px between the parts of a group and between a
 * card's last row and its edge, 4 px between groups (style guide 1b; {@code CoreMonitorRowsTest}). Pick rows and chips
 * (Alerts ways and Test, Alarm works, All tiers) are 11 px high, 13 px apart; the Rate limits card sits under a shorter
 * Pylons card so its steppers clear its bottom edge. Plain Java.
 */
final class CoreMonitorLayout {
    private CoreMonitorLayout() {}

    /** The window height and the status box's top (8 px in, 24 high, 6 px above the bottom). */
    static final int H = 236, STATUS_Y = H - 30;
    static final int PICK_H = 11, PICK_STEP = 13;
    static final int ALERTS_Y = 36, ALERTS_H = 64, ALERT_ROW_Y = ALERTS_Y + 12;
    static final int TIER_Y = 152;
    static final int REDSTONE_Y = 36, REDSTONE_ROW = 14, ALARM_Y = 136, ALARM_ROW_Y = ALARM_Y + 12;
    static final int PYLONS_Y = 36, PYLONS_H = 124, PYLON_ROW_Y = PYLONS_Y + 12, PYLON_ROW = 18, PYLON_ROWS = 6;
    static final int LIM_Y = 164, LIM_H = 38, LIM_STEP_Y = LIM_Y + 24;
}
