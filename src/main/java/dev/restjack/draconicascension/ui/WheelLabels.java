package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.pedestal.WheelGeo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;

/**
 * Wheel slice labels (#398): text labels on a radial wheel's outer segments (the Laser Drill's V wheel, {@code RadialWheel} at scale 1): a
 * name line and a value line ("Range" / "44"), with the segment's icon above them when every segment has room for it.
 * Each line comes as a list of texts, longest first ("Magnet", "Mag"); a segment shows the first that fits its room.
 * Only when none fits is the last one trimmed with "..." (tests check that this never happens for the drill's texts).
 * Text is never scaled down.
 * <p>
 * A segment's room is the widest label box (lines 9 px high, an icon 16 px plus 1) that fits inside the segment,
 * {@link #MARGIN} px clear of its edges, centred on the segment's middle line at the best distance from the centre.
 * The whole wheel shows icons, or none, so the labels line up; icons only where they cost no text (every slice keeps
 * the same words with its icon above them). Plain Java ({@code WheelLabelsTest}).
 */
public final class WheelLabels {
    private WheelLabels() {}

    /** A text line's height, the icon's size and the gap under it. */
    public static final int LINE = 9, ICON = 16, ICON_GAP = 1;
    /** Pixels kept clear of a segment's edges. */
    public static final double MARGIN = 1.5;

    /** One segment's texts: name and value, each longest first. An empty value list: a name line only. */
    public record Text(List<String> name, List<String> value) {
        public Text {
            name = List.copyOf(name);
            value = List.copyOf(value);
        }
    }

    /**
     * Where and what a segment shows: the box's centre is {@code radius} px from the wheel's centre on the segment's
     * middle line; the icon on top when {@code icon}; then the name; then the value (empty: none).
     */
    public record Label(String name, String value, double radius, boolean icon) {
        public int lines() {
            return value.isEmpty() ? 1 : 2;
        }

        public int height() {
            return WheelLabels.height(icon, lines());
        }
    }

    /** The widest box of a given height a segment holds, and its centre's distance from the wheel's centre. */
    public record Room(int width, double radius) {}

    public static int height(boolean icon, int lines) {
        return (icon ? ICON + ICON_GAP : 0) + lines * LINE;
    }

    private static final Map<Long, Room> ROOMS = new ConcurrentHashMap<>();

    /** The room of segment {@code i} of {@code n} for a box {@code height} px high (kept, since it only hangs on these). */
    public static Room room(int n, int i, int height) {
        return ROOMS.computeIfAbsent(((long) n << 40) | ((long) i << 20) | height, k -> findRoom(n, i, height));
    }

    private static Room findRoom(int n, int i, int height) {
        double mid = WheelGeo.mid(i, n), best = (WheelGeo.INNER + WheelGeo.OUTER) / 2;
        int bestW = 0;
        double bestR = best;
        for (double r = WheelGeo.INNER + 1; r <= WheelGeo.OUTER; r += 0.5) {
            int lo = 0, hi = 2 * (int) WheelGeo.OUTER;
            while (lo < hi) { // the widest box at r
                int w = (lo + hi + 1) >>> 1;
                if (fits(mid, n, r, w, height)) lo = w;
                else hi = w - 1;
            }
            if (lo > bestW || (lo == bestW && lo > 0 && Math.abs(r - best) < Math.abs(bestR - best))) {
                bestW = lo;
                bestR = r;
            }
        }
        return new Room(bestW, bestR);
    }

    /** Does a {@code w} x {@code h} box centred {@code r} px out on angle {@code mid} sit inside segment ({@code n} of them), clear of its edges? */
    public static boolean fits(double mid, int n, double r, double w, double h) {
        if (w <= 0 || h <= 0) return true;
        double cx = WheelGeo.x(mid, r), cy = WheelGeo.y(mid, r);
        double x0 = cx - w / 2, y0 = cy - h / 2;
        int sx = (int) Math.ceil(w), sy = (int) Math.ceil(h);
        for (int k = 0; k <= sx; k++) {
            double x = x0 + w * k / sx;
            if (!inside(x, y0, mid, n) || !inside(x, y0 + h, mid, n)) return false;
        }
        for (int k = 0; k <= sy; k++) {
            double y = y0 + h * k / sy;
            if (!inside(x0, y, mid, n) || !inside(x0 + w, y, mid, n)) return false;
        }
        return true;
    }

