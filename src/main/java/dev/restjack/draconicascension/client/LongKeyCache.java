package dev.restjack.draconicascension.client;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * #596: a small kept-value table with {@code long} keys (no boxing), for meshes a renderer makes once per key and then
 * reuses every frame (the Compact Core's rings, one per look, ring and exact radius). It holds at most
 * {@link #capacity()} values. When it is full, a new value pushes out the ones not asked for in the last
 * {@code staleAfter} ticks (each one handed to {@code onDrop}, so its owner can free it); if none is that old the new
 * value is not kept and {@link #put} says so, and the caller draws the old way this frame. {@link #get} and a
 * {@link #put} into a table with room allocate nothing. Plain Java; one thread (the render thread).
 */
public final class LongKeyCache<V> {
    private final int capacity, mask;
    private final long staleAfter;
    private final Consumer<? super V> onDrop;
    private long[] keys, used;
    private Object[] values;
    /** The other set of arrays, swapped in while dropping stale values (so a drop makes no new arrays either). */
    private long[] keys2, used2;
    private Object[] values2;
    private int size;
    /** The tick at which the table was last found full with nothing stale (no second sweep that tick). */
    private long fullAt = Long.MIN_VALUE;

    public LongKeyCache(int capacity, long staleAfter, Consumer<? super V> onDrop) {
        if (capacity < 1) throw new IllegalArgumentException("capacity " + capacity);
        this.capacity = capacity;
        this.staleAfter = staleAfter;
        this.onDrop = onDrop;
        int slots = Integer.highestOneBit(capacity * 2 - 1) << 1; // a power of two, at least twice the capacity
        mask = slots - 1;
        keys = new long[slots];
        used = new long[slots];
        values = new Object[slots];
        keys2 = new long[slots];
        used2 = new long[slots];
        values2 = new Object[slots];
    }

    public int capacity() {
        return capacity;
    }

    public int size() {
        return size;
    }

    /** The value kept for {@code key}, marked as used at {@code now}; null when none is kept. */
    @SuppressWarnings("unchecked")
    public V get(long key, long now) {
        for (int i = slot(key); values[i] != null; i = i + 1 & mask) {
            if (keys[i] == key) {
                used[i] = now;
                return (V) values[i];
            }
        }
        return null;
    }

    /**
     * Keeps {@code value} for {@code key} (replacing any kept one, which is not handed to {@code onDrop}: the caller
     * holds both). Returns false when the table is full and nothing in it is stale: then nothing changed.
     */
    public boolean put(long key, V value, long now) {
        if (value == null) throw new IllegalArgumentException("null value");
        int i = find(key);
        if (values[i] != null) {
            values[i] = value;
            used[i] = now;
            return true;
        }
        if (size >= capacity) {
            if (!room(now)) return false;
            i = find(key);
        }
        keys[i] = key;
        values[i] = value;
        used[i] = now;
        size++;
        return true;
    }

    /**
     * Whether a new key can be kept at {@code now}: true with room, else after dropping the stale values (at most one
     * sweep a tick when there is still none). Ask before making a value that {@link #put} might refuse.
     */
    public boolean room(long now) {
        if (size < capacity) return true;
        if (fullAt == now) return false;
        dropStale(now);
        if (size < capacity) return true;
        fullAt = now;
        return false;
    }

    /** Drops everything (each value to {@code onDrop}). */
    @SuppressWarnings("unchecked")
    public void clear() {
        for (int i = 0; i < values.length; i++) {
            if (values[i] != null && onDrop != null) onDrop.accept((V) values[i]);
            values[i] = null;
        }
        size = 0;
    }

    /** The slot holding {@code key}, or the empty slot where it would go. */
    private int find(long key) {
        int i = slot(key);
        while (values[i] != null && keys[i] != key) i = i + 1 & mask;
        return i;
    }

    private int slot(long key) {
        long h = key * 0x9E3779B97F4A7C15L; // Fibonacci hashing: the radius bits sit high in the key, so spread them
        return (int) (h ^ h >>> 32) & mask;
    }

    /** Moves the values used in the last {@code staleAfter} ticks into the other arrays; the rest go to {@code onDrop}. */
    @SuppressWarnings("unchecked")
    private void dropStale(long now) {
        long[] k = keys2, u = used2;
        Object[] v = values2;
        Arrays.fill(v, null);
        int kept = 0;
        for (int i = 0; i < values.length; i++) {
            Object val = values[i];
            if (val == null) continue;
            values[i] = null;
            if (now - used[i] > staleAfter) {
                if (onDrop != null) onDrop.accept((V) val);
                continue;
            }
            int j = slot(keys[i]);
            while (v[j] != null) j = j + 1 & mask;
            k[j] = keys[i];
            u[j] = used[i];
            v[j] = val;
            kept++;
        }
        keys2 = keys;
        used2 = used;
        values2 = values;
        keys = k;
        used = u;
        values = v;
        size = kept;
    }
}
