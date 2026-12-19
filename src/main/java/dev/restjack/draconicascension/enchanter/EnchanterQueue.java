package dev.restjack.draconicascension.enchanter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * #435: the Enchanter's job list: enchantments and the level each should reach ("Sharpness V, Unbreaking III"), in the
 * order they are done. With Auto on, each item in the Item slot gets every step of the list that fits it, one job at a
 * time, and then goes on to the output slot. Plain Java (unit-tested), immutable: every change gives a new list.
 * <p>
 * Automation never takes XP: a step only goes as high as the Enchanter has learned ({@link EnchanterLibrary}), so
 * every level it pays is a learned level (no XP, {@link EnchanterLogic#stepCost}). {@link #target} is that rule; a
 * step that does not fit (wrong item, a clash, already at level, nothing learned high enough) is skipped and the item
 * still comes out. {@link #plan} prices the whole list for one item (the screen's total).
 * <p>
 * Saved and synced as {@link #encode()} text, in list order: "minecraft:sharpness=5,minecraft:unbreaking=3".
 */
public final class EnchanterQueue {
    /** At most this many entries (the Settings window shows them all). */
    public static final int MAX = 8;
    public static final EnchanterQueue EMPTY = new EnchanterQueue(List.of());

    /** One entry: an enchantment id and the level it should reach. */
    public record Entry(String id, int level) {}

    private final List<Entry> entries;

    private EnchanterQueue(List<Entry> entries) {
        this.entries = entries;
    }

    /** A list of these entries: ids lower case, levels held to 1..255, one entry per id (the later one wins its place), at most {@link #MAX}. */
    public static EnchanterQueue of(List<Entry> in) {
        LinkedHashMap<String, Integer> m = new LinkedHashMap<>();
        for (Entry e : in) {
            if (e == null || e.id() == null || e.id().isBlank() || e.level() < 1) continue;
            String id = e.id().trim().toLowerCase(Locale.ROOT);
            if (!m.containsKey(id) && m.size() >= MAX) continue;
            m.put(id, Math.min(EnchanterLogic.GAME_MAX, e.level()));
        }
        if (m.isEmpty()) return EMPTY;
        List<Entry> out = new ArrayList<>(m.size());
        m.forEach((id, l) -> out.add(new Entry(id, l)));
        return new EnchanterQueue(List.copyOf(out));
    }

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public int size() {
        return entries.size();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public boolean full() {
        return entries.size() >= MAX;
    }

    /**
     * The list with {@code id} at {@code level}: an entry already there changes its level in place, a new one goes at
     * the end; {@code this} when the list is full or nothing changes.
     */
    public EnchanterQueue with(String id, int level) {
        if (id == null || id.isBlank() || level < 1) return this;
        String key = id.trim().toLowerCase(Locale.ROOT);
        List<Entry> l = new ArrayList<>(entries);
        int at = indexOf(key);
        Entry e = new Entry(key, Math.min(EnchanterLogic.GAME_MAX, level));
        if (at >= 0) {
            if (l.get(at).equals(e)) return this;
            l.set(at, e);
        } else {
            if (full()) return this;
            l.add(e);
        }
        return of(l);
    }

    /** The list without entry {@code index}; {@code this} when there is none. */
    public EnchanterQueue without(int index) {
        if (index < 0 || index >= entries.size()) return this;
        List<Entry> l = new ArrayList<>(entries);
        l.remove(index);
        return of(l);
    }

    public int indexOf(String id) {
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).id().equals(id)) return i;
        return -1;
    }

    /**
     * The level automation raises an enchantment to: the entry's level, but no higher than the Enchanter has learned
     * nor the tier's cap. 0 when that is not above the level the item has (nothing to do: the step is skipped).
     */
    public static int target(int wanted, int current, int learned, int cap) {
        int to = Math.min(wanted, Math.min(learned, cap));
        return to > Math.max(0, current) ? to : 0;
    }

    // ------------------------------------------------------------------ pricing over the list

    /** What the plan knows of an enchantment: vanilla max, anvil weight, the tier's cap, and whether the item can hold it. */
    public record Info(int vanillaMax, int weight, int cap, boolean fits) {}

    /** One planned step: raise {@code id} from {@code from} to {@code to} for {@code cost} (no XP). */
    public record Step(String id, int from, int to, EnchanterLogic.Cost cost) {}

    /** Why an entry is skipped for this item. */
    public enum Skip { UNKNOWN, NOT_SUPPORTED, CONFLICT, NOT_LEARNED, DONE }

    /** The plan for one item: the steps in order, what each skipped entry was skipped for, and the total. */
    public record Plan(List<Step> steps, Map<String, Skip> skipped, EnchanterLogic.Cost total) {
        public boolean empty() {
            return steps.isEmpty();
        }
    }

    /**
     * The whole list on one item, as the Enchanter will do it: each entry in order, on the item as the steps before
     * left it (so the work cost grows with every enchantment added, and a later entry can clash with an earlier one).
     *
     * @param onItem  the item's enchantments now, id to level
     * @param info    an enchantment's facts on this item and tier; null when the game has no such enchantment
     * @param clashes true when two ids can't be on one item
     */
    public Plan plan(EnchanterLogic.Tuning u, Map<String, Integer> onItem, EnchanterLibrary library, Function<String, Info> info,
                     BiPredicate<String, String> clashes) {
        return plan(u, -1, onItem, library, info, clashes);
    }

    /** #602: {@link #plan(EnchanterLogic.Tuning, Map, EnchanterLibrary, Function, BiPredicate)} at a tier's price (-1: the plain price). */
    public Plan plan(EnchanterLogic.Tuning u, int tier, Map<String, Integer> onItem, EnchanterLibrary library, Function<String, Info> info,
                     BiPredicate<String, String> clashes) {
        LinkedHashMap<String, Integer> now = new LinkedHashMap<>(onItem);
        List<Step> steps = new ArrayList<>();
        Map<String, Skip> skipped = new LinkedHashMap<>();
        EnchanterLogic.Cost total = EnchanterLogic.Cost.NONE;
        for (Entry e : entries) {
            Info f = info.apply(e.id());
            if (f == null) {
                skipped.put(e.id(), Skip.UNKNOWN);
                continue;
            }
            if (!f.fits()) {
                skipped.put(e.id(), Skip.NOT_SUPPORTED);
                continue;
            }
            boolean clash = false;
            for (String o : now.keySet()) if (!o.equals(e.id()) && clashes.test(e.id(), o)) clash = true;
            if (clash) {
                skipped.put(e.id(), Skip.CONFLICT);
                continue;
            }
            int cur = now.getOrDefault(e.id(), 0);
            int learned = library.level(e.id());
            int to = target(e.level(), cur, learned, f.cap());
            if (to == 0) {
                skipped.put(e.id(), cur >= Math.min(e.level(), f.cap()) ? Skip.DONE : Skip.NOT_LEARNED);
                continue;
            }
            int others = now.size() - (cur > 0 ? 1 : 0);
            EnchanterLogic.Cost c = EnchanterLogic.enchantCost(u, cur, to, f.vanillaMax(), f.weight(), learned, others);
            if (tier >= 0) c = EnchanterLogic.atTier(u, tier, c); // #602
            steps.add(new Step(e.id(), cur, to, c));
            total = total.plus(c);
            now.put(e.id(), to);
        }
        return new Plan(List.copyOf(steps), Collections.unmodifiableMap(skipped), total);
    }

    // ------------------------------------------------------------------ save text

    /** "minecraft:sharpness=5,minecraft:unbreaking=3", in list order. */
    public String encode() {
        StringBuilder b = new StringBuilder();
        for (Entry e : entries) {
            if (!b.isEmpty()) b.append(',');
            b.append(e.id()).append('=').append(e.level());
        }
        return b.toString();
    }

    /** Reads {@link #encode()} text; bad parts are skipped. */
    public static EnchanterQueue decode(String text) {
        if (text == null || text.isBlank()) return EMPTY;
        List<Entry> l = new ArrayList<>();
        for (String part : text.split(",")) {
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                l.add(new Entry(part.substring(0, eq), Integer.parseInt(part.substring(eq + 1).trim())));
            } catch (NumberFormatException ignored) {
                // skip it
            }
        }
        return of(l);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof EnchanterQueue q && q.entries.equals(entries);
    }

    @Override
    public int hashCode() {
        return entries.hashCode();
    }

    @Override
    public String toString() {
        return "EnchanterQueue{" + encode() + "}";
    }
}
