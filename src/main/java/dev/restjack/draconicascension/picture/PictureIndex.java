package dev.restjack.draconicascension.picture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Job 08: what one server's picture folder holds ({@code index.json}): per point when its picture was taken and last
 * seen, where the point was then, the sky darkness then, its file size and whether Refresh is on; plus the pedestals and
 * tablets this player switched "Show pictures" off for. Pure (Gson only), so the caps and eviction are unit tested.
 */
public final class PictureIndex {
    public static final int VERSION = 1;

    /** One point's picture. */
    public static final class Entry {
        public long taken, seen, bytes;
        public String dim = "";
        public int x, y, z, dark;
        public boolean sky, refresh;
        /** False while only Refresh is set and no picture was taken yet. */
        public boolean has;
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Set<String> hidden = new HashSet<>();

    public Entry get(String id) {
        return entries.get(id);
    }

    /** The entry, made when missing (no picture yet). */
    public Entry make(String id) {
        return entries.computeIfAbsent(id, k -> new Entry());
    }

    public void remove(String id) {
        entries.remove(id);
    }

    public Set<String> ids() {
        return entries.keySet();
    }

    public int size() {
        return entries.size();
    }

    public boolean shown(String owner) {
        return owner == null || !hidden.contains(owner);
    }

    public void setShown(String owner, boolean shown) {
        if (owner == null || owner.isEmpty()) return;
        if (shown) hidden.remove(owner);
        else hidden.add(owner);
    }

    // ------------------------------------------------------------------ json

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("v", VERSION);
        JsonObject pics = new JsonObject();
        for (Map.Entry<String, Entry> me : entries.entrySet()) {
            Entry e = me.getValue();
            JsonObject j = new JsonObject();
            j.addProperty("t", e.taken);
            j.addProperty("s", e.seen);
            j.addProperty("b", e.bytes);
            j.addProperty("d", e.dim);
            j.addProperty("x", e.x);
            j.addProperty("y", e.y);
            j.addProperty("z", e.z);
            j.addProperty("k", e.dark);
            j.addProperty("sky", e.sky);
            j.addProperty("r", e.refresh);
            j.addProperty("h", e.has);
            pics.add(me.getKey(), j);
        }
        o.add("pics", pics);
        JsonArray hide = new JsonArray();
        hidden.stream().sorted().forEach(hide::add);
        o.add("hide", hide);
        return o;
    }

    /** Reads an index; anything broken is skipped (a bad file never stops the game). */
    public static PictureIndex fromJson(JsonObject o) {
        PictureIndex idx = new PictureIndex();
        if (o == null) return idx;
        try {
            if (o.has("pics") && o.get("pics").isJsonObject()) {
                for (Map.Entry<String, JsonElement> me : o.getAsJsonObject("pics").entrySet()) {
                    String id = PictureFiles.id(me.getKey());
                    if (id == null || !me.getValue().isJsonObject()) continue;
                    JsonObject j = me.getValue().getAsJsonObject();
                    Entry e = new Entry();
                    e.taken = l(j, "t");
                    e.seen = l(j, "s");
                    e.bytes = l(j, "b");
                    e.dim = j.has("d") ? j.get("d").getAsString() : "";
                    e.x = (int) l(j, "x");
                    e.y = (int) l(j, "y");
                    e.z = (int) l(j, "z");
                    e.dark = (int) l(j, "k");
                    e.sky = j.has("sky") && j.get("sky").getAsBoolean();
                    e.refresh = j.has("r") && j.get("r").getAsBoolean();
                    e.has = !j.has("h") || j.get("h").getAsBoolean();
                    idx.entries.put(id, e);
                }
            }
            if (o.has("hide") && o.get("hide").isJsonArray()) {
                for (JsonElement h : o.getAsJsonArray("hide")) idx.hidden.add(h.getAsString());
            }
        } catch (RuntimeException ignored) {
            // keep what was read
        }
        return idx;
    }

    private static long l(JsonObject j, String k) {
        try {
            return j.has(k) ? j.get(k).getAsLong() : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ caps

    /** One picture on disk for the caps: its id, when it was last seen (or the file's time) and its size. */
    public record Item(String id, long time, long bytes) {}

    /**
     * Which pictures to delete so at most {@code maxCount} remain and they use at most {@code maxBytes}: the least
     * recently seen first. Returns their ids, oldest first.
     */
    public static List<String> evict(List<Item> items, int maxCount, long maxBytes) {
        List<Item> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingLong(Item::time).thenComparing(Item::id));
        long bytes = 0;
        for (Item i : sorted) bytes += Math.max(0, i.bytes());
        int count = sorted.size();
        List<String> out = new ArrayList<>();
        for (Item i : sorted) {
            if (count <= Math.max(0, maxCount) && bytes <= Math.max(0, maxBytes)) break;
            out.add(i.id());
            count--;
            bytes -= Math.max(0, i.bytes());
        }
        return out;
    }

    /** This index's pictures as items (last seen, size). Entries without a picture are left out. */
    public List<Item> items() {
        List<Item> out = new ArrayList<>();
        for (Map.Entry<String, Entry> me : entries.entrySet()) {
            Entry e = me.getValue();
            if (e.has) out.add(new Item(me.getKey(), Math.max(e.seen, e.taken), e.bytes));
        }
        return out;
    }

    /**
     * Least recently used order for the loaded textures: {@link #touch} on every draw, {@link #over} lists what to
     * unload (oldest first) past the cap. A picture drawn within the last {@code graceMs} is never unloaded, so a scene
     * that needs more than the cap doesn't load and unload the same pictures every tick.
     */
    public static final class Lru<K> {
        private final LinkedHashMap<K, Long> order = new LinkedHashMap<>(16, 0.75F, true);

        public void touch(K k, long now) {
            order.put(k, now);
        }

        public void remove(K k) {
            order.remove(k);
        }

        public int size() {
            return order.size();
        }

        /** Takes out and returns the oldest keys until at most {@code max} are left (keeping any drawn in the grace time). */
        public List<K> over(int max, long now, long graceMs) {
            List<K> out = new ArrayList<>();
            Iterator<Map.Entry<K, Long>> it = order.entrySet().iterator();
            int n = order.size();
            while (n > Math.max(0, max) && it.hasNext()) {
                Map.Entry<K, Long> e = it.next();
                if (now - e.getValue() < graceMs) break; // the rest were drawn even more recently
                out.add(e.getKey());
                it.remove();
                n--;
            }
            return out;
        }

        public void clear() {
            order.clear();
        }
    }
}
