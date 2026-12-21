package dev.restjack.draconicascension.quarry.client;

/**
 * #535: the Quarry settings side window's sizes, in plain numbers so {@code QuarrySettingsLayoutTest} can check that the
 * words fit: a label column, then the Alerts and Sound volume strips; the Beacon and Keep structures and geodes switch
 * rows (a switch and its name) between them; #554: the Heads strip; #584: Access; #583: the Show on map switch; #520:
 * the Auto-throttle switch and the Power cap steps last.
 */
public final class QuarrySettingsLayout {
    private QuarrySettingsLayout() {}

    /** The window's width and height (title band and the 4 px margins in), and its body's width. */
    public static final int W = 220, ROWS = 9, H = 18 + ROWS * 18 + 6, BODY_W = W - 8;
    /** #584: the Access row, after Heads. */
    public static final int ACCESS_ROW = 5;
    /** #583: the Show on map switch row, after Access. */
    public static final int MAP_ROW = 6;
    /** #520 option 5: the Auto-throttle switch row; option 6: the Power cap row ("-", the typed box, "+", then its note). */
    public static final int THROTTLE_ROW = 7, CAP_ROW = 8;
    /** #520 option 6: the Power cap's typed box. */
    public static final int CAP_BOX_W = 40;
    /** The label column, and the strips after it. */
    public static final int LABEL_W = 46, STRIP_W = BODY_W - LABEL_W;
}
