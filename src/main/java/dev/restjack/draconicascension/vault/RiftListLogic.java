package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The Rift Tablet's and Rift Terminal's channel list, design A (issue #1, {@code docs/mockups/rift-remote-A.html}):
 * the search, the All / Public / Team / Personal filter, the sort (name, tier, distance, fill; reversible) and the
 * Pinned / Recent / Channels / Lost sections. No Minecraft types, so it can be unit-tested; the screen turns each row
 * the server sends into an {@link Entry}.
 */
public final class RiftListLogic {
    private RiftListLogic() {}

    public static final String[] FILTERS = {"all", "public", "team", "personal"};
    public static final String[] SORTS = {"name", "tier", "dist", "fill"};

    /**
     * One channel row. {@code search}: every word the search looks in (label, name, colours, tier, owner, dimension,
     * scope); {@code recent}: 0 = opened last, 1 = before that ... (-1: not recent); {@code otherDim}: no vault in the
     * player's dimension ({@code dist} is then unused); {@code ref}: the screen's own row.
     */
    public record Entry<T>(T ref, String label, String search, int tier, String scope, boolean lost, boolean pinned, int recent,
                           boolean otherDim, long dist, long used, long slots) {
        public double fill() {
            return used / (double) Math.max(1, slots);
        }
    }

    public enum Section {
        PINNED("pinned"), RECENT("recent"), CHANNELS("channels"), LOST("lost");

        public final String id;

        Section(String id) {
            this.id = id;
        }
    }

    /** One drawn line: a section heading ({@code entry} null) or a channel row. */
    public record Line<T>(Section section, Entry<T> entry) {
        public boolean heading() {
            return entry == null;
        }
    }

    /** Passes the filter and holds the query (any case; empty: everything). */
    public static boolean matches(Entry<?> e, String filter, String query) {
        if (!RiftTabletLogic.shows(filter, e.scope())) return false;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return q.isEmpty() || e.search().toLowerCase(Locale.ROOT).contains(q) || e.label().toLowerCase(Locale.ROOT).contains(q);
    }

    /** How many rows a filter chip shows (its count; the search doesn't change it). */
    public static int count(List<? extends Entry<?>> all, String filter) {
        int n = 0;
        for (Entry<?> e : all) if (RiftTabletLogic.shows(filter, e.scope())) n++;
        return n;
    }

    /**
     * The order. Name A to Z; tier Chaotic first; distance nearest first, then other dimensions, then lost; fill
     * fullest first. Ties go by name. Reversed turns the whole order round.
     */
    public static <T> Comparator<Entry<T>> order(String sort, boolean reverse) {
        Comparator<Entry<T>> byName = Comparator.comparing(e -> e.label().toLowerCase(Locale.ROOT));
        Comparator<Entry<T>> c = switch (sort) {
            case "tier" -> Comparator.<Entry<T>>comparingInt(e -> -e.tier()).thenComparing(byName);
            case "dist" -> Comparator.<Entry<T>>comparingInt(e -> e.lost() ? 1 : 0).thenComparingInt(e -> e.otherDim() ? 1 : 0)
                    .thenComparingLong(e -> e.otherDim() || e.lost() ? 0 : e.dist()).thenComparing(byName);
            case "fill" -> Comparator.<Entry<T>>comparingDouble(e -> -e.fill()).thenComparing(byName);
            default -> byName;
        };
        return reverse ? c.reversed() : c;
    }

    /**
     * The lines to draw: Pinned, then Recent (not pinned, opened last first), then the other Channels, then Lost
     * (items, no vault); each heading only when its section has rows. Pinned, Channels and Lost follow the sort; Recent
     * keeps its own order. A lost row is never pinned or recent.
     */
    public static <T> List<Line<T>> lines(List<Entry<T>> all, String filter, String query, String sort, boolean reverse) {
        List<Entry<T>> rows = new ArrayList<>();
        for (Entry<T> e : all) if (matches(e, filter, query)) rows.add(e);
        rows.sort(order(sort, reverse));
        List<Entry<T>> pinned = new ArrayList<>(), recent = new ArrayList<>(), rest = new ArrayList<>(), lost = new ArrayList<>();
        for (Entry<T> e : rows) {
            if (e.lost()) lost.add(e);
            else if (e.pinned()) pinned.add(e);
            else if (e.recent() >= 0) recent.add(e);
            else rest.add(e);
        }
        recent.sort(Comparator.comparingInt(Entry::recent));
        List<Line<T>> out = new ArrayList<>();
        add(out, Section.PINNED, pinned);
        add(out, Section.RECENT, recent);
        add(out, Section.CHANNELS, rest);
        add(out, Section.LOST, lost);
        return out;
    }

    private static <T> void add(List<Line<T>> out, Section s, List<Entry<T>> rows) {
        if (rows.isEmpty()) return;
        out.add(new Line<>(s, null));
        for (Entry<T> e : rows) out.add(new Line<>(s, e));
    }

    /** The sort menu: picking the current sort again reverses it; another sort starts in its normal order. */
    public static boolean reverseAfterPick(String current, boolean reverse, String picked) {
        return current.equals(picked) ? !reverse : false;
    }

    // ------------------------------------------------------------------ text

    /** A plain dimension name: "minecraft:the_nether" to "The Nether", "mymod:deep_caves" to "Deep Caves". */
    public static String dimName(String d) {
        if (d == null) return "";
        String path = d.contains(":") ? d.substring(d.indexOf(':') + 1) : d;
        StringBuilder b = new StringBuilder();
        for (String w : path.split("[_/]")) {
            if (w.isEmpty()) continue;
            if (!b.isEmpty()) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    /** 128,000,000 to 128M; 18,400,000 to 18.4M (one decimal under 100); 20,000 to 20k; 9,999 stays. */
    public static String shortNum(long v) {
        if (v >= 1_000_000_000L) return trim(v / 1e9) + "G";
        if (v >= 1_000_000L) return trim(v / 1e6) + "M";
        if (v >= 10_000L) return Math.round(v / 1e3) + "k";
        return VaultLogic.num(v);
    }

    private static String trim(double d) {
        String s = String.format(Locale.ROOT, d >= 100 ? "%.0f" : "%.1f", d);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    /** The lang key suffix for a count: "item" for 1, "items" otherwise ("1 item", "2 items", "0 items"). */
    public static String plural(long n, String one) {
        return n == 1 ? one : one + "s";
    }
}
