package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Network Map's summary (#10): what the Portal Tablet's Map page shows, built from the last snapshots of the
 * player's Crystal Network Monitors. Read-only and plain Java (no Minecraft or Draconic types), so the unit test covers
 * it. It never walks a network: the snapshots come from {@link CatalystTile#mapState()} (the "one network view" rule,
 * #113), and every number goes through {@link CatalystLogic} like the Monitor's own screen and Jade.
 * <p>
 * Summary shape: {@code mons} = one row per Monitor, your dimension first, then nearest: {@code dim}, {@code p} [x,y,z],
 * {@code ss} status id ({@link StatusState}, or "none" before the first walk), {@code ts tc tin tout} totals,
 * {@code nn nm nw nb lk} counts ({@code nw} adds the counted link warnings, #279), {@code ch} chunks its crystals stand in, {@code age} ticks since its walk, {@code lim}
 * for a cut-down snapshot. The selected row also has {@code n} (nodes: {@code k} kind, {@code p}, {@code f} fill
 * 0..1000), {@code l} (links [a, b, OP/t]) and {@code al} (alerts: {@code s} severity, {@code i} node, {@code k} key,
 * {@code a} arguments as text). {@code more} = Monitors past the cap; {@code dims} = dimensions with a count each.
 * <p>
 * Slice 3 (the Map screen): the picked row is found by its place ({@link #find}); {@code sel} = its row number (-1 for
 * none). Selected nodes also carry {@code name} (lang key), {@code e m} (charge) and {@code rng} (link range), and the
 * row carries {@code lw}: link warnings ({@code i} link, {@code k} "unl" into an unloaded chunk, "other" to a block that
 * cannot take links, "range" longer than both ends' range). {@code port} marks an "other" node that takes links (#273).
 */
public final class NetworkMap {
    private NetworkMap() {}

    /** Most Monitors in one summary (packet size, server cost). */
    public static final int MAX_MONITORS = 32;
    /** Most nodes drawn for the selected Monitor: the walk's own cap ({@code CatalystWalk.NODE_CAP}). */
    public static final int MAX_NODES = 256;
    /** Status id of a Monitor that has not walked yet. */
    public static final String NO_DATA = "none";

    /** One of the player's Monitors: where it is and its last snapshot (null before its first walk). */
    public record Entry(String dim, int x, int y, int z, JsonObject snapshot) {}

    /** Where the player stands, for the sort. */
    public record Viewer(String dim, double x, double y, double z) {}

    /** Link warning kinds ({@code lw}). */
    public static final String LINK_UNLOADED = "unl", LINK_OTHER = "other", LINK_RANGE = "range";

    /** The rows in map order: the viewer's dimension first, then nearest, then by dimension and position. */
    public static List<Entry> sorted(List<Entry> entries, Viewer v) {
        List<Entry> out = new ArrayList<>(entries);
        out.sort(Comparator.<Entry>comparingInt(e -> e.dim().equals(v.dim()) ? 0 : 1)
                .thenComparingDouble(e -> e.dim().equals(v.dim()) ? dist2(e, v) : 0)
                .thenComparing(Entry::dim)
                .thenComparingInt(Entry::x).thenComparingInt(Entry::y).thenComparingInt(Entry::z));
        return out;
    }

    private static double dist2(Entry e, Viewer v) {
        double dx = e.x() + 0.5 - v.x(), dy = e.y() + 0.5 - v.y(), dz = e.z() + 0.5 - v.z();
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * @param selected row (after sorting) whose nodes, links and alerts are sent; -1 for none
     */
    public static JsonObject summary(List<Entry> entries, Viewer v, int selected) {
        List<Entry> rows = sorted(entries, v);
        JsonObject o = new JsonObject();
        JsonArray mons = new JsonArray();
        JsonObject dims = new JsonObject();
        for (int i = 0; i < rows.size() && i < MAX_MONITORS; i++) {
            Entry e = rows.get(i);
            mons.add(row(e, i == selected));
            dims.addProperty(e.dim(), dims.has(e.dim()) ? dims.get(e.dim()).getAsInt() + 1 : 1);
        }
        o.add("mons", mons);
        o.add("dims", dims);
        o.addProperty("more", Math.max(0, rows.size() - MAX_MONITORS));
        return o;
    }

    /**
     * The summary with the row at {@code dim} / {@code x y z} picked (found after sorting); no such row, or a null
     * {@code dim}, picks the first row. {@code sel} says which row it is (-1 when there are none).
     */
    public static JsonObject summary(List<Entry> entries, Viewer v, String dim, int x, int y, int z) {
        List<Entry> rows = sorted(entries, v);
        int i = Math.max(0, find(rows, dim, x, y, z));
        if (i >= MAX_MONITORS || rows.isEmpty()) i = rows.isEmpty() ? -1 : 0;
        JsonObject o = summary(rows, v, i);
        o.addProperty("sel", i);
        return o;
    }

    /** Row number of the Monitor at {@code dim} / {@code x y z} in {@code rows}, or -1. */
    public static int find(List<Entry> rows, String dim, int x, int y, int z) {
        if (dim == null) return -1;
        for (int i = 0; i < rows.size(); i++) {
            Entry e = rows.get(i);
            if (e.dim().equals(dim) && e.x() == x && e.y() == y && e.z() == z) return i;
        }
        return -1;
    }

    /** A chunk as one long (x high, z low), as {@link #chunks} and the Ward shading send them. */
    public static long chunk(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    public static int chunkX(long packed) {
        return (int) (packed >> 32);
    }

    public static int chunkZ(long packed) {
        return (int) packed;
    }

    /** One Monitor's row; {@code detail} adds what the map draws for it. */
    static JsonObject row(Entry e, boolean detail) {
        JsonObject r = new JsonObject();
        r.addProperty("dim", e.dim());
        JsonArray p = new JsonArray();
        p.add(e.x());
        p.add(e.y());
        p.add(e.z());
        r.add("p", p);
        JsonObject s = e.snapshot();
        if (s == null) {
            r.addProperty(StatusState.JSON, NO_DATA);
            return r;
        }
        boolean lim = CatalystLogic.isLimited(s);
        // the limited view already holds the counts; build the same view from a full one so both read alike
        JsonObject counts = lim ? s : CatalystLogic.limited(s);
        r.addProperty(StatusState.JSON, CatalystLogic.statusState(s).id);
        for (String k : new String[]{"ts", "tc", "tin", "tout", "nn", "nm", "nw", "nb", "lk"}) r.add(k, counts.get(k));
        r.addProperty("age", s.has("age") ? s.get("age").getAsLong() : 0);
        if (lim) {
            r.addProperty(CatalystLogic.LIMITED, true);
            return r;
        }
        r.addProperty("ch", chunks(s).size());
        // #279: the map's one count also holds the link warnings its Warnings tab lists, so the row, the status line and
        // the tab badge agree; a network whose only warning is a link reads waiting, not working
        long lw = countedLinkWarnings(s);
        if (lw > 0) {
            r.addProperty("nw", r.get("nw").getAsLong() + lw);
            if (StatusState.WORKING.id.equals(r.get(StatusState.JSON).getAsString())) r.addProperty(StatusState.JSON, StatusState.WAITING.id);
        }
        if (detail) detail(r, s);
        return r;
    }

    /**
     * #279: does this link warning kind count as a warning? A link into an unloaded chunk does not: the Monitor's own
     * grey "chunk not loaded" note says it, and notes are not counted (the Warnings tab leaves the link row out).
     */
    public static boolean countedLink(String kind) {
        return !LINK_UNLOADED.equals(kind);
    }

    /** #279: link warnings that count, over the whole snapshot (every row, not just the picked one). */
    static long countedLinkWarnings(JsonObject s) {
        JsonArray nodes = CatalystLogic.nodes(s), links = new JsonArray();
        for (JsonElement e : CatalystLogic.links(s)) {
            JsonArray l = e.getAsJsonArray();
            int a = l.get(0).getAsInt(), b = l.get(1).getAsInt();
            if (a >= 0 && a < nodes.size() && b >= 0 && b < nodes.size()) links.add(l);
        }
        long n = 0;
        for (JsonElement w : linkWarnings(nodes, links)) if (countedLink(w.getAsJsonObject().get("k").getAsString())) n++;
        return n;
    }

    /** Chunks (packed x, z) the network's crystals stand in, the Monitor included; unloaded neighbours count too. */
    static Set<Long> chunks(JsonObject s) {
        Set<Long> out = new HashSet<>();
        for (JsonElement e : CatalystLogic.nodes(s)) {
            JsonArray p = e.getAsJsonObject().getAsJsonArray("p");
            if (p == null) continue;
            out.add(chunk(p.get(0).getAsInt() >> 4, p.get(2).getAsInt() >> 4));
        }
        return out;
    }

    private static void detail(JsonObject r, JsonObject s) {
        JsonArray nodes = CatalystLogic.nodes(s);
        int n = Math.min(nodes.size(), MAX_NODES);
        JsonArray outNodes = new JsonArray();
        for (int i = 0; i < n; i++) {
            JsonObject node = nodes.get(i).getAsJsonObject();
            JsonObject d = new JsonObject();
            d.addProperty("k", CatalystLogic.kind(node));
            d.add("p", node.get("p"));
            if (CatalystLogic.counts(node)) d.addProperty("f", (int) Math.round(CatalystLogic.fill(node) * 1000));
            if (node.has("tier")) d.add("tier", node.get("tier"));
            for (String k : new String[]{"name", "e", "m", CatalystLogic.PORT}) if (node.has(k)) d.add(k, node.get(k));
            if (node.has("range")) d.add("rng", node.get("range"));
            outNodes.add(d);
        }
        r.add("n", outNodes);
        JsonArray links = new JsonArray();
        if (s.has("l")) for (JsonElement e : s.getAsJsonArray("l")) {
            JsonArray l = e.getAsJsonArray();
            if (l.get(0).getAsInt() < n && l.get(1).getAsInt() < n) links.add(l);
        }
        r.add("l", links);
        r.add("lw", linkWarnings(nodes, links));
        JsonArray al = new JsonArray();
        for (CatalystLogic.Alert a : CatalystLogic.alerts(s)) {
            if (a.node() >= n) continue;
            JsonObject j = new JsonObject();
            j.addProperty("s", a.severity());
            j.addProperty("i", a.node());
            j.addProperty("k", a.key());
            JsonArray args = new JsonArray();
            for (Object arg : a.args()) args.add(String.valueOf(arg));
            j.add("a", args);
            al.add(j);
        }
        r.add("al", al);
        if (nodes.size() > n) r.addProperty("cut", nodes.size() - n);
    }

    /**
     * Warnings for links (slice 3): into an unloaded chunk or onto a block that cannot take links ("broken"; #273: a
     * CrystalPort block flagged {@link CatalystLogic#PORT} is fine), and links longer than both ends' range. Draconic refuses a link out of range when it is made, so "range" shows only after a change
     * (a crystal swapped for a lower tier). {@code links} are the ones the map draws; {@code i} is the link's place there.
     */
    static JsonArray linkWarnings(JsonArray nodes, JsonArray links) {
        JsonArray out = new JsonArray();
        for (int i = 0; i < links.size(); i++) {
            JsonArray l = links.get(i).getAsJsonArray();
            JsonObject a = nodes.get(l.get(0).getAsInt()).getAsJsonObject(), b = nodes.get(l.get(1).getAsInt()).getAsJsonObject();
            String ka = CatalystLogic.kind(a), kb = CatalystLogic.kind(b);
            String k = null;
            if (ka.equals(CatalystLogic.UNLOADED) || kb.equals(CatalystLogic.UNLOADED)) k = LINK_UNLOADED;
            else if (!CatalystLogic.takesLinks(a) || !CatalystLogic.takesLinks(b)) k = LINK_OTHER; // #273: not CrystalPort blocks
            else {
                int range = Math.max(range(a), range(b));
                double len = length(a, b);
                if (range > 0 && len > range + 0.5) k = LINK_RANGE;
            }
            if (k == null) continue;
            JsonObject w = new JsonObject();
            w.addProperty("i", i);
            w.addProperty("k", k);
            w.addProperty("len", (int) Math.round(length(a, b)));
            out.add(w);
        }
        return out;
    }

    private static int range(JsonObject n) {
        return n.has("range") ? n.get("range").getAsInt() : 0;
    }

    /** Distance between two nodes' blocks. */
    static double length(JsonObject a, JsonObject b) {
        JsonArray p = a.getAsJsonArray("p"), q = b.getAsJsonArray("p");
        double dx = p.get(0).getAsInt() - q.get(0).getAsInt(), dy = p.get(1).getAsInt() - q.get(1).getAsInt(), dz = p.get(2).getAsInt() - q.get(2).getAsInt();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
