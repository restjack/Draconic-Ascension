package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * The search of a drop-down pick list (#433, {@link DropPicker}): the typed text is split into words, and an entry
 * matches when every word is found in one of its texts (its shown name, its id, its mod's name), ignoring case and
 * where in the text it sits. "fire asp" finds Fire Aspect, "mine" finds every Minecraft one. Empty text matches all.
 * Plain Java ({@code PickSearchTest}).
 */
public final class PickSearch {
    private PickSearch() {}

    /** The typed text as lower-case words; none for blank text. */
    public static List<String> words(String query) {
        List<String> out = new ArrayList<>();
        if (query == null) return out;
        for (String w : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) if (!w.isEmpty()) out.add(w);
        return out;
    }

    /** Does an entry with these texts match the typed text? */
    public static boolean matches(String query, Collection<String> texts) {
        List<String> words = words(query);
        if (words.isEmpty()) return true;
        List<String> low = new ArrayList<>(texts.size());
        for (String t : texts) if (t != null) low.add(t.toLowerCase(Locale.ROOT));
        for (String w : words) {
            boolean found = false;
            for (String t : low) {
                if (t.contains(w)) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    /** The entries that match, in their order. */
    public static <T> List<T> filter(List<T> all, String query, Function<T, ? extends Collection<String>> texts) {
        if (words(query).isEmpty()) return all;
        List<T> out = new ArrayList<>();
        for (T t : all) if (matches(query, texts.apply(t))) out.add(t);
        return out;
    }

    /** The scroll step that keeps a list of {@code total} rows, {@code shown} at a time, in range. */
    public static int clampScroll(int scroll, int shown, int total) {
        return Math.max(0, Math.min(scroll, total - shown));
    }

    /** The scroll step that shows row {@code index} (-1: none, stays at the top) with the picked row in view. */
    public static int scrollTo(int index, int shown, int total) {
        if (index < 0) return 0;
        return clampScroll(index - shown / 2, shown, total);
    }
}
