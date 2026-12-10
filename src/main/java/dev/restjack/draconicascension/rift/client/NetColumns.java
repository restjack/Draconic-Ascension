package dev.restjack.draconicascension.rift.client;

/**
 * The Rift Crystal network list's columns (#238, #268): Where, What, In, Out, State. Each column's left x and width inside a
 * row; the header adds the row's left edge ({@link #ROW_LEFT} from the page). In and Out are right-aligned numbers, so
 * State, left-aligned, keeps a clear gap after Out. Plain numbers, so a test checks the gaps.
 */
public final class NetColumns {
    private NetColumns() {}

    public static final int WHERE = 0, WHAT = 1, IN = 2, OUT = 3, STATE = 4;
    /**
     * Left x of each column inside a row. #268: Where gave 7 px to State (Where 80 still holds "OW -1234 -5678", its gap
     * to What is 2 px like In / Out), so State holds its icon and "unloaded" in the pixel font.
     */
    static final int[] X = {15, 97, 144, 176, 211};
    /** Width of each column. */
    static final int[] W = {80, 45, 30, 30, 60};
    /** A row's width (the 273 px list, less its 1 px edges) and its left edge from the page's left. */
    static final int ROW_W = 271, ROW_LEFT = 25;
    /** The gap between Out's right-aligned numbers and State's words (style guide 1b: 4 to 6 px between groups). */
    static final int OUT_STATE_GAP = 5;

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
}
