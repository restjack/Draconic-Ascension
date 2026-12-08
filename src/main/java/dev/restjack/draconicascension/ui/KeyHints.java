package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Key hints in tooltips (#104): one hint per line, "Key: effect", no full stop, grey, after the name, state and
 * what-it-does lines, always in the order of {@link Key} (STYLE-GUIDE section 3, "Tooltips"). Screens, item and block
 * tooltips build their hints here instead of writing "Click: next. Right-click: back." into one lang line.
 * <p>
 * The "Key: " part comes from one lang template per key ({@code ui.draconicascension.key.<id>} = "Click: %s"), the
 * effect from the caller's own lang key. Plain Java (no Minecraft classes): {@link #lines} takes the caller's
 * translate function, for example {@code hints.lines((k, a) -> Component.translatable(k, a).withStyle(GRAY))}.
 */
public final class KeyHints {
    /**
     * The keys, in the order they are shown. Right-click also means right-clicking a block or using an item in the
     * world (item and block tooltips).
     */
    public enum Key {
        CLICK("Click"),
        DOUBLE_CLICK("Double-click"),
        RIGHT_CLICK("Right-click"),
        /** In the world: sneak and right-click the block, or sneak and use the item. */
        SNEAK_RIGHT_CLICK("Sneak + right-click"),
        SHIFT_CLICK("Shift-click"),
        SHIFT_RIGHT_CLICK("Shift-right-click"),
        CTRL_CLICK("Ctrl-click"),
        CTRL_SHIFT_CLICK("Ctrl+Shift-click"),
        SCROLL("Scroll"),
        DRAG("Drag"),
        ALT_CLICK("Alt-click");

        /** The English word, as the lang template starts. */
        public final String word;

        Key(String word) {
            this.word = word;
        }

        /** Lang key of this key's template, e.g. {@code ui.draconicascension.key.right_click} = "Right-click: %s". */
        public String template() {
            return TEMPLATE_PREFIX + name().toLowerCase(Locale.ROOT);
        }
    }

    public static final String TEMPLATE_PREFIX = "ui.draconicascension.key.";
    /** Between the key and its effect. */
    public static final String SEPARATOR = ": ";
    /** Between hints when several share one line (a status line, not a tooltip). */
    public static final String ROW_SEPARATOR = " · ";

    private record Hint(String effectKey, Object[] args) {}

    private final Map<Key, Hint> hints = new EnumMap<>(Key.class);

    private KeyHints() {}

    public static KeyHints of() {
        return new KeyHints();
    }

    /** Adds a hint; the effect is a lang key with its arguments. One hint per key. */
    public KeyHints add(Key key, String effectKey, Object... args) {
        if (hints.containsKey(key)) throw new IllegalArgumentException("two hints for " + key);
        hints.put(key, new Hint(effectKey, args));
        return this;
    }

    public KeyHints click(String effectKey, Object... args) { return add(Key.CLICK, effectKey, args); }
    public KeyHints doubleClick(String effectKey, Object... args) { return add(Key.DOUBLE_CLICK, effectKey, args); }
    public KeyHints rightClick(String effectKey, Object... args) { return add(Key.RIGHT_CLICK, effectKey, args); }
    public KeyHints sneakRightClick(String effectKey, Object... args) { return add(Key.SNEAK_RIGHT_CLICK, effectKey, args); }
    public KeyHints shiftClick(String effectKey, Object... args) { return add(Key.SHIFT_CLICK, effectKey, args); }
    public KeyHints shiftRightClick(String effectKey, Object... args) { return add(Key.SHIFT_RIGHT_CLICK, effectKey, args); }
    public KeyHints ctrlClick(String effectKey, Object... args) { return add(Key.CTRL_CLICK, effectKey, args); }
    public KeyHints ctrlShiftClick(String effectKey, Object... args) { return add(Key.CTRL_SHIFT_CLICK, effectKey, args); }
    public KeyHints scroll(String effectKey, Object... args) { return add(Key.SCROLL, effectKey, args); }
    public KeyHints drag(String effectKey, Object... args) { return add(Key.DRAG, effectKey, args); }
    public KeyHints altClick(String effectKey, Object... args) { return add(Key.ALT_CLICK, effectKey, args); }

    /** Shared effect: a cycle button's click. */
    public static final String NEXT = "ui.draconicascension.hint.next";
    /** Shared effect: a cycle button's right-click. */
    public static final String BACK = "ui.draconicascension.hint.back";

    /** Shared effect: Locate (find the block or point in the world, #91). */
    public static final String LOCATE = "ui.draconicascension.hint.locate";
    /** Shared effect: a number step ("steps of 10"). */
    public static final String STEPS = "ui.draconicascension.hint.steps";

    /** Cycle button hints: "Click: next", "Right-click: back". */
    public static KeyHints cycle() {
        return of().click(NEXT).rightClick(BACK);
    }

    /** The keys that have a hint, in the shown order. */
    public List<Key> keys() {
        return new ArrayList<>(hints.keySet());
    }

    public boolean isEmpty() {
        return hints.isEmpty();
    }

    /**
     * One line per hint, in the shown order. {@code translatable} makes a text from a lang key and its arguments
     * (e.g. {@code Component::translatable}); it is called once for the effect and once for the template around it.
     */
    public <T> List<T> lines(BiFunction<String, Object[], T> translatable) {
        List<T> out = new ArrayList<>(hints.size());
        for (Map.Entry<Key, Hint> e : hints.entrySet()) {
            T effect = translatable.apply(e.getValue().effectKey(), e.getValue().args());
            out.add(translatable.apply(e.getKey().template(), new Object[]{effect}));
        }
        return out;
    }

    // ------------------------------------------------------------------ format checks (lang test, #104)

    /** True when each key comes after the one before it in the shown order. */
    public static boolean inOrder(List<Key> keys) {
        for (int i = 1; i < keys.size(); i++) if (keys.get(i).ordinal() <= keys.get(i - 1).ordinal()) return false;
        return true;
    }

    /**
     * True for a status line that holds several hints: each one well formed, joined by {@link #ROW_SEPARATOR}, in the
     * shown order ("Shift-click: a stack · Alt-click: lock a slot").
     */
    public static boolean wellFormedRow(String line) {
        List<Key> keys = new ArrayList<>();
        for (String part : line.split(java.util.regex.Pattern.quote(ROW_SEPARATOR), -1)) {
            if (!wellFormed(part)) return false;
            keys.add(keyOf(part));
        }
        return inOrder(keys);
    }

    /** The English template for a key: "Right-click: %s". */
    public static String englishTemplate(Key key) {
        return key.word + SEPARATOR + "%s";
    }

    /** The key a finished hint line starts with ("Shift-click: steps of 10" is SHIFT_CLICK), or null. */
    public static Key keyOf(String line) {
        Key best = null;
        for (Key k : Key.values())
            if (line.startsWith(k.word + SEPARATOR) && (best == null || k.word.length() > best.word.length())) best = k;
        return best;
    }

    /**
     * True when a finished line keeps the format: a known key, ": ", then one short effect with no full stop and no
     * second hint in it.
     */
    public static boolean wellFormed(String line) {
        Key k = keyOf(line);
        if (k == null) return false;
        String effect = line.substring(k.word.length() + SEPARATOR.length());
        if (effect.isBlank() || effect.endsWith(".") || effect.contains(". ")) return false;
        String lower = effect.toLowerCase(Locale.ROOT);
        for (Key other : Key.values())
            if (lower.contains(other.word.toLowerCase(Locale.ROOT) + SEPARATOR)) return false;
        return true;
    }
}
