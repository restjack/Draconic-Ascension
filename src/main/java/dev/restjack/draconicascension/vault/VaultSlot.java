package dev.restjack.draconicascension.vault;

import codechicken.lib.inventory.container.modular.ModularSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * One channel slot in the vault screen (job 19). Brandon's Core screens need a {@link ModularSlot}, which is built on
 * the deprecated IItemHandler; this is the one place that bridge is used (with an empty dummy handler), so it can be
 * swapped in one file later. Everything real goes to a {@link Backing}: the channel's {@link VaultStorage} on the
 * server, a local copy on the client.
 * <p>
 * Run 2d (audit findings 1 to 3): {@link #getItem()} hands out one stack per slot and keeps a pristine snapshot
 * ({@link VaultSlotCache}), so vanilla's click code and items that change the stack in place (a bundle, NeoForge's
 * ItemStackedOnOtherEvent) work on the same object, and {@link #setChanged()} writes their change back through the
 * channel's rules. Whatever the channel refuses, from {@code setChanged} or from a direct {@link #set} by another mod,
 * goes back to the player ({@link #giveBack}). A pick-up is clamped to the item's normal max stack (Clash 5): a slot of
 * 512 never puts 512 on the cursor.
 */
public class VaultSlot extends ModularSlot {
    /** Where the slot's items really are. */
    public interface Backing {
        /** The slot's item, or null when empty (or locked). */
        @Nullable ItemResource key(int index);

        int count(int index);

        /**
         * Replaces the slot with {@code count} x {@code key} (null empties it) under the channel's rules. Returns how
         * many it took, or -1 when it can't change now (nothing changed).
         */
        int put(int index, @Nullable ItemResource key, int count);

        int capacity(int index, ItemStack stack);

        boolean mayPlace(int index, ItemStack stack);

        boolean locked(int index);
    }

    /** ItemStack and ItemResource for the cache. */
    static final VaultSlotCache.Stacks<ItemResource, ItemStack> STACKS = new VaultSlotCache.Stacks<>() {
        @Override public ItemStack empty() { return ItemStack.EMPTY; }
        @Override public ItemStack make(ItemResource key, int count) { return key.toStack(count); }
        @Override public ItemStack copy(ItemStack stack) { return stack.copy(); }
        @Override public boolean matches(ItemStack a, ItemStack b) { return ItemStack.matches(a, b); }
        @Override public @Nullable ItemResource key(ItemStack s) { return s == null || s.isEmpty() ? null : ItemResource.of(s); }
        @Override public int count(ItemStack s) { return s.getCount(); }
        @Override public int maxStack(ItemResource key) { return key.getMaxStackSize(); }
    };

    @SuppressWarnings("removal")
    private static final net.neoforged.neoforge.items.IItemHandler DUMMY = net.neoforged.neoforge.items.IItemHandler.of(EmptyResourceHandler.instance());

    private final Backing backing;
    public final int channelSlot;
    private final VaultSlotCache<ItemResource, ItemStack> cache;
    /** Where refused items go: the player's inventory (or a drop) on the server; nowhere on the client (the server resyncs). */
    private final Consumer<ItemStack> giveBack;

    public VaultSlot(Backing backing, int channelSlot, Consumer<ItemStack> giveBack) {
        super(DUMMY, 0);
        this.backing = backing;
        this.channelSlot = channelSlot;
        this.giveBack = giveBack;
        this.cache = new VaultSlotCache<>(STACKS, new VaultSlotCache.Store<>() {
            @Override public @Nullable ItemResource key() { return backing.key(channelSlot); }
            @Override public int count() { return backing.count(channelSlot); }
            @Override public int put(@Nullable ItemResource key, int count) { return backing.put(channelSlot, key, count); }
        });
    }

    private void giveBack(ItemStack rest) {
        if (!rest.isEmpty()) giveBack.accept(rest);
    }

    @Override
    public ItemStack getItem() {
        return cache.get();
    }

    @Override
    public boolean hasItem() {
        return cache.hasItem();
    }

    @Override
    public void set(ItemStack stack) {
        giveBack(cache.set(stack));
    }

    @Override
    public void initialize(ItemStack stack) {
        set(stack);
    }

    /** Writes an in-place change of the handed-out stack back (a bundle click, an event handler); refused items go back. */
    @Override
    public void setChanged() {
        giveBack(cache.flush());
    }

    /** Is an in-place change waiting for {@link #setChanged()}? */
    public boolean pending() {
        return cache.pending();
    }

    @Override
    public ItemStack remove(int amount) {
        return take(amount);
    }

    /** Takes up to {@code amount}, never more than the item's max stack. Returns what really came out. */
    public ItemStack take(int amount) {
        setChanged(); // a change made in place first, so nothing is overwritten
        return cache.take(amount);
    }

    /** A shift-click out of this slot: see {@link VaultSlotCache#quickMoveOut}. Always returns EMPTY. */
    public ItemStack quickMoveOut(java.util.function.ToIntFunction<ItemStack> room, Consumer<ItemStack> deliver) {
        setChanged();
        return cache.quickMoveOut(room, deliver);
    }

    /** Puts up to {@code amount} of {@code stack}'s item into this slot (empty, or the same item). Returns how many went in. */
    public int add(ItemStack stack, int amount) {
        if (stack.isEmpty()) return 0;
        setChanged();
        return cache.add(ItemResource.of(stack), Math.min(amount, stack.getCount()));
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return !stack.isEmpty() && isActive() && backing.mayPlace(channelSlot, stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return !backing.locked(channelSlot) && cache.hasItem();
    }

    @Override
    public int getMaxStackSize() {
        return backing.capacity(channelSlot, ItemStack.EMPTY);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return backing.capacity(channelSlot, stack);
    }

    public int capacity(ItemStack stack) {
        return backing.capacity(channelSlot, stack);
    }

    public Backing backing() {
        return backing;
    }

    @Override
    public boolean isSameInventory(net.minecraft.world.inventory.Slot other) {
        return other instanceof VaultSlot v && v.backing == backing;
    }
}
