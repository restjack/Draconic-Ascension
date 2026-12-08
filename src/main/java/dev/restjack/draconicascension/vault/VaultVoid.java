package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The Void card (job 19, run 2g), no Minecraft types. It destroys listed items that pipes, hoppers or a Push / Pull card
 * bring in: {@link #ALWAYS} (as soon as they come, e.g. mob-farm armour) or {@link #WHEN_FULL} (only what no longer
 * fits, e.g. quarry cobble). Items a player puts in by hand are never destroyed.
 * <p>
 * The list: 9 items (by id) plus tag and mod chips ({@code #c:armors}, {@code @minecraft}); quick picks "Anything that
 * doesn't stack" and "Damaged items" (off by default); "Keep enchanted items" (on by default) wins over everything.
 * The setup lives on the card item, so it travels with the card. The "Recently destroyed" tray (last 9, kept 5 minutes)
 * and "Destroyed today" are in memory only; "today" ends at real midnight, server time (the owner, 2026-12-05).
 */
public final class VaultVoid {
    private VaultVoid() {}

    public static final int ALWAYS = 0, WHEN_FULL = 1;
    public static final int ITEMS = 9, TRAY = 9, DEFAULT_TRAY_SECONDS = 300;
    public static final String[] MODE_NAMES = {"always", "when_full"};

    /** A Void card's setup. Immutable. */
    public record Setup(int mode, List<String> items, List<String> chips, boolean unstackable, boolean damaged, boolean keepEnchanted) {
        public static final Setup DEFAULT = new Setup(ALWAYS, List.of(), List.of(), false, false, true);

        public Setup {
            mode = mode == WHEN_FULL ? WHEN_FULL : ALWAYS;
            List<String> i = new ArrayList<>();
            if (items != null) for (String s : items) if (s != null && !s.isEmpty() && !i.contains(s) && i.size() < ITEMS) i.add(s);
            List<String> c = new ArrayList<>();
            if (chips != null) for (String s : chips) {
                String n = VaultFilter.chip(s);
                if (n != null && !c.contains(n) && c.size() < VaultFilter.CHIPS) c.add(n);
            }
            items = List.copyOf(i);
            chips = List.copyOf(c);
        }

        /** Nothing listed and no quick pick: it destroys nothing. */
        public boolean idle() {
            return items.isEmpty() && chips.isEmpty() && !unstackable && !damaged;
        }

        public boolean usesTags() {
            for (String c : chips) if (c.startsWith("#")) return true;
            return false;
        }

        public Setup withMode(int m) {
            return new Setup(m, items, chips, unstackable, damaged, keepEnchanted);
        }

        public Setup withItem(int index, String id) {
            if (id == null || id.isEmpty() || items.contains(id)) return this;
            List<String> l = new ArrayList<>(items);
            if (index >= 0 && index < l.size()) l.set(index, id);
            else if (l.size() < ITEMS) l.add(id);
            else return this;
            return new Setup(mode, l, chips, unstackable, damaged, keepEnchanted);
        }

        public Setup withoutItem(int index) {
            if (index < 0 || index >= items.size()) return this;
            List<String> l = new ArrayList<>(items);
            l.remove(index);
            return new Setup(mode, l, chips, unstackable, damaged, keepEnchanted);
        }

        public Setup withChip(String raw) {
            String c = VaultFilter.chip(raw);
            if (c == null || chips.contains(c) || chips.size() >= VaultFilter.CHIPS) return this;
            List<String> l = new ArrayList<>(chips);
            l.add(c);
            return new Setup(mode, items, l, unstackable, damaged, keepEnchanted);
        }

        public Setup withoutChip(int index) {
            if (index < 0 || index >= chips.size()) return this;
            List<String> l = new ArrayList<>(chips);
            l.remove(index);
            return new Setup(mode, items, l, unstackable, damaged, keepEnchanted);
        }

        /** Flag 0 "Anything that doesn't stack", 1 "Damaged items", 2 "Keep enchanted items". */
        public Setup withFlag(int flag, boolean on) {
            return new Setup(mode, items, chips, flag == 0 ? on : unstackable, flag == 1 ? on : damaged, flag == 2 ? on : keepEnchanted);
        }

        public boolean flag(int flag) {
            return flag == 0 ? unstackable : flag == 1 ? damaged : keepEnchanted;
        }
    }

    /** What the card needs to know about an item. */
    public record Item(String id, String mod, Iterable<String> tags, int maxStack, boolean damaged, boolean enchanted) {}

    /** Whether this item is on the card's list (enchanted items are kept when "Keep enchanted" is on). */
    public static boolean listed(Setup s, Item it) {
        if (s == null || it == null) return false;
        if (s.keepEnchanted() && it.enchanted()) return false;
        if (s.unstackable() && it.maxStack() <= 1) return true;
        if (s.damaged() && it.damaged()) return true;
        if (s.items().contains(it.id())) return true;
        // #130 (from #120): the chips match through the shared filter rule, like the vault's own filter
        java.util.Set<String> tags = new java.util.HashSet<>();
        if (it.tags() != null) for (String t : it.tags()) tags.add(t);
        return dev.restjack.draconicascension.ui.FilterList.matches(s.chips(), (it.mod() == null ? "" : it.mod()) + ":item", tags::contains);
    }

    /**
     * How many of {@code amount} a pipe insert destroys, when {@code fits} of them fit in the channel: Always destroys
     * them all (none is stored), Only when full destroys what does not fit. 0 for an item that isn't listed.
     */
    public static int destroyed(Setup s, boolean listed, int amount, int fits) {
        if (!listed || amount <= 0) return 0;
        return s.mode() == ALWAYS ? amount : Math.max(0, amount - Math.max(0, fits));
    }

    /** "Destroyed today": a count that starts again on a new day (the caller gives the server's local date as a day number). */
    public static final class Day {
        private long day = Long.MIN_VALUE, count;

        public void add(long n, long today) {
            if (today != day) {
                day = today;
                count = 0;
            }
            count += Math.max(0, n);
        }

        public long count(long today) {
            return today == day ? count : 0;
        }
    }

    /** One tray entry: an item, how many, and when they were destroyed (ms). */
    public record Entry<K>(K item, long count, long at) {}

    /**
     * The "Recently destroyed" tray: the last {@link #TRAY} kinds destroyed, newest first, each kept {@code keepMs}.
     * The same item destroyed again adds to its entry and moves it to the front. Taking from it gives up to one stack.
     */
    public static final class Tray<K> {
        private final List<Entry<K>> entries = new ArrayList<>();

        public void add(K item, long n, long now) {
            if (item == null || n <= 0) return;
            long had = 0;
            for (int i = 0; i < entries.size(); i++)
                if (Objects.equals(entries.get(i).item(), item)) {
                    had = entries.remove(i).count();
                    break;
                }
            entries.add(0, new Entry<>(item, had + n, now));
            while (entries.size() > TRAY) entries.remove(entries.size() - 1);
        }

        /** Drops entries older than {@code keepMs}. */
        public void prune(long now, long keepMs) {
            entries.removeIf(e -> now - e.at() > keepMs);
        }

        public List<Entry<K>> entries(long now, long keepMs) {
            prune(now, keepMs);
            return List.copyOf(entries);
        }

        /** Takes up to {@code max} of entry {@code index}; returns how many, 0 when there is no such entry. */
        public long take(int index, long max) {
            if (index < 0 || index >= entries.size() || max <= 0) return 0;
            Entry<K> e = entries.get(index);
            long n = Math.min(max, e.count());
            if (n >= e.count()) entries.remove(index);
            else entries.set(index, new Entry<>(e.item(), e.count() - n, e.at()));
            return n;
        }

        /** Puts back what could not be given (the player's inventory was full). */
        public void putBack(int index, K item, long n, long at) {
            if (n <= 0) return;
            for (int i = 0; i < entries.size(); i++)
                if (Objects.equals(entries.get(i).item(), item)) {
                    Entry<K> e = entries.get(i);
                    entries.set(i, new Entry<>(item, e.count() + n, e.at()));
                    return;
                }
            entries.add(Math.max(0, Math.min(index, entries.size())), new Entry<>(item, n, at));
            while (entries.size() > TRAY) entries.remove(entries.size() - 1);
        }

        public @org.jetbrains.annotations.Nullable Entry<K> get(int index) {
            return index >= 0 && index < entries.size() ? entries.get(index) : null;
        }
    }
}
