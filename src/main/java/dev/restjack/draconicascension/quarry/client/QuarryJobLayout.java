package dev.restjack.draconicascension.quarry.client;

import java.util.ArrayList;
import java.util.List;

/**
 * The Quarry screen's Jobs tab (#534, Job and Queue in one; #528 made the first plain-numbers layout), laid out in plain
 * numbers (no client classes) so {@code QuarryJobLayoutTest} can check that nothing overlaps and the words fit, in both
 * fonts.
 * <p>
 * On top the card, the full width: five text lines, the second a progress bar and its words. Under it the Up next list
 * (heading, a row per queued job with its time and up / down / remove, the total line) on the left and the job's map on
 * the right, with the map's legend along the bottom. Without a map (no job, or a one-chunk job) the list takes the whole
 * width and there is no legend: {@link #rows(boolean)} and friends take {@code map}. The four buttons (Start, Stop,
 * Cancel job, Restore) sit on the button row; Setup has its own two ({@link #setupButtons}).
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

    /** One Up next row: its words, its time, and the up, down and remove buttons. */
    public record Row(Rect text, Rect time, Rect up, Rect down, Rect remove) {
        public List<Rect> all() {
            return List.of(text, time, up, down, remove);
        }
    }

    /** A text line's height, and the step between the card's lines. */
    public static final int TEXT_H = 9, LINE = 10;
    /** The card's height and its inner margin. */
    public static final int CARD_H = 54, PAD = 4;
    /** The progress bar's width and height. */
    public static final int BAR_W = 50, BAR_H = 5;
    /** The map's width, and the space between the list and it. */
    public static final int MAP_W = 64, COL_GAP = 4;
    /** An Up next row's step, its small buttons' size, and its time's width. */
    public static final int ROW = 10, SMALL_W = 12, SMALL_H = 10, TIME_W = 36;
    /** Rows in the list ({@code QuarryMath.QUEUE_MAX}). */
    public static final int ROWS = 6;
    /** The button row's height and the space between its buttons. */
    public static final int BUTTON_H = 16, BUTTON_GAP = 4;
    /** The Jobs tab's buttons' widths: Start, Stop, Cancel job, Restore. */
    public static final int[] JOB_BUTTONS = {50, 34, 62, 50};
    /** Setup's buttons' widths: Start, Add to queue. */
    public static final int[] SETUP_BUTTONS = {64, 90};

    public final int x, w, pageY, buttonsY;
    public final Rect card, bar, barText, queueHead, total, mapBox, legend;
    /** The card's text lines; line 1 holds the bar and its words instead. */
    public final Rect[] lines = new Rect[5];

    /**
     * The page from the screen's numbers: its left {@code x} and width {@code w}, the page's top {@code pageY} and the
     * button row's top {@code buttonsY}.
     */
    public QuarryJobLayout(int x, int w, int pageY, int buttonsY) {
        this.x = x;
        this.w = w;
        this.pageY = pageY;
        this.buttonsY = buttonsY;
        card = new Rect("card", x, pageY, w, CARD_H);
        for (int k = 0; k < lines.length; k++) lines[k] = new Rect("card line " + k, x + PAD, pageY + 3 + k * LINE, w - 2 * PAD, TEXT_H);
        bar = new Rect("progress bar", x + PAD, lines[1].y() + 2, BAR_W, BAR_H);
        barText = new Rect("progress words", bar.right() + 4, lines[1].y(), lines[1].right() - bar.right() - 4, TEXT_H);
        int low = card.bottom() + 4;
        legend = new Rect("map legend", x, buttonsY - 2 - TEXT_H, w, TEXT_H);
        mapBox = new Rect("map", x + w - MAP_W, low, MAP_W, legend.y() - 2 - low);
        queueHead = new Rect("Up next heading", x, low, w, TEXT_H);
        total = new Rect("Up next total", x, low + TEXT_H + 1 + ROWS * ROW + 1, w, TEXT_H);
    }

    /** The list's width: beside the map, or the whole width. */
    public int listW(boolean map) {
        return map ? w - MAP_W - COL_GAP : w;
    }

    /** The heading and the total, as wide as the list. */
    public Rect queueHead(boolean map) {
        return new Rect(queueHead.name(), queueHead.x(), queueHead.y(), listW(map), queueHead.h());
    }

    public Rect total(boolean map) {
        return new Rect(total.name(), total.x(), total.y(), listW(map), total.h());
    }

    /** Up next row {@code i} (0 first). */
    public Row row(int i, boolean map) {
        int y = queueHead.bottom() + 1 + i * ROW, right = x + listW(map);
        Rect remove = new Rect("remove " + i, right - SMALL_W, y, SMALL_W, SMALL_H);
        Rect down = new Rect("down " + i, remove.x() - SMALL_W - 1, y, SMALL_W, SMALL_H);
        Rect up = new Rect("up " + i, down.x() - SMALL_W - 1, y, SMALL_W, SMALL_H);
        Rect time = new Rect("time " + i, up.x() - 2 - TIME_W, y + 1, TIME_W, TEXT_H);
        Rect text = new Rect("job " + i, x, y + 1, time.x() - 2 - x, TEXT_H);
        return new Row(text, time, up, down, remove);
    }

    public List<Row> rows(boolean map) {
        List<Row> l = new ArrayList<>();
        for (int i = 0; i < ROWS; i++) l.add(row(i, map));
        return l;
    }

    /** Button {@code k} of a row of {@code widths} from the page's left. */
    public Rect button(int[] widths, int k) {
        int bx = x;
        for (int i = 0; i < k; i++) bx += widths[i] + BUTTON_GAP;
        return new Rect("button " + k, bx, buttonsY, widths[k], BUTTON_H);
    }

    public Rect setupButtons(int k) {
        return button(SETUP_BUTTONS, k);
    }

    /** Every part with or without the map, for the overlap check (the card's lines lie in the card). */
    public List<Rect> all(boolean map) {
        List<Rect> l = new ArrayList<>(List.of(card, queueHead(map), total(map)));
        if (map) l.addAll(List.of(mapBox, legend));
        for (Row r : rows(map)) l.addAll(r.all());
        return l;
    }

    /** The card's own parts (lines 0, 2, 3, 4, the bar and its words), for their own overlap check. */
    public List<Rect> cardParts() {
        return List.of(lines[0], bar, barText, lines[2], lines[3], lines[4]);
    }
}
