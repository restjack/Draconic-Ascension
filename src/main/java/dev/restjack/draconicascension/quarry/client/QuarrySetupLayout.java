package dev.restjack.draconicascension.quarry.client;

import dev.restjack.draconicascension.quarry.QuarryMath;

import java.util.List;

/**
 * #538: the Quarry screen's Setup page, one layout for every shape, in plain numbers (no client classes) so
 * {@code QuarrySetupLayoutTest} can check that each shape's rows and its estimate fit above the Start row.
 * <p>
 * Every shape starts with Shape and Where (with Mark for a Box or a Tunnel) and ends with Show area and the estimate;
 * only the rows between differ:
 * <ul>
 *   <li>Lane: Length, Depth to Y (Max), Mine.</li>
 *   <li>Box: Start after, Size (w x l), Top Y, Depth to Y (Max), Quick shape, Mine.</li>
 *   <li>Tunnel: Start after, Size (across and high x long), Floor at Y, Floor and lights (a Tunnel always digs).</li>
 *   <li>#586 Flatten: Start after, Size (w x l), Level at Y (a Flatten always digs and fills; no Mine row).</li>
 * </ul>
 */
public final class QuarrySetupLayout {
    private QuarrySetupLayout() {}

    /** A Setup row's height; a row's controls sit 1 px under its top. */
    public static final int PITCH = 14;
    /** The estimate's two lines, and the space above them. */
    public static final int EST_LINE = 10, EST_GAP = 2;

    /** The Setup page's rows. */
    public enum Row { SHAPE, WHERE, AFTER, LENGTH, SIZE, TOP, DEPTH, FLOOR_Y, LIGHTS, QUICK, MINE, SHOW, LEVEL }

    /** A shape's rows, top to bottom. */
    public static List<Row> rows(int mode) {
        return switch (mode) {
            case QuarryMath.BOX -> List.of(Row.SHAPE, Row.WHERE, Row.AFTER, Row.SIZE, Row.TOP, Row.DEPTH, Row.QUICK, Row.MINE, Row.SHOW);
            case QuarryMath.TUNNEL -> List.of(Row.SHAPE, Row.WHERE, Row.AFTER, Row.SIZE, Row.FLOOR_Y, Row.LIGHTS, Row.SHOW);
            case QuarryMath.FLAT -> List.of(Row.SHAPE, Row.WHERE, Row.AFTER, Row.SIZE, Row.LEVEL, Row.SHOW); // #586
            default -> List.of(Row.SHAPE, Row.WHERE, Row.LENGTH, Row.DEPTH, Row.MINE, Row.SHOW);
        };
    }

    /** The top of {@code r} in this shape (from the window's corner; {@code pageY}: the page's top), or -1 when it has none. */
    public static int y(int mode, Row r, int pageY) {
        int i = rows(mode).indexOf(r);
        return i < 0 ? -1 : pageY + i * PITCH;
    }

    /** The estimate's first line in this shape. */
    public static int estimateY(int mode, int pageY) {
        return pageY + rows(mode).size() * PITCH + EST_GAP;
    }

    /** The bottom of the estimate's second line: must stay above the Start row. */
    public static int bottom(int mode, int pageY) {
        return estimateY(mode, pageY) + 2 * EST_LINE;
    }
}
