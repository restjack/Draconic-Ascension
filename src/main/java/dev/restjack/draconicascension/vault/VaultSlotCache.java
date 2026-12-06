package dev.restjack.draconicascension.vault;

import java.util.Objects;

/**
 * What one vault slot hands to a menu (job 19, run 2d, audit findings 1 and 3). Generic over the item key and the stack
 * type (ItemResource and ItemStack in game, small test classes in the unit tests), so the rules can be tested without
 * Minecraft.
 * <p>
 * Vanilla's click code (AbstractContainerMenu.doClick) treats {@code slot.getItem()} as the slot's own stack: it reads
 * it several times in one click (the click itself, the tutorial hook, {@code BundleItem}'s {@code allowModification}),
 * lets items change it in place (a bundle's {@code overrideOtherStackedOnMe}, NeoForge's ItemStackedOnOtherEvent,
 * {@code setSelectedBundleItemIndex}), and only then calls {@code setChanged()}. A vault slot's items really live in the
 * channel's storage, so this class keeps a vanilla-like stack for the menu:
 * <ul>
 * <li>{@link #get()} hands out one stack and keeps a pristine snapshot of it. It hands out the same instance for as
 * long as the storage still holds what the snapshot holds (same key and count), so every read in one click sees the
 * same object, and an unchanged slot costs no new stack per tick (finding 3).</li>
 * <li>{@link #flush()} (the slot's {@code setChanged()}) writes an in-place change back: only when the stack differs
 * from the snapshot and the storage still holds the snapshot. The write goes through the storage's rules (capacity,
 * slot memory, data budget), and what it refuses comes back to the caller to give to the player. When the storage
 * changed in between (another path took or put items), the stale stack is dropped instead: writing it would undo that
 * change.</li>
 * <li>{@link #set}, {@link #take} and {@link #add} change the storage directly and drop the handed-out stack, so the
 * next {@link #get()} builds a fresh one.</li>
 * </ul>
 * Not thread-safe: the game uses it on the server thread (and the client's own thread for its copy).
 */
public final class VaultSlotCache<K, S> {
    /** What the cache needs to know about the stack type. */
    public interface Stacks<K, S> {
        /** The empty stack (shared; never changed). */
        S empty();

        /** A new stack of {@code count} x {@code key}. */
        S make(K key, int count);

        S copy(S stack);

        /** Same item, components and count (vanilla's {@code ItemStack.matches}). */
        boolean matches(S a, S b);

        /** The stack's key, or null when it is empty. */
        K key(S stack);

        int count(S stack);

        /** The item's normal max stack (1 for tools): one pick-up never takes more. */
        int maxStack(K key);
    }

    /** The slot in the channel's storage. */
    public interface Store<K> {
        /** The slot's item, or null when it is empty (or locked). */
        K key();

        int count();

        /**
         * Replaces the slot with {@code count} x {@code key} (null or 0 empties it) under the storage's rules. Returns how
         * many it took, or -1 when it can't change now (nothing changed).
         */
        int put(K key, int count);
    }

    private final Stacks<K, S> stacks;
    private final Store<K> store;
    /** The stack handed to the menu, and a pristine copy of it; null when none is handed out. */
    private S handed, snapshot;
    /** What the storage held when {@link #handed} was made. */
    private K snapKey;
    private int snapCount;

    public VaultSlotCache(Stacks<K, S> stacks, Store<K> store) {
        this.stacks = Objects.requireNonNull(stacks);
        this.store = Objects.requireNonNull(store);
    }

    private K storeKey() {
        return store.key();
    }

    private int storeCount() {
        return store.key() == null ? 0 : store.count();
    }

    /** Does the storage still hold what the handed-out stack was made from? */
    private boolean storeUnchanged() {
        K k = storeKey();
        return same(k, snapKey) && (k == null ? 0 : store.count()) == snapCount;
    }

    private static boolean same(Object a, Object b) {
        return a == b || a != null && a.equals(b);
    }

    /** The slot's stack for the menu: the same instance while the storage holds what it was made from. */
    public S get() {
        if (handed != null && storeUnchanged()) return handed;
        K k = storeKey();
        int c = storeCount();
        snapKey = k;
        snapCount = c;
        handed = k == null || c <= 0 ? stacks.empty() : stacks.make(k, c);
        snapshot = k == null || c <= 0 ? handed : stacks.copy(handed);
        return handed;
    }

