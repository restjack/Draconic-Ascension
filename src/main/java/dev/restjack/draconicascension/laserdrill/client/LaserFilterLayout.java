package dev.restjack.draconicascension.laserdrill.client;

import dev.restjack.draconicascension.laserdrill.LaserFilter;

/**
 * #392: the Laser Drill filter screen's rows under the boxes, laid out from measured text widths so a label never runs
 * under the pill or buttons beside it, in either font. Plain numbers only (no client classes), so
 * {@code LaserFilterLayoutTest} checks it with both fonts' widths.
 */
public final class LaserFilterLayout {
    /** A row's width: the boxes' width; rows start at the boxes' left edge. */
    public static final int ROW_W = LaserFilter.COLUMNS * LaserFilter.BOX;
    /** The picked box's Keep / Void / Chest pill; its Item / Tag button takes the rest of the row, 4 px after. */
    public static final int PICKED_PILL_W = 108;
    /** The space between a label and what is beside it. */
    public static final int GAP = 4;
    /** The Preset and Clear buttons' width and the space between them; they sit at the row's right end. */
    public static final int BUTTON_W = 44, BUTTON_GAP = 2;
    /** Where the Preset button starts in the row. */
    public static final int BUTTONS_X = ROW_W - 2 * BUTTON_W - BUTTON_GAP;

    private LaserFilterLayout() {
    }

    /**
     * The "Other drops" row: the pill sits at the row's right end and takes all the room the label leaves (never less
     * than {@code pillNeed}, its words with their margins); the label gets the room left of it. Returns
     * {pill's x in the row, pill's width, label's room}.
     */
    public static int[] otherRow(int labelW, int pillNeed) {
        int pillW = Math.max(pillNeed, ROW_W - GAP - labelW);
        pillW = Math.min(pillW, ROW_W);
        int pillX = ROW_W - pillW;
        return new int[]{pillX, pillW, Math.max(0, pillX - GAP)};
    }

    /** The room the Filter switch row's label has: from after the switch to the Preset button. */
    public static int switchLabelRoom(int switchW) {
        return BUTTONS_X - (switchW + 4) - GAP;
    }
}
