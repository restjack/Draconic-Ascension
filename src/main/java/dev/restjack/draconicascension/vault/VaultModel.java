package dev.restjack.draconicascension.vault;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A Rift Vault channel's inventory (job 19): a row of slots, each holding one kind of item and a count. Generic over the
 * item key (NeoForge's ItemResource in game, plain strings in the tests), so the rules can be unit-tested without
 * Minecraft.
 * <ul>
 * <li>A slot holds up to max stack x the channel's multiplier; an item that does not stack holds 1.</li>
 * <li>The size only grows. A lower multiplier (config) never deletes anything: counts over the new capacity stay and
 * can only be taken out.</li>
 * <li>A locked slot holds an item that could not be read (its mod was removed): it can't be filled or emptied, and its
 * raw data is kept by the caller.</li>
 * <li>Each occupied slot pays its item's encoded size into a data budget: a channel limit and a per-item limit. A new
 * slot over either limit is refused.</li>
 * </ul>
 * Not thread-safe: the game only touches it on the server thread.
 */
public final class VaultModel<K> {
    /** What the model needs to know about an item key. */
    public interface Items<K> {
        /** The item's normal max stack size (1 for tools). */
        int maxStack(K key);

        /** The item's encoded size in bytes (its components), for the data budget. */
        long bytes(K key);
    }

    /** A copy of the whole state, for transaction snapshots. */
    public record Snapshot(Object[] keys, int[] counts, long[] bytes, boolean[] locked) {}

    private final Items<K> items;
    private Object[] keys;
    private int[] counts;
    private long[] bytes;
    private boolean[] locked;
    private int multiplier;
    private long channelLimit, itemLimit;

    public VaultModel(Items<K> items, int size, int multiplier, long channelLimit, long itemLimit) {
        this.items = Objects.requireNonNull(items);
        int n = Math.max(0, size);
        keys = new Object[n];
        counts = new int[n];
        bytes = new long[n];
        locked = new boolean[n];
        setLimits(multiplier, channelLimit, itemLimit);
    }

    /** New multiplier and limits (config change). Nothing already stored is touched. */
    public void setLimits(int multiplier, long channelLimit, long itemLimit) {
        this.multiplier = Math.max(1, multiplier);
        this.channelLimit = Math.max(0, channelLimit);
        this.itemLimit = Math.max(0, itemLimit);
    }

    public int multiplier() {
        return multiplier;
    }

    public int size() {
        return keys.length;
    }

    /** Grows to {@code n} slots; never shrinks. New slots go at the end, so no slot moves. True when it grew. */
    public boolean grow(int n) {
        if (n <= keys.length) return false;
        keys = Arrays.copyOf(keys, n);
        counts = Arrays.copyOf(counts, n);
        bytes = Arrays.copyOf(bytes, n);
        locked = Arrays.copyOf(locked, n);
        return true;
    }

    private boolean valid(int slot) {
        return slot >= 0 && slot < keys.length;
    }

    @SuppressWarnings("unchecked")
    public K key(int slot) {
        return valid(slot) ? (K) keys[slot] : null;
    }

    public int count(int slot) {
        return valid(slot) ? counts[slot] : 0;
    }

    public boolean isLocked(int slot) {
        return valid(slot) && locked[slot];
    }

    public boolean isEmpty(int slot) {
        return !valid(slot) || (keys[slot] == null && !locked[slot]);
    }

    /** Most of {@code key} one slot holds: max stack x multiplier, or 1 for an item that does not stack. */
    public int capacity(K key) {
        if (key == null) return 0;
        int ms = items.maxStack(key);
        if (ms <= 1) return 1;
        return (int) Math.min((long) ms * multiplier, Integer.MAX_VALUE / 2);
    }

    /** Capacity of this slot for {@code key} (0 when locked or holding another item). */
    public int capacity(int slot, K key) {
        if (!valid(slot) || locked[slot] || key == null) return 0;
        if (keys[slot] != null && !keys[slot].equals(key)) return 0;
        return capacity(key);
    }

    public long bytesUsed() {
        long b = 0;
        for (long v : bytes) b += v;
        return b;
    }

    public long channelLimit() {
        return channelLimit;
    }

    public long itemLimit() {
        return itemLimit;
    }

    /** Why a new slot of {@code key} would be refused: null when it fits, "item_too_big" or "channel_full_data". */
    public String budgetRefusal(K key) {
        long b = Math.max(0, items.bytes(key));
        if (b > itemLimit) return "item_too_big";
        if (bytesUsed() + b > channelLimit) return "channel_full_data";
        return null;
    }

    /** Puts up to {@code amount} of {@code key} into one slot. Returns how many went in. */
    public int insert(int slot, K key, int amount, boolean simulate) {
        if (key == null || amount <= 0 || !valid(slot) || locked[slot]) return 0;
        if (keys[slot] == null) {
            if (budgetRefusal(key) != null) return 0;
            int n = Math.min(amount, capacity(key));
            if (n > 0 && !simulate) {
                keys[slot] = key;
                counts[slot] = n;
                bytes[slot] = Math.max(0, items.bytes(key));
            }
            return n;
        }
        if (!keys[slot].equals(key)) return 0;
        int room = capacity(key) - counts[slot];
        if (room <= 0) return 0;
        int n = Math.min(amount, room);
        if (!simulate) counts[slot] += n;
        return n;
    }

    /** Puts up to {@code amount} of {@code key} anywhere: slots that hold it first, then empty slots in order. */
    public int insert(K key, int amount, boolean simulate) {
        if (key == null || amount <= 0) return 0;
        int left = amount;
        for (int i = 0; i < keys.length && left > 0; i++)
            if (!locked[i] && keys[i] != null && keys[i].equals(key)) left -= insert(i, key, left, simulate);
        if (simulate && left > 0) {
            // a simulated insert can't fill the same empty slot twice: count the room of each empty slot once
            if (budgetRefusal(key) != null) return amount - left;
            long free = 0;
            for (int i = 0; i < keys.length; i++) if (keys[i] == null && !locked[i]) free += capacity(key);
            return amount - left + (int) Math.min(left, free);
        }
        for (int i = 0; i < keys.length && left > 0; i++)
            if (!locked[i] && keys[i] == null) {
                int n = insert(i, key, left, false);
                if (n == 0) break; // over the data budget: no other empty slot fits either
                left -= n;
            }
        return amount - left;
    }

    /** Takes up to {@code amount} of {@code key} out of one slot. Returns how many came out. */
    public int extract(int slot, K key, int amount, boolean simulate) {
        if (key == null || amount <= 0 || !valid(slot) || locked[slot] || keys[slot] == null || !keys[slot].equals(key)) return 0;
        int n = Math.min(amount, counts[slot]);
        if (!simulate) {
            counts[slot] -= n;
            if (counts[slot] <= 0) clear(slot);
        }
        return n;
    }

    /** Takes up to {@code amount} of {@code key} from any slots, last slot first. */
    public int extract(K key, int amount, boolean simulate) {
        if (key == null || amount <= 0) return 0;
        int left = amount;
        for (int i = keys.length - 1; i >= 0 && left > 0; i--)
            if (!locked[i] && keys[i] != null && keys[i].equals(key)) {
                int n = Math.min(left, counts[i]);
                if (!simulate) {
                    counts[i] -= n;
                    if (counts[i] <= 0) clear(i);
                }
                left -= n;
            }
        return amount - left;
    }

    /**
     * Sets a slot outright (the menu's slots do this after a click has already moved the items). Never refuses, so a
     * click can't lose items: the caller checks {@link #mayPlace} first. A count of 0 or a null key empties it.
     */
    public void set(int slot, K key, int count) {
        if (!valid(slot) || locked[slot]) return;
        if (key == null || count <= 0) {
            clear(slot);
            return;
        }
        if (keys[slot] == null || !keys[slot].equals(key)) bytes[slot] = Math.max(0, items.bytes(key));
        keys[slot] = key;
        counts[slot] = count;
    }

    /** Whether a player may put {@code key} into this slot by hand (same item, or empty and within the data budget). */
    public boolean mayPlace(int slot, K key) {
        if (!valid(slot) || locked[slot] || key == null) return false;
        if (keys[slot] != null) return keys[slot].equals(key);
        return budgetRefusal(key) == null;
    }

    /** Marks a slot as holding unreadable data of {@code rawBytes} (counts toward the budget); it stays as it is. */
    public void lock(int slot, int count, long rawBytes) {
        if (!valid(slot)) return;
        keys[slot] = null;
        counts[slot] = Math.max(0, count);
        bytes[slot] = Math.max(0, rawBytes);
        locked[slot] = true;
    }

    private void clear(int slot) {
        keys[slot] = null;
        counts[slot] = 0;
        bytes[slot] = 0;
    }

    /** How many a player can pick up at once: never more than the item's normal max stack. */
    public int pickup(int slot, int requested) {
        if (!valid(slot) || locked[slot] || keys[slot] == null) return 0;
        @SuppressWarnings("unchecked") K k = (K) keys[slot];
        return Math.max(0, Math.min(Math.min(requested, counts[slot]), Math.max(1, items.maxStack(k))));
    }

    public int usedSlots() {
        int n = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i] != null || locked[i]) n++;
        return n;
    }

    public long totalItems() {
        long n = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i] != null || locked[i]) n += counts[i];
        return n;
    }

    /** Readable items by key (locked slots left out). */
    @SuppressWarnings("unchecked")
    public Map<K, Long> totals() {
        Map<K, Long> m = new LinkedHashMap<>();
        for (int i = 0; i < keys.length; i++) if (keys[i] != null) m.merge((K) keys[i], (long) counts[i], Long::sum);
        return m;
    }

    public Snapshot snapshot() {
        return new Snapshot(keys.clone(), counts.clone(), bytes.clone(), locked.clone());
    }

    public void restore(Snapshot s) {
        keys = s.keys().clone();
        counts = s.counts().clone();
        bytes = s.bytes().clone();
        locked = s.locked().clone();
    }
}