    private static boolean inside(double x, double y, double mid, int n) {
        double r = Math.hypot(x, y);
        if (r < WheelGeo.INNER + 1 + MARGIN || r > WheelGeo.OUTER - MARGIN) return false;
        if (n <= 1) return true;
        double d = ((WheelGeo.angle(x, y) - mid) % 360 + 540) % 360 - 180;
        return Math.abs(d) <= 180.0 / n - WheelGeo.GAP / 2 - Math.toDegrees(MARGIN / r);
    }

    /** The first of {@code texts} no wider than {@code room}, or null. */
    static String pick(ToIntFunction<String> width, List<String> texts, int room) {
        for (String t : texts) if (width.applyAsInt(t) <= room) return t;
        return null;
    }

    /** Lays out the labels of the {@code texts.size()} outer segments with the font's {@code width}. */
    public static List<Label> layout(ToIntFunction<String> width, List<Text> texts) {
        int n = texts.size();
        // the texts each slice shows without icons; the icons come only when every slice has room for them and the same texts
        List<Label> plain = new ArrayList<>(n);
        boolean icons = n > 0;
        for (int i = 0; i < n; i++) {
            Text t = texts.get(i);
            Room room = room(n, i, height(false, t.value().isEmpty() ? 1 : 2));
            String name = line(width, t.name(), room.width()), value = line(width, t.value(), room.width());
            Label l = new Label(name, value, radius(n, i, boxWidth(width, name, value, false), height(false, value.isEmpty() ? 1 : 2)), false);
            plain.add(l);
            Room withIcon = room(n, i, height(true, l.lines()));
            icons &= withIcon.width() >= ICON && width.applyAsInt(l.name()) <= withIcon.width() && width.applyAsInt(l.value()) <= withIcon.width();
        }
        if (!icons) return plain;
        List<Label> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Label l = plain.get(i);
            out.add(new Label(l.name(), l.value(), radius(n, i, boxWidth(width, l.name(), l.value(), true), height(true, l.lines())), true));
        }
        return out;
    }

    private static int boxWidth(ToIntFunction<String> width, String name, String value, boolean icon) {
        return Math.max(icon ? ICON : 0, Math.max(width.applyAsInt(name), width.applyAsInt(value)));
    }

    private static final Map<Long, Double> RADII = new ConcurrentHashMap<>();

    /**
     * Where a {@code w} x {@code h} box sits in segment {@code i} of {@code n}: as near the outer ring's middle line as it
     * fits (so the labels of a wheel line up), else where its room is ({@link #room}).
     */
    public static double radius(int n, int i, int w, int h) {
        return RADII.computeIfAbsent(((long) n << 48) | ((long) i << 32) | ((long) w << 16) | h, k -> {
            double mid = WheelGeo.mid(i, n), centre = (WheelGeo.INNER + WheelGeo.OUTER) / 2;
            for (double d = 0; d <= WheelGeo.OUTER - WheelGeo.INNER; d += 0.5) {
                if (fits(mid, n, centre + d, w, h)) return centre + d;
                if (fits(mid, n, centre - d, w, h)) return centre - d;
            }
            return room(n, i, h).radius();
        });
    }

    /** The first text that fits, else the last trimmed with "...". */
    private static String line(ToIntFunction<String> width, List<String> texts, int room) {
        if (texts.isEmpty()) return "";
        String p = pick(width, texts, room);
        return p != null ? p : TextTrim.trim(width, texts.get(texts.size() - 1), room);
    }

    /** True when the label shows one of its own texts on each line (not a trimmed one). */
    public static boolean whole(Text t, Label l) {
        return t.name().contains(l.name()) && (t.value().isEmpty() ? l.value().isEmpty() : t.value().contains(l.value()));
    }
}
