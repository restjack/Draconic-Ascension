package dev.restjack.draconicascension.quarry.client;

/**
 * #535: the Quarry settings side window's sizes, in plain numbers so {@code QuarrySettingsLayoutTest} can check that the
 * words fit: a label column, then the Alerts and Sound volume strips; the Beacon and Keep structures and geodes switch
 * rows (a switch and its name) between them; #554: the Heads strip last.
 */
public final class QuarrySettingsLayout {
    private QuarrySettingsLayout() {}

    /** The window's width and height (title band and the 4 px margins in), and its body's width. */
    public static final int W = 220, ROWS = 6, H = 18 + ROWS * 18 + 6, BODY_W = W - 8;
    /** #584: the Access row, after Heads. */
    public static final int ACCESS_ROW = 5;
    /** The label column, and the strips after it. */
    public static final int LABEL_W = 46, STRIP_W = BODY_W - LABEL_W;
}
