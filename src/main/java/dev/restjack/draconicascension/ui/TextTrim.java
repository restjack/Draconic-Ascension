package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Cut-off names (#103), the plain-Java core of {@link Texts}: trims a text to a pixel width with "..." and shares a
 * list row between two name columns. The width function is the font's ({@code font::width} in game, a glyph table in
 * tests). Text is never scaled down; the caller shows the full text in a tooltip when {@link #trimmed} is true.
 * Plain Java (no client classes).
 */
public final class TextTrim {
    private TextTrim() {}

    /** The mark at the end of a trimmed text (STYLE-GUIDE section 1, "Text"). */
    public static final String ELLIPSIS = "...";

    /**
     * #213: a button word without the "[ ]" Brandon's Core puts round it ("[ Include Tamable ]" reads "Include
     * Tamable"), trimmed of spaces; other text only trimmed of spaces.
     */
    public static String unbracket(String text) {
        if (text == null) return "";
        String t = text.strip();
        if (t.length() >= 2 && t.startsWith("[") && t.endsWith("]")) t = t.substring(1, t.length() - 1).strip();
        return t;
    }

    /**
     * #280: {@code head} trimmed so that it and {@code tail} after it fit in {@code width} pixels together: the tail
     * (a time, a count) stays whole and the head (a name) takes the "...". A tail wider than {@code width} alone leaves
     * "..." for the head. ("Rotten Flesh  4 s ago" read "Rotten Flesh  4 s a...".)
     */
    public static String trimHead(ToIntFunction<String> widthOf, String head, String tail, int width) {
        return trim(widthOf, head, width - (tail == null ? 0 : widthOf.applyAsInt(tail)));
    }

    /** True when the text is wider than {@code width} pixels, so {@link #trim} cuts it. */
    public static boolean trimmed(ToIntFunction<String> widthOf, String text, int width) {
        return text != null && widthOf.applyAsInt(text) > width;
    }

    /**
     * The text if it fits in {@code width} pixels, else the longest start of it (whole characters, trailing spaces
     * dropped) that fits with "..." after it. Never wider than {@code width}, except when even "..." alone does not
     * fit: then "..." is returned, so the cut still shows.
     */
    public static String trim(ToIntFunction<String> widthOf, String text, int width) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        if (widthOf.applyAsInt(text) <= width) return text;
        int room = width - widthOf.applyAsInt(ELLIPSIS);
        // binary search on whole code points: the longest start that fits in room
        int lo = 0, hi = text.codePointCount(0, text.length());
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (widthOf.applyAsInt(text.substring(0, text.offsetByCodePoints(0, mid))) <= room) lo = mid;
            else hi = mid - 1;
        }
        return text.substring(0, text.offsetByCodePoints(0, lo)).stripTrailing() + ELLIPSIS;
    }

    /**
     * Two name columns side by side in {@code total} pixels (a gap already taken off): how wide the right one is. Each
     * column asks for the width of its longest text ({@code needLeft}, {@code needRight}, measured over the whole
     * list so the column lines up on every row). If both fit, the right column gets what it needs and the left the
     * rest; if not, the room is shared in proportion to the needs, but neither drops below its minimum.
     */
    public static int splitRight(int total, int needLeft, int needRight, int minLeft, int minRight) {
        needLeft = Math.max(0, needLeft);
        needRight = Math.max(0, needRight);
        int right;
        if (needLeft + needRight <= total) right = needRight;
        else if (needLeft + needRight == 0) right = 0;
        else right = (int) ((long) total * needRight / (needLeft + needRight));
        right = Math.max(right, Math.min(minRight, needRight));
        right = Math.min(right, total - Math.min(minLeft, needLeft));
        return Math.max(0, right);
    }

    /**
     * #204: how many lines {@code text} takes when wrapped at word gaps to {@code width} pixels (a word wider than the
     * line is broken), the way the game's font splits a paragraph. Plain Java, so tests can check that a window's text
     * fits in both fonts.
     */
    public static int lineCount(ToIntFunction<String> widthOf, String text, int width) {
        if (text == null || text.isEmpty()) return 1;
        int lines = 1;
        String line = "";
        for (String word : text.split(" ", -1)) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (widthOf.applyAsInt(next) <= width) {
                line = next;
                continue;
            }
            if (!line.isEmpty()) lines++;
            line = word;
            while (widthOf.applyAsInt(line) > width && line.length() > 1) { // a word longer than the line
                int cut = line.length() - 1;
                while (cut > 1 && widthOf.applyAsInt(line.substring(0, cut)) > width) cut--;
                line = line.substring(cut);
                lines++;
            }
        }
        return lines;
    }

    /**
     * #474: {@code text} wrapped at word gaps to {@code width} pixels in at most {@code maxLines} lines, the way
     * {@link #lineCount} counts them (a word wider than the line is broken). When it needs more lines, the last line
     * holds the rest trimmed with "...". Returns at least one line.
     */
    public static List<String> lines(ToIntFunction<String> widthOf, String text, int width, int maxLines) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            out.add(text == null ? "" : text);
            return out;
        }
        String line = "";
        for (String word : text.split(" ", -1)) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (widthOf.applyAsInt(next) <= width) {
                line = next;
                continue;
            }
            if (!line.isEmpty()) out.add(line);
            line = word;
            while (widthOf.applyAsInt(line) > width && line.length() > 1) { // a word longer than the line
                int cut = line.length() - 1;
                while (cut > 1 && widthOf.applyAsInt(line.substring(0, cut)) > width) cut--;
                out.add(line.substring(0, cut));
                line = line.substring(cut);
            }
        }
        out.add(line);
        int max = Math.max(1, maxLines);
        if (out.size() <= max) return out;
        String rest = String.join(" ", out.subList(max - 1, out.size()));
        List<String> cut = new ArrayList<>(out.subList(0, max - 1));
        cut.add(trim(widthOf, rest, width));
        return cut;
    }

    /**
     * #214 (#207): a short name in at most two lines of {@code width} pixels (the wheel's segments and centre): the text
     * whole when it fits on one line; else split at the word gap that best fills the first line, the second line
     * trimmed with "..." if it is still too wide. A single word that does not fit is trimmed on one line. Returns one or
     * two lines. Plain Java ({@code TextTrimTest}).
     */
    public static String[] twoLines(ToIntFunction<String> widthOf, String text, int width) {
        if (text == null || text.isEmpty()) return new String[]{text == null ? "" : text};
        if (widthOf.applyAsInt(text) <= width) return new String[]{text};
        String best = null;
        for (int at = text.indexOf(' '); at > 0; at = text.indexOf(' ', at + 1)) {
            String first = text.substring(0, at).stripTrailing();
            if (widthOf.applyAsInt(first) > width) break;
            best = first;
        }
        if (best == null) return new String[]{trim(widthOf, text, width)};
        String rest = text.substring(best.length()).strip();
        return new String[]{best, trim(widthOf, rest, width)};
    }
}
