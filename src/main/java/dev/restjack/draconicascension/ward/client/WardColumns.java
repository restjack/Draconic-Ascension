package dev.restjack.draconicascension.ward.client;

/**
 * The Ward Crystal's Wards list columns (#276, as {@code NetColumns} for the Rift network list, #268): Position, Tier,
 * Chunks, OP/t, Status. Each column's left x and width inside a row; the header adds the row's left edge
 * ({@link #ROW_LEFT} from the page). Chunks and OP/t are right-aligned numbers. Plain numbers, so a test checks the gaps.
 * <p>
 * #276: Tier ("Draconic", 44 px in the pixel font) ran into Chunks ("63/100") and the OP/t and Status headers almost
 * touched. Now every column keeps at least 2 px to the next, and OP/t and Status a group gap.
 */
public final class WardColumns {
    private WardColumns() {}

    public static final int POS = 0, TIER = 1, CHUNKS = 2, DRAW = 3, STATE = 4;
    /** Left x of each column inside a row (the Locate eye sits left of Position). */
    static final int[] X = {15, 73, 119, 163, 198};
    /** Width of each column. */
    static final int[] W = {56, 44, 42, 30, 57};
    /** A row's width (the 259 px list, less its 1 px edges) and its left edge from the page's left. */
    static final int ROW_W = 257, ROW_LEFT = 25;
    /** The gap between OP/t's right-aligned numbers and Status's words (style guide 1b: 4 to 6 px between groups). */
    static final int DRAW_STATE_GAP = 5;

    public static int x(int col) {
        return X[col];
    }

    public static int w(int col) {
        return W[col];
    }

    /** The header label's x on the page. */
    public static int headerX(int col) {
        return ROW_LEFT + X[col];
    }

    /** Right-aligned columns (Chunks, OP/t); the others are left-aligned. */
    public static boolean right(int col) {
        return col == CHUNKS || col == DRAW;
    }
}
