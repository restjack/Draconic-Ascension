package dev.restjack.draconicascension.quarry.client;

import java.util.List;

/**
 * #528: the Quarry screen's Job page, laid out in plain numbers (no client classes) so {@code QuarryJobLayoutTest} can
 * check that nothing overlaps and every switch name fits, in both fonts. The page never moves a part with the job's
 * state (running, stopped, finished, waiting): only words change, so one layout holds for every state.
 * <p>
 * Under the stats and the queue line: on the left the heads, map and ores lines, then the switches (Alerts and Beacon
 * on one row, Stop at finds alone on the next, so its longer name has room); on the right the map, and under it the
 * Restore button (#527) on a row of its own.
 */
public final class QuarryJobLayout {
    /** A part of the page: x, y (from the window's corner), width and height. */
    public record Rect(String name, int x, int y, int w, int h) {
        public int right() {
            return x + w;
        }

        public int bottom() {
            return y + h;
        }

        public boolean overlaps(Rect o) {
            return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
        }
    }

    /** {@code FlatButton.SWITCH_W} and {@code SWITCH_H}; a switch row's name starts {@value #LABEL_GAP} px after its switch. */
    public static final int SWITCH_W = 20, SWITCH_H = 10, LABEL_GAP = 4;
    /** The map's width, and the space between the left column and it. */
    public static final int MAP_W = 86, COL_GAP = 4;
    /** The Restore button's height, and the space between it and the map above it. */
    public static final int FILL_H = 13, FILL_GAP = 3;
    /** The Alerts cell's width on the first switch row; Beacon takes the rest of the left column. */
    public static final int ALERTS_W = 58;
    /** A text line's and a switch name's height. */
    public static final int TEXT_H = 9;

    public final int x, w, pageY, buttonsY;
    /** The stats card's height (5 rows). */
    public final int statsH;
    public final Rect stats, queue, heads, map, ores, mapBox, fill, alerts, alertsName, beacon, beaconName, finds, findsName;

    /**
     * The page from the screen's numbers: its left {@code x} and width {@code w}, the page's top {@code pageY}, the
     * Start / Stop row's top {@code buttonsY} and the stats card's height {@code statsH}.
     */
    public QuarryJobLayout(int x, int w, int pageY, int buttonsY, int statsH) {
        this.x = x;
        this.w = w;
        this.pageY = pageY;
        this.buttonsY = buttonsY;
        this.statsH = statsH;
        stats = new Rect("stats", x, pageY + 13, w, statsH);
        queue = new Rect("queue line", x, pageY + 15 + statsH, w, TEXT_H);
        int my = queue.bottom() + 3, colW = leftW();
        int fillY = buttonsY - 3 - FILL_H;
        mapBox = new Rect("map", x + w - MAP_W, my, MAP_W, fillY - FILL_GAP - my);
        fill = new Rect("Restore button", x + w - MAP_W, fillY, MAP_W, FILL_H);
        heads = new Rect("heads line", x, my + 2, colW, TEXT_H);
        map = new Rect("map line", x, my + 13, colW, TEXT_H);
        ores = new Rect("ores line", x, my + 24, colW, TEXT_H);
        int iy = buttonsY - 33;
        alerts = new Rect("Alerts switch", x, iy + 3, SWITCH_W, SWITCH_H);
        alertsName = new Rect("Alerts name", x + SWITCH_W + LABEL_GAP, iy + 4, ALERTS_W - SWITCH_W - LABEL_GAP - 2, TEXT_H);
        beacon = new Rect("Beacon switch", x + ALERTS_W, iy + 3, SWITCH_W, SWITCH_H);
        beaconName = new Rect("Beacon name", x + ALERTS_W + SWITCH_W + LABEL_GAP, iy + 4, colW - ALERTS_W - SWITCH_W - LABEL_GAP, TEXT_H);
        finds = new Rect("Stop at finds switch", x, iy + 18, SWITCH_W, SWITCH_H);
        findsName = new Rect("Stop at finds name", x + SWITCH_W + LABEL_GAP, iy + 19, colW - SWITCH_W - LABEL_GAP, TEXT_H);
    }

    /** The left column's width (the text lines and the switches). */
    public int leftW() {
        return w - MAP_W - COL_GAP;
    }

    /** Every part, for the overlap check. */
    public List<Rect> all() {
        return List.of(stats, queue, heads, map, ores, mapBox, fill, alerts, alertsName, beacon, beaconName, finds, findsName);
    }
}
