package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Rift Vault screen's search box (job 19), no Minecraft types so it can be unit-tested. A view filter only: it runs
 * on the client and never moves an item.
 * <ul>
 * <li>A plain word matches the item's name (or its id).</li>
 * <li>{@code @word} matches the mod: its id or its display name.</li>
 * <li>{@code #word} matches any of the item's tags (with or without the namespace).</li>
 * </ul>
 * Every part must match (so {@code @minecraft #logs oak} is oak logs from vanilla). Case does not matter; parts are
 * matched as "contains". An empty query matches everything.
 * <p>
 * #281: tags come from the server's data, so a {@code #} part matches nothing where no world is loaded (the screen
 * export at the title screen). The "N found" count ({@link #count}) counts slots that hold a matching item.
 */
public final class VaultSearch {
    private VaultSearch() {}

    /** What the search needs to know about one item. Tags are only asked for when the query has a {@code #} part. */
    public interface Entry {
        String name();

        String id();

        String modId();

        String modName();

        Iterable<String> tags();
    }

    /** A plain entry (tests, samples). */
    public record Simple(String name, String id, String modId, String modName, List<String> tags) implements Entry {}

    /** A parsed query. */
    public record Query(List<String> words, List<String> mods, List<String> tags) {
        public boolean isEmpty() {
            return words.isEmpty() && mods.isEmpty() && tags.isEmpty();
        }

        public boolean matches(Entry e) {
            if (isEmpty()) return true;
            if (!words.isEmpty()) {
                String name = low(e.name()), id = low(e.id());
                for (String w : words) if (!name.contains(w) && !id.contains(w)) return false;
            }
            if (!mods.isEmpty()) {
                String modId = low(e.modId()), modName = low(e.modName());
                for (String m : mods) if (!modId.contains(m) && !modName.contains(m)) return false;
            }
            if (!tags.isEmpty()) {
                List<String> have = new ArrayList<>();
                for (String t : e.tags()) have.add(low(t));
                for (String t : tags) {
                    boolean any = false;
                    for (String h : have) {
                        if (h.contains(t)) {
                            any = true;
                            break;
                        }
                    }
                    if (!any) return false;
                }
            }
            return true;
        }
    }

    /**
     * #281: the "N found" count: how many of {@code slots} slots hold an item ({@code filled}) that matches
     * ({@code matches}). An empty slot kept for an item can match (it shows bright) but is not counted: it holds nothing.
     */
    public static int count(int slots, java.util.function.IntPredicate filled, java.util.function.IntPredicate matches) {
        int n = 0;
        for (int i = 0; i < slots; i++) if (filled.test(i) && matches.test(i)) n++;
        return n;
    }

    public static final Query EMPTY = new Query(List.of(), List.of(), List.of());

    public static Query parse(String text) {
        if (text == null || text.isBlank()) return EMPTY;
        List<String> words = new ArrayList<>(), mods = new ArrayList<>(), tags = new ArrayList<>();
        for (String part : text.trim().split("\\s+")) {
            String p = low(part);
            if (p.startsWith("@")) {
                if (p.length() > 1) mods.add(p.substring(1));
            } else if (p.startsWith("#")) {
                if (p.length() > 1) tags.add(p.substring(1));
            } else if (!p.isEmpty()) words.add(p);
        }
        return new Query(List.copyOf(words), List.copyOf(mods), List.copyOf(tags));
    }

    private static String low(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
