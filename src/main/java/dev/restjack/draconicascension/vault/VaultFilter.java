package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A vault's pipe filter (run 2f; it replaces the 18-item insert whitelist): an Allow list or a Block list of up to 18
 * items plus up to 8 tag and mod chips ({@code #c:ores}, {@code @mekanism}). Items match by item id, never by
 * components. An empty filter lets everything in, whichever mode it is in. Only pipes are filtered: a player's own
 * clicks never are. Immutable; no Minecraft types (items are ids such as {@code minecraft:stone}).
 */
public final class VaultFilter {
    public static final int ITEMS = 18, CHIPS = 8;
    /** Longest chip text, the {@code #} or {@code @} included. */
    public static final int CHIP_MAX = 64;
    public static final VaultFilter EMPTY = new VaultFilter(false, List.of(), List.of());

    public final boolean block;
    public final List<String> items, chips;

    public VaultFilter(boolean block, List<String> items, List<String> chips) {
        this.block = block;
        List<String> i = new ArrayList<>();
        if (items != null) for (String s : items) if (s != null && !s.isEmpty() && !i.contains(s) && i.size() < ITEMS) i.add(s);
        List<String> c = new ArrayList<>();
        if (chips != null) for (String s : chips) {
            String n = chip(s);
            if (n != null && !c.contains(n) && c.size() < CHIPS) c.add(n);
        }
        this.items = List.copyOf(i);
        this.chips = List.copyOf(c);
    }

    public boolean isEmpty() {
        return items.isEmpty() && chips.isEmpty();
    }

    /** An old whitelist: its items become an Allow list. */
    public static VaultFilter fromWhitelist(List<String> itemIds) {
        return new VaultFilter(false, itemIds, List.of());
    }

    /**
     * Is the item on the list: its id is, or one of its tags ({@code #ns:path}) or its mod ({@code @ns}) is a chip.
     *
     * @param tags the item's tags without the {@code #}, such as {@code c:ores}
     */
    public boolean listed(String itemId, String modId, Iterable<String> tags) {
        if (itemId != null && items.contains(itemId)) return true;
        for (String c : chips) {
            if (c.startsWith("@") && c.substring(1).equals(modId)) return true;
            if (c.startsWith("#") && tags != null) for (String t : tags) if (c.substring(1).equals(t)) return true;
        }
        return false;
    }

    /** Pipes may put the item in: an empty filter lets everything in; Allow: only what is listed; Block: all but that. */
    public boolean allows(String itemId, String modId, Iterable<String> tags) {
        if (isEmpty()) return true;
        boolean on = listed(itemId, modId, tags);
        return block != on;
    }

    /** Whether the filter needs the item's tags at all (a tag chip is on it). */
    public boolean usesTags() {
        for (String c : chips) if (c.startsWith("#")) return true;
        return false;
    }

    // ------------------------------------------------------------------ chips

    /**
     * A chip as typed, cleaned: {@code #namespace:path} (a tag) or {@code @namespace} (a mod), lower case, no spaces.
     * A tag without a namespace gets {@code c:} ({@code #ores} is {@code #c:ores}). Null when it is not a chip.
     */
    public static String chip(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.length() < 2 || s.length() > CHIP_MAX) return null;
        char kind = s.charAt(0);
        String body = s.substring(1);
        if (kind == '@') return validNamespace(body) ? s : null;
        if (kind != '#') return null;
        if (!body.contains(":")) body = "c:" + body;
        int colon = body.indexOf(':');
        String ns = body.substring(0, colon), path = body.substring(colon + 1);
        if (!validNamespace(ns) || !validPath(path)) return null;
        return "#" + ns + ":" + path;
    }

    static boolean validNamespace(String s) {
        if (s.isEmpty()) return false;
        for (char c : s.toCharArray()) if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.')) return false;
        return true;
    }

    static boolean validPath(String s) {
        if (s.isEmpty()) return false;
        for (char c : s.toCharArray())
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/')) return false;
        return true;
    }

    // ------------------------------------------------------------------ changes (each returns a new filter)

    public VaultFilter withBlock(boolean b) {
        return new VaultFilter(b, items, chips);
    }

    /** Box {@code index} takes {@code itemId} (the next free box when {@code index} is past the end). Unchanged if listed or full. */
    public VaultFilter withItem(int index, String itemId) {
        if (itemId == null || itemId.isEmpty() || items.contains(itemId)) return this;
        List<String> l = new ArrayList<>(items);
        if (index >= 0 && index < l.size()) l.set(index, itemId);
        else if (l.size() < ITEMS) l.add(itemId);
        else return this;
        return new VaultFilter(block, l, chips);
    }

    public VaultFilter withoutItem(int index) {
        if (index < 0 || index >= items.size()) return this;
        List<String> l = new ArrayList<>(items);
        l.remove(index);
        return new VaultFilter(block, l, chips);
    }

    /** Adds a chip (cleaned by {@link #chip}); unchanged when it is not valid, already there or the chips are full. */
    public VaultFilter withChip(String raw) {
        String c = chip(raw);
        if (c == null || chips.contains(c) || chips.size() >= CHIPS) return this;
        List<String> l = new ArrayList<>(chips);
        l.add(c);
        return new VaultFilter(block, items, l);
    }

    public VaultFilter withoutChip(int index) {
        if (index < 0 || index >= chips.size()) return this;
        List<String> l = new ArrayList<>(chips);
        l.remove(index);
        return new VaultFilter(block, items, l);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof VaultFilter f && block == f.block && items.equals(f.items) && chips.equals(f.chips);
    }

    @Override
    public int hashCode() {
        return Objects.hash(block, items, chips);
    }

    @Override
    public String toString() {
        return (block ? "block" : "allow") + items + chips;
    }
}