    /** Is anything in the slot (no stack is built)? */
    public boolean hasItem() {
        return storeKey() != null && storeCount() > 0;
    }

    /** Is a handed-out stack changed in place and not written back yet? */
    public boolean pending() {
        return handed != null && !stacks.matches(handed, snapshot);
    }

    /**
     * Writes an in-place change of the handed-out stack back (the slot's {@code setChanged()}). Returns what the storage
     * refused, for the caller to give back to the player; the empty stack when nothing was refused or nothing changed.
     */
    public S flush() {
        S h = handed;
        if (h == null || stacks.matches(h, snapshot)) return stacks.empty();
        if (!storeUnchanged()) {
            // another path changed the slot since this stack was handed out: writing it would undo that change
            handed = null;
            return stacks.empty();
        }
        K k = stacks.key(h);
        int c = k == null ? 0 : stacks.count(h);
        int took = store.put(k, c);
        if (took < 0) return stacks.empty(); // can't change now: keep it pending, the next flush tries again
        if (k != null && took < c) {
            handed = null;
            return stacks.make(k, c - took);
        }
        // all of it went in: the same instance stays handed out, as a vanilla container's stack would
        snapKey = storeKey();
        snapCount = storeCount();
        snapshot = snapKey == null ? stacks.empty() : stacks.copy(h);
        if (snapKey == null) handed = null;
        return stacks.empty();
    }

    /**
     * The slot becomes {@code stack} (the slot's {@code set}). The caller has already moved the old contents, so they
     * are replaced. Returns what the storage refused (all of it when it can't change now), for the caller to give back.
     * The caller keeps {@code stack}: it is never handed out by this slot.
     */
    public S set(S stack) {
        handed = null;
        K k = stack == null ? null : stacks.key(stack);
        int c = k == null ? 0 : stacks.count(stack);
        int took = store.put(k, c);
        if (k == null) return stacks.empty();
        if (took < 0) return stacks.make(k, c);
        return took >= c ? stacks.empty() : stacks.make(k, c - took);
    }

    /** Takes up to {@code amount}, never more than the item's normal max stack. Returns what really came out. */
    public S take(int amount) {
        K k = storeKey();
        int c = storeCount();
        if (k == null || c <= 0 || amount <= 0) return stacks.empty();
        int n = Math.min(Math.min(amount, c), Math.max(1, stacks.maxStack(k)));
        int took = store.put(n >= c ? null : k, c - n);
        if (took < 0) return stacks.empty();
        handed = null;
        return stacks.make(k, n);
    }

    /**
     * A shift-click out of the slot (run 2d, audit finding 5): at most one normal stack, and only as many as
     * {@code room} says the player's inventory takes; those go to {@code deliver}. Always returns the empty stack:
     * vanilla's QUICK_MOVE repeats while the returned stack is still the slot's item, which would empty a whole x16
     * slot in one click.
     */
    public S quickMoveOut(java.util.function.ToIntFunction<S> room, java.util.function.Consumer<S> deliver) {
        K k = storeKey();
        int c = storeCount();
        if (k == null || c <= 0) return stacks.empty();
        int n = Math.min(c, Math.max(1, stacks.maxStack(k)));
        int fits = Math.min(n, room.applyAsInt(stacks.make(k, n)));
        if (fits <= 0) return stacks.empty();
        S took = take(fits);
        if (stacks.key(took) != null) deliver.accept(took);
        return stacks.empty();
    }

    /**
     * Adds {@code amount} of {@code key} to the slot (empty, or already holding it) under the storage's rules. Returns how
     * many went in; nothing changes when the slot holds another item.
     */
    public int add(K key, int amount) {
        if (key == null || amount <= 0) return 0;
        K k = storeKey();
        int c = storeCount();
        if (k != null && !k.equals(key)) return 0;
        int took = store.put(key, c + amount);
        if (took < 0) return 0;
        handed = null;
        if (k == null && took == 0) return 0;
        return Math.max(0, took - c);
    }
}
