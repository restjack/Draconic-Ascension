package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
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
 * <li>Slot memory (run 2b): a slot can remember an item. It then takes only that item, stays reserved while empty,
 * and inserts route that item to it before any plain empty slot. A remembered item pays into the data budget too
 * (run 2d, audit finding 4): it is sent to every viewer, like the items.</li>
 * <li>A menu click replaces a slot through {@link #put}, which applies the same capacity, memory and budget rules as
 * an insert and says how much it took (run 2d, audit finding 2). {@link #set} is only for loading a saved file.</li>
 * <li>Pinned slots (run 2b's no-sort marks, run 2f): {@link #sort} leaves them alone (it also leaves memory and locked
 * slots alone), and pipes never take from them ({@link #extract(Object, int, boolean, boolean)}).</li>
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
    /** Slot memory: the item a slot is kept for, or null. Not items: snapshots leave it out. */
    private Object[] memory;
    /** What each slot's memory costs in the data budget. */
    private long[] memoryBytes;
    private boolean[] pinned;
    private int multiplier;
    private long channelLimit, itemLimit;

    public VaultModel(Items<K> items, int size, int multiplier, long channelLimit, long itemLimit) {
        this.items = Objects.requireNonNull(items);
        int n = Math.max(0, size);
        keys = new Object[n];
        counts = new int[n];
        bytes = new long[n];
        locked = new boolean[n];
        memory = new Object[n];
        memoryBytes = new long[n];
        pinned = new boolean[n];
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
        memory = Arrays.copyOf(memory, n);
        memoryBytes = Arrays.copyOf(memoryBytes, n);
        pinned = Arrays.copyOf(pinned, n);
        return true;
    }

    /**
     * Where a saved entry for slot {@code slot} goes when a file is loaded, growing the model to fit; -1 for a bad entry
     * (run 2d, audit finding 9): an index outside 0 to {@link VaultLogic#MAX_SLOTS}, or a second entry for a slot when
     * no slot is left at the end for it. A second entry for a slot goes to a new slot at the end.
     */
    public int loadTarget(int slot) {
        if (!VaultLogic.savedSlotOk(slot)) return -1;
        if (slot >= keys.length) grow(slot + 1);
        if (isEmpty(slot)) return slot;
        int end = keys.length;
        if (!VaultLogic.savedSlotOk(end)) return -1;
        grow(end + 1);
        return end;
    }

    // ------------------------------------------------------------------ slot memory and pins

    /** The item this slot is kept for, or null. */
    @SuppressWarnings("unchecked")
    public K memory(int slot) {
        return valid(slot) ? (K) memory[slot] : null;
    }

    /**
     * Keeps a slot for {@code key} (null forgets). Refused (false) when the slot holds another item or is locked, or the
     * item is over the data limits ({@link #memoryRefusal}).
     */
    public boolean setMemory(int slot, K key) {
        if (memoryRefusal(slot, key) != null) return false;
        memory[slot] = key;
        memoryBytes[slot] = key == null ? 0 : Math.max(0, items.bytes(key));
        return true;
    }

    /**
     * Why {@link #setMemory} would refuse: null when it is fine, "busy" (a locked slot, or one holding another item),
     * "item_too_big" or "channel_full_data".
     */
    public String memoryRefusal(int slot, K key) {
        if (!valid(slot) || locked[slot]) return "busy";
        if (key == null) return null;
        if (keys[slot] != null && !keys[slot].equals(key)) return "busy";
        return budgetRefusal(key, memoryBytes[slot]);
    }

    public boolean pinned(int slot) {
        return valid(slot) && pinned[slot];
    }

    public void setPinned(int slot, boolean on) {
        if (valid(slot)) pinned[slot] = on;
    }

    /** May {@code key} go into this slot as far as its memory goes (no memory, or the same item)? */
    private boolean memoryAllows(int slot, Object key) {
        return memory[slot] == null || memory[slot].equals(key);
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

    /**
     * Run 2g, the no-loss check for stack cards: the first slot whose count is over what it would hold with
     * {@code newMultiplier} stacks a slot, or -1 when none is. Locked slots are left out (their item is unknown).
     */
    @SuppressWarnings("unchecked")
    public int overCapacity(int newMultiplier) {
        int m = Math.max(1, newMultiplier);
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] == null || locked[i]) continue;
            int ms = items.maxStack((K) keys[i]);
            long cap = ms <= 1 ? 1 : Math.min((long) ms * m, Integer.MAX_VALUE / 2);
            if (counts[i] > cap) return i;
        }
        return -1;
    }

    /** Capacity of this slot for {@code key} (0 when locked or holding another item). */
    public int capacity(int slot, K key) {
        if (!valid(slot) || locked[slot] || key == null || !memoryAllows(slot, key)) return 0;
        if (keys[slot] != null && !keys[slot].equals(key)) return 0;
        return capacity(key);
    }

    /** The data budget in use: every slot's item and every slot memory. */
    public long bytesUsed() {
        long b = 0;
        for (long v : bytes) b += v;
        for (long v : memoryBytes) b += v;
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
        return budgetRefusal(key, 0);
    }

    /** As {@link #budgetRefusal(Object)}, when {@code freed} bytes go out of the budget at the same time (a replaced slot). */
    private String budgetRefusal(K key, long freed) {
        long b = Math.max(0, items.bytes(key));
        if (b > itemLimit) return "item_too_big";
        if (bytesUsed() - freed + b > channelLimit) return "channel_full_data";
        return null;
    }

    /** Puts up to {@code amount} of {@code key} into one slot. Returns how many went in. */
    public int insert(int slot, K key, int amount, boolean simulate) {
        if (key == null || amount <= 0 || !valid(slot) || locked[slot] || !memoryAllows(slot, key)) return 0;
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

    /**
     * Puts up to {@code amount} of {@code key} anywhere: slots that hold it first, then empty slots kept for it (slot
     * memory), then plain empty slots in order. Never into a slot kept for another item.
     */
    public int insert(K key, int amount, boolean simulate) {
        return insert(key, amount, simulate, true);
    }

    /**
     * "Fill existing stacks": like {@link #insert(Object, int, boolean)} but only into slots that already hold the item
     * or are kept for it; never starts a plain empty slot.
     */
    public int insertExisting(K key, int amount, boolean simulate) {
        return insert(key, amount, simulate, false);
    }

    private int insert(K key, int amount, boolean simulate, boolean newSlots) {
        if (key == null || amount <= 0) return 0;
        int left = amount;
        for (int i = 0; i < keys.length && left > 0; i++)
            if (!locked[i] && keys[i] != null && keys[i].equals(key)) left -= insert(i, key, left, simulate);
        if (left <= 0) return amount;
        if (simulate) {
            // a simulated insert can't fill the same empty slot twice: count the room of each empty slot once
            if (budgetRefusal(key) != null) return amount - left;
            long free = 0;
            for (int i = 0; i < keys.length; i++)
                if (keys[i] == null && !locked[i] && (key.equals(memory[i]) || newSlots && memory[i] == null)) free += capacity(key);
            return amount - left + (int) Math.min(left, free);
        }
        for (int pass = 0; pass < (newSlots ? 2 : 1) && left > 0; pass++)
            for (int i = 0; i < keys.length && left > 0; i++)
                if (!locked[i] && keys[i] == null && (pass == 0 ? key.equals(memory[i]) : memory[i] == null)) {
                    int n = insert(i, key, left, false);
                    if (n == 0) return amount - left; // over the data budget: no other empty slot fits either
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
        return extract(key, amount, simulate, false);
    }

    /**
     * As {@link #extract(Object, int, boolean)}; {@code skipPinned}: pinned slots give nothing (run 2f: pipes never pull
     * from a pinned slot, a player's hand still may).
     */
    public int extract(K key, int amount, boolean simulate, boolean skipPinned) {
        if (key == null || amount <= 0) return 0;
        int left = amount;
        for (int i = keys.length - 1; i >= 0 && left > 0; i--)
            if (!locked[i] && !(skipPinned && pinned[i]) && keys[i] != null && keys[i].equals(key)) {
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
     * A menu click's new contents for a slot (run 2d, audit finding 2): the slot becomes {@code count} x {@code key}
     * (null or 0 empties it) as far as the rules allow, and the caller gives back the rest. The slot's old contents are
     * replaced: the click has already moved them.
     * <ul>
     * <li>The same item as now: up to the capacity (or the count it already has, when that is more after a config
     * change).</li>
     * <li>Another item, or an empty slot: only if slot memory allows it and it fits the data budget (the old item's bytes
     * are freed first), then up to the capacity. Refused: the slot is left empty and nothing is taken.</li>
     * </ul>
     * Returns how many it took, or -1 when the slot can't change at all (no such slot, or locked): then nothing changed.
     */
    public int put(int slot, K key, int count) {
        if (!valid(slot) || locked[slot]) return -1;
        if (key == null || count <= 0) {
            clear(slot);
            return 0;
        }
        if (key.equals(keys[slot])) {
            int n = Math.min(count, Math.max(capacity(key), counts[slot]));
            counts[slot] = n;
            return n;
        }
        if (!memoryAllows(slot, key) || budgetRefusal(key, bytes[slot]) != null) {
            clear(slot);
            return 0;
        }
        int n = Math.min(count, capacity(key));
        keys[slot] = key;
        counts[slot] = n;
        bytes[slot] = Math.max(0, items.bytes(key));
        return n;
    }

    /**
     * Sets a slot outright, with no rules: only for loading a saved channel (and the client's copy, which mirrors the
     * server). A count of 0 or a null key empties it. Clicks go through {@link #put}.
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
        if (!valid(slot) || locked[slot] || key == null || !memoryAllows(slot, key)) return false;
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

    /**
     * Sorts the channel in one go: every item in the sortable slots (not locked, not kept by slot memory, not pinned) is gathered by kind, merged and laid out again in {@code order}, filling those same slots from the first.
     * Each kind ends up in as few slots as it can (a slot holds its capacity, or more when it already held more after a
     * config change), so it always fits. Nothing else moves. Returns true when the layout changed.
     */
    @SuppressWarnings("unchecked")
    public boolean sort(Comparator<K> order) {
        List<Integer> slots = new ArrayList<>();
        Map<K, long[]> kinds = new LinkedHashMap<>(); // total, biggest slot
        for (int i = 0; i < keys.length; i++) {
            if (locked[i] || memory[i] != null || pinned[i]) continue;
            slots.add(i);
            if (keys[i] == null) continue;
            long[] t = kinds.computeIfAbsent((K) keys[i], k -> new long[2]);
            t[0] += counts[i];
            t[1] = Math.max(t[1], counts[i]);
        }
        List<K> sorted = new ArrayList<>(kinds.keySet());
        sorted.sort(order);
        List<Object> newKeys = new ArrayList<>();
        List<Integer> newCounts = new ArrayList<>();
        for (K k : sorted) {
            long[] t = kinds.get(k);
            long chunk = Math.max(capacity(k), t[1]);
            for (long left = t[0]; left > 0; left -= chunk) {
                newKeys.add(k);
                newCounts.add((int) Math.min(left, chunk));
            }
        }
        if (newKeys.size() > slots.size()) return false; // cannot happen (each kind needs no more slots than before)
        boolean changed = false;
        for (int j = 0; j < slots.size(); j++) {
            int i = slots.get(j);
            Object k = j < newKeys.size() ? newKeys.get(j) : null;
            int c = j < newKeys.size() ? newCounts.get(j) : 0;
            if (!java.util.Objects.equals(keys[i], k) || counts[i] != c) changed = true;
            keys[i] = k;
            counts[i] = c;
            bytes[i] = k == null ? 0 : Math.max(0, items.bytes((K) k));
        }
        return changed;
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
