package dev.restjack.draconicascension.vault;

import java.util.Objects;

/**
 * The vault screen's bulk moves between the player and the channel (run 2f), with no Minecraft types so they can be
 * unit-tested: Deposit, Fill existing, Restock, Ctrl+Shift-click (every stack of one item, either way) and the scroll
 * wheel's one item. Player slots are numbered as the inventory: 0-8 the hotbar, 9-35 the main 3x9. Locked slots (each
 * player's own, Alt-click, {@link VaultClientConfig}) are a bit mask over those 36: Deposit, Fill and Ctrl+Shift-click
 * leave them alone. Every move goes through the channel's own rules ({@link Store}), so nothing is made or lost.
 */
public final class VaultInventoryOps {
    private VaultInventoryOps() {}

    public static final int HOTBAR = 9, SLOTS = 36;

    /** The player's 36 inventory slots. */
    public interface Player<K> {
        K key(int slot);

        int count(int slot);

        /** The item's normal max stack (also the slot's limit). */
        int maxStack(K key);

        /** Sets a slot (null or 0 empties it). */
        void set(int slot, K key, int count);
    }

    /** The channel. Each call is one whole change (the server wraps it in its own transaction). */
    public interface Store<K> {
        /** Puts in up to {@code amount}; {@code existingOnly}: only slots that hold the item or are kept for it. Returns how many went in. */
        int insert(K key, int amount, boolean existingOnly);

        /** Takes out up to {@code amount} (pins don't matter: this is a player's own move). Returns how many came out. */
        int extract(K key, int amount);
    }

    public static boolean locked(long mask, int slot) {
        return slot >= 0 && slot < 64 && (mask >>> slot & 1L) != 0;
    }

    public static long lock(long mask, int slot, boolean on) {
        if (slot < 0 || slot >= SLOTS) return mask;
        return on ? mask | 1L << slot : mask & ~(1L << slot);
    }

    /** Moves one player slot into the store, as far as it takes. Returns how many moved. */
    private static <K> int push(Player<K> p, Store<K> s, int slot, boolean existingOnly) {
        K k = p.key(slot);
        int c = p.count(slot);
        if (k == null || c <= 0) return 0;
        int n = s.insert(k, c, existingOnly);
        if (n > 0) p.set(slot, c - n > 0 ? k : null, c - n);
        return n;
    }

    /** Deposit: the 27 main inventory slots go in (hotbar and locked slots stay). */
    public static <K> long deposit(Player<K> p, Store<K> s, long lockedMask) {
        long moved = 0;
        for (int i = HOTBAR; i < SLOTS; i++) if (!locked(lockedMask, i)) moved += push(p, s, i, false);
        return moved;
    }

    /** Fill existing: like Deposit, but only into slots that already hold the item (or are kept for it). */
    public static <K> long fillExisting(Player<K> p, Store<K> s, long lockedMask) {
        long moved = 0;
        for (int i = HOTBAR; i < SLOTS; i++) if (!locked(lockedMask, i)) moved += push(p, s, i, true);
        return moved;
    }

    /** Restock: every hotbar stack is topped up to a full stack from the channel. Empty hotbar slots stay empty. */
    public static <K> long restock(Player<K> p, Store<K> s) {
        long moved = 0;
        for (int i = 0; i < HOTBAR; i++) {
            K k = p.key(i);
            int c = p.count(i);
            if (k == null || c <= 0) continue;
            int want = p.maxStack(k) - c;
            if (want <= 0) continue;
            int n = s.extract(k, want);
            if (n > 0) {
                p.set(i, k, c + n);
                moved += n;
            }
        }
        return moved;
    }

    /** Ctrl+Shift-click on a player slot: every unlocked stack of that item (hotbar too) goes in, as far as it takes. */
    public static <K> long moveAllIn(Player<K> p, Store<K> s, K key, long lockedMask) {
        if (key == null) return 0;
        long moved = 0;
        for (int i = 0; i < SLOTS; i++)
            if (!locked(lockedMask, i) && Objects.equals(p.key(i), key)) {
                int n = push(p, s, i, false);
                moved += n;
                if (p.key(i) != null) break; // the channel is full for it
            }
        return moved;
    }

    /** How many of {@code key} the player's slots can take: room in stacks of it, then empty slots (main first). */
    public static <K> int room(Player<K> p, K key) {
        long room = 0;
        int max = Math.max(1, p.maxStack(key));
        for (int i = 0; i < SLOTS; i++) {
            K k = p.key(i);
            if (k == null) room += max;
            else if (k.equals(key)) room += Math.max(0, max - p.count(i));
        }
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /**
     * Puts {@code amount} of {@code key} into the player's slots: stacks of it first, then empty slots, main inventory
     * before the hotbar (as a shift-click does). Returns how many it could not place (0 when {@code amount <= room}).
     */
    public static <K> int give(Player<K> p, K key, int amount) {
        int left = amount, max = Math.max(1, p.maxStack(key));
        int[] order = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) order[i] = i < SLOTS - HOTBAR ? i + HOTBAR : i - (SLOTS - HOTBAR);
        for (int i : order) {
            if (left <= 0) break;
            if (key.equals(p.key(i))) {
                int n = Math.min(left, max - p.count(i));
                if (n > 0) {
                    p.set(i, key, p.count(i) + n);
                    left -= n;
                }
            }
        }
        for (int i : order) {
            if (left <= 0) break;
            if (p.key(i) == null) {
                int n = Math.min(left, max);
                p.set(i, key, n);
                left -= n;
            }
        }
        return left;
    }

    /** Ctrl+Shift-click on a vault slot: as much of that item as the player's inventory takes comes out. */
    public static <K> long moveAllOut(Player<K> p, Store<K> s, K key) {
        if (key == null) return 0;
        int room = room(p, key);
        if (room <= 0) return 0;
        int n = s.extract(key, room);
        if (n <= 0) return 0;
        int rest = give(p, key, n);
        if (rest > 0) s.insert(key, rest, false); // cannot happen (room was counted); never lose it
        return n - rest;
    }

    /** Scroll wheel up over a player slot: one item of it goes in (locked slots too: the player asked for that one). */
    public static <K> int oneIn(Player<K> p, Store<K> s, int slot) {
        K k = p.key(slot);
        int c = p.count(slot);
        if (k == null || c <= 0) return 0;
        int n = s.insert(k, 1, false);
        if (n > 0) p.set(slot, c > 1 ? k : null, c - 1);
        return n;
    }

    /** Scroll wheel down over a player slot holding an item: one more of it comes out of the channel. */
    public static <K> int oneOut(Player<K> p, Store<K> s, int slot) {
        K k = p.key(slot);
        int c = p.count(slot);
        if (k == null || c >= p.maxStack(k)) return 0;
        int n = s.extract(k, 1);
        if (n > 0) p.set(slot, k, c + 1);
        return n;
    }
}
