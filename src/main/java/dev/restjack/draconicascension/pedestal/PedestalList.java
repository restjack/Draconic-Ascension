package dev.restjack.draconicascension.pedestal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

/**
 * How a list of points is shown (job 06, shared with job 07's tablet): favourites first, then sorted by spot, name,
 * distance (other dimensions last), last used (newest first) or cost; a case-insensitive name search; pages of rows;
 * short texts for "last used" and "how far"; the automatic icon. No Minecraft classes, so the tests can run it.
 */
public final class PedestalList {
    private PedestalList() {}

    public static final int SPOT = 0, NAME = 1, DISTANCE = 2, USED = 3, COST = 4, SORTS = 5;
    public static final String[] SORT_KEYS = {"spot", "name", "distance", "used", "cost"};
    /** Rows per library page sent to the screen. */
    public static final int PAGE = 50;

    /**
     * The points matching {@code query}, favourites first, then by {@code sort}. {@code spotOf}: the spot a point is on
     * (-1 = none); {@code distance}: blocks from here (-1 = another dimension); {@code cost}: OP to open it from here.
     */
    public static List<PedestalPoint> sorted(List<PedestalPoint> points, int sort, String query, ToIntFunction<PedestalPoint> spotOf,
                                             ToLongFunction<PedestalPoint> distance, ToLongFunction<PedestalPoint> cost) {
        List<PedestalPoint> out = new ArrayList<>();
        for (PedestalPoint p : points) if (matches(p.name, query)) out.add(p);
        Comparator<PedestalPoint> byName = Comparator.comparing((PedestalPoint p) -> p.name.toLowerCase(Locale.ROOT)).thenComparing(p -> p.name);
        Comparator<PedestalPoint> order = switch (Math.floorMod(sort, SORTS)) {
            case SPOT -> Comparator.comparingInt((PedestalPoint p) -> {
                int s = spotOf.applyAsInt(p);
                return s < 0 ? Integer.MAX_VALUE : s;
            }).thenComparing(byName);
            case DISTANCE -> Comparator.comparingLong((PedestalPoint p) -> {
                long d = distance.applyAsLong(p);
                return d < 0 ? Long.MAX_VALUE : d;
            }).thenComparing(byName);
            case USED -> Comparator.comparingLong((PedestalPoint p) -> -p.lastUsed).thenComparing(byName);
            case COST -> Comparator.comparingLong(cost).thenComparing(byName);
            default -> byName;
        };
        out.sort(Comparator.comparing((PedestalPoint p) -> !p.fav).thenComparing(order));
        return out;
    }

    /** Case-insensitive part of the name; a blank query matches everything. */
    public static boolean matches(String name, String query) {
        if (query == null || query.isBlank()) return true;
        return name.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT));
    }

    /** How many pages {@code n} rows make (at least 1). */
    public static int pages(int n, int size) {
        return Math.max(1, (n + size - 1) / size);
    }

    /** Page {@code pg} (0-based, clamped to the last page) of {@code size} rows. */
    public static <T> List<T> page(List<T> rows, int pg, int size) {
        int p = Math.max(0, Math.min(pg, pages(rows.size(), size) - 1));
        int from = Math.min(rows.size(), p * size);
        return new ArrayList<>(rows.subList(from, Math.min(rows.size(), from + size)));
    }

    /** The page actually shown for {@code pg}. */
    public static int clampPage(int pg, int n, int size) {
        return Math.max(0, Math.min(pg, pages(n, size) - 1));
    }

    /** "now", "5m", "3h", "2d", "8w"; "-" for never (0 or less). */
    public static String ago(long ms) {
        if (ms < 0) return "-";
        long min = ms / 60_000;
        if (min < 1) return "now";
        if (min < 60) return min + "m";
        long h = min / 60;
        if (h < 24) return h + "h";
        long d = h / 24;
        if (d < 14) return d + "d";
        return (d / 7) + "w";
    }

    /** Milliseconds since {@code lastUsed}, or -1 when never used. */
    public static long since(long lastUsed, long now) {
        return lastUsed <= 0 ? -1 : Math.max(0, now - lastUsed);
    }

    /** One letter for a dimension: O (overworld), N (Nether), E (End), else the first letter of its name. */
    public static String dimLetter(String dim) {
        if (dim == null || dim.isEmpty()) return "?";
        String path = dim.substring(dim.indexOf(':') + 1);
        return switch (path) {
            case "overworld" -> "O";
            case "the_nether" -> "N";
            case "the_end" -> "E";
            default -> path.isEmpty() ? "?" : path.substring(0, 1).toUpperCase(Locale.ROOT);
        };
    }

    /**
     * "How far" text: blocks in this dimension ("450", "2.3k"); another dimension gets its letter, plus the distance
     * between the Overworld and the Nether at the 8:1 scale ("N 2.3k"). Coordinates are block positions.
     */
    public static String far(String hereDim, double hx, double hz, String dim, double x, double z, long sameDimDistance) {
        if (hereDim.equals(dim)) return shortNumber(sameDimDistance);
        String letter = dimLetter(dim);
        boolean owToNether = hereDim.equals("minecraft:overworld") && dim.equals("minecraft:the_nether");
        boolean netherToOw = hereDim.equals("minecraft:the_nether") && dim.equals("minecraft:overworld");
        if (owToNether) return letter + " " + shortNumber(Math.round(Math.hypot(hx / 8 - x, hz / 8 - z)));
        if (netherToOw) return letter + " " + shortNumber(Math.round(Math.hypot(hx * 8 - x, hz * 8 - z)));
        return letter;
    }

    /** 1234 -> "1.2k", 12_345_678 -> "12.3M". */
    public static String shortNumber(long n) {
        if (n < 1000) return Long.toString(Math.max(0, n));
        String[] units = {"k", "M", "G", "T"};
        double v = n;
        int u = -1;
        while (v >= 1000 && u < units.length - 1) {
            v /= 1000;
            u++;
        }
        return (v >= 100 ? String.format(Locale.ROOT, "%.0f", v) : String.format(Locale.ROOT, "%.1f", v)) + units[u];
    }

    /**
     * The automatic icon: a point made from a pedestal shows that pedestal's tier ({@code linkedTier} 0-3, -1 = not a
     * pedestal point); else grass for the Overworld, netherrack for the Nether, end stone for the End, an ender pearl
     * for any other dimension.
     */
    public static String defaultIcon(String dim, int linkedTier) {
        if (linkedTier >= 0) return "draconicascension:" + PedestalLogic.TIER_NAMES[PedestalLogic.tier(linkedTier)] + "_dislocator_pedestal";
        return switch (dim == null ? "" : dim) {
            case "minecraft:overworld" -> "minecraft:grass_block";
            case "minecraft:the_nether" -> "minecraft:netherrack";
            case "minecraft:the_end" -> "minecraft:end_stone";
            default -> "minecraft:ender_pearl";
        };
    }

    /** A point's icon: the chosen item, or the automatic one. */
    public static String icon(PedestalPoint p, int linkedTier) {
        return p.icon == null || p.icon.isEmpty() ? defaultIcon(p.dim, linkedTier) : p.icon;
    }
}
