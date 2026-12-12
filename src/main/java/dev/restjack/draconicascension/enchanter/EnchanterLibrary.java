package dev.restjack.draconicascension.enchanter;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * #434: what a Draconic Enchanter has learned from enchanted books: enchantment id to the highest level learned. A book
 * raises an enchantment to the book's level when that is higher; two lower books do not make a higher one. Learned
 * levels cost no XP and a bit more OP ({@link EnchanterLogic#stepCost}). Plain Java (unit-tested), immutable: every
 * change gives a new library, so a copy handed out (the item's data component, the screen) never changes under you.
 * <p>
 * Kept on the dropped block item (the {@code enchanter_data} component, key {@link #KEY}), carried up by the tier
 * upgrade, synced to the screen as {@link #encode()} text. #435 (automation) reads the same library.
 */
public final class EnchanterLibrary {
    /** The key under the item's data component and the block's save. */
    public static final String KEY = "learned";
    public static final EnchanterLibrary EMPTY = new EnchanterLibrary(new TreeMap<>());

    private final TreeMap<String, Integer> levels;

    private EnchanterLibrary(TreeMap<String, Integer> levels) {
        this.levels = levels;
    }

    /** A library of these levels (ids lower case; levels below 1 left out, above 255 held to 255). */
    public static EnchanterLibrary of(Map<String, Integer> levels) {
        TreeMap<String, Integer> m = new TreeMap<>();
        levels.forEach((id, l) -> put(m, id, l == null ? 0 : l));
        return m.isEmpty() ? EMPTY : new EnchanterLibrary(m);
    }

    private static void put(TreeMap<String, Integer> m, String id, int level) {
        if (id == null || id.isBlank() || level < 1) return;
        m.merge(id.trim().toLowerCase(java.util.Locale.ROOT), Math.min(EnchanterLogic.GAME_MAX, level), Math::max);
    }

    /** The learned level of {@code id}; 0 when not learned. */
    public int level(String id) {
        return levels.getOrDefault(id, 0);
    }

    public boolean knows(String id) {
        return level(id) > 0;
    }

    /** How many enchantments are learned. */
    public int size() {
        return levels.size();
    }

    public boolean isEmpty() {
        return levels.isEmpty();
    }

    /** id to level, sorted by id, read only. */
    public Map<String, Integer> levels() {
        return Collections.unmodifiableMap(levels);
    }

    /**
     * The library after learning {@code id} at {@code level}: the higher of the two. {@code this} when nothing changes
     * (so {@code learn(...) == this} says "nothing new").
     */
    public EnchanterLibrary learn(String id, int level) {
        TreeMap<String, Integer> m = new TreeMap<>(levels);
        put(m, id, level);
        return m.equals(levels) ? this : new EnchanterLibrary(m);
    }

    /** The library after learning every entry of {@code book} (id to level); {@code this} when none is new. */
    public EnchanterLibrary learnAll(Map<String, Integer> book) {
        EnchanterLibrary out = this;
        for (Map.Entry<String, Integer> e : book.entrySet()) out = out.learn(e.getKey(), e.getValue() == null ? 0 : e.getValue());
        return out;
    }

    /** How many entries {@code after} raised compared with this one. */
    public int raisedIn(EnchanterLibrary after) {
        int n = 0;
        for (Map.Entry<String, Integer> e : after.levels.entrySet()) if (e.getValue() > level(e.getKey())) n++;
        return n;
    }

    /** The two libraries together, each enchantment at the higher level (an upgrade or a merge of saves). */
    public EnchanterLibrary with(EnchanterLibrary other) {
        return learnAll(other.levels);
    }

    /** "minecraft:sharpness=5,minecraft:thorns=3": the screen's synced copy. */
    public String encode() {
        StringBuilder b = new StringBuilder();
        levels.forEach((id, l) -> {
            if (!b.isEmpty()) b.append(',');
            b.append(id).append('=').append(l);
        });
        return b.toString();
    }

    /** Reads {@link #encode()} text; bad parts are skipped. */
    public static EnchanterLibrary decode(String text) {
        if (text == null || text.isBlank()) return EMPTY;
        TreeMap<String, Integer> m = new TreeMap<>();
        for (String part : text.split(",")) {
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                put(m, part.substring(0, eq), Integer.parseInt(part.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
                // skip it
            }
        }
        return m.isEmpty() ? EMPTY : new EnchanterLibrary(m);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof EnchanterLibrary l && l.levels.equals(levels);
    }

    @Override
    public int hashCode() {
        return levels.hashCode();
    }

    @Override
    public String toString() {
        return "EnchanterLibrary{" + encode() + "}";
    }
}
