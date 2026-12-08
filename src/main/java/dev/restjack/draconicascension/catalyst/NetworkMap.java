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
 * {@code nn nm nw nb lk} counts, {@code ch} chunks its crystals stand in, {@code age} ticks since its walk, {@code lim}
 * for a cut-down snapshot. The selected row also has {@code n} (nodes: {@code k} kind, {@code p}, {@code f} fill
 * 0..1000), {@code l} (links [a, b, OP/t]) and {@code al} (alerts: {@code s} severity, {@code i} node, {@code k} key,
 * {@code a} arguments as text). {@code more} = Monitors past the cap; {@code dims} = dimensions with a count each.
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
        if (detail) detail(r, s);
        return r;
    }

    /** Chunks (packed x, z) the network's crystals stand in, the Monitor included; unloaded neighbours count too. */
    static Set<Long> chunks(JsonObject s) {
        Set<Long> out = new HashSet<>();
        for (JsonElement e : CatalystLogic.nodes(s)) {
            JsonArray p = e.getAsJsonObject().getAsJsonArray("p");
            if (p == null) continue;
            long cx = p.get(0).getAsInt() >> 4, cz = p.get(2).getAsInt() >> 4;
            out.add((cx << 32) | (cz & 0xFFFFFFFFL));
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
            outNodes.add(d);
        }
        r.add("n", outNodes);
        JsonArray links = new JsonArray();
        if (s.has("l")) for (JsonElement e : s.getAsJsonArray("l")) {
            JsonArray l = e.getAsJsonArray();
            if (l.get(0).getAsInt() < n && l.get(1).getAsInt() < n) links.add(l);
        }
        r.add("l", links);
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
}
