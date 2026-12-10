package dev.restjack.draconicascension.ui;

/**
 * The columns of the Sides list rows (#288; {@link SidesPicker}, full layout): the side's name, its detail ("? mB/t ·
 * any fluid"), a "!" warning and the state word. The detail starts after the widest name and ends before the widest
 * word, so a detail too long for the row is cut ({@link TextTrim}) at the same place on every row, and the "!" has its
 * own column with a gap on both sides (it sat right against the cut "..."). Plain Java ({@code SideRowFitTest}).
 */
public final class SideRowFit {
    private SideRowFit() {}

    /** The gap between columns, in pixels. */
    public static final int GAP = 3;

    /**
     * Where each column sits, in pixels from the row's left edge: the detail at {@code detailX}, at most {@code detailW}
     * wide; the "!" at {@code warnX}; the state word ends {@link #GAP} before the row's right edge.
     */
    public record Columns(int detailX, int detailW, int warnX) {}

    /**
     * @param rowW       the row's width
     * @param nameX      where the names start
     * @param widestName the widest of the six side names
     * @param widestWord the widest state word the block offers (Off / In / Out / Both)
     * @param warnW      the width of the "!"
     * @param anyWarn    some row shows a "!": every row keeps room for it, so all rows cut alike
     */
    public static Columns of(int rowW, int nameX, int widestName, int widestWord, int warnW, boolean anyWarn) {
        int detailX = nameX + widestName + GAP;
        int wordX = rowW - GAP - widestWord;
        int warnX = wordX - GAP - warnW;
        int detailEnd = (anyWarn ? warnX : wordX) - GAP;
        return new Columns(detailX, Math.max(0, detailEnd - detailX), warnX);
    }
}
