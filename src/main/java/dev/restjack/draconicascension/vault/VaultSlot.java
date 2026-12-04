package dev.restjack.draconicascension.vault;

import codechicken.lib.inventory.container.modular.ModularSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;

/**
 * One channel slot in the vault screen (job 19). Brandon's Core screens need a {@link ModularSlot}, which is built on
 * the deprecated IItemHandler; this is the one place that bridge is used (with an empty dummy handler), so it can be
 * swapped in one file later. Everything real goes to a {@link Backing}: the channel's {@link VaultStorage} on the
 * server, a local copy on the client.
 * <p>
 * Works like NeoForge's StackCopySlot: {@link #getItem()} hands out a copy, and {@link #setChanged()} writes back a copy
 * that vanilla's click code changed in place. A pick-up is clamped to the item's normal max stack (Clash 5): a slot of
 * 512 never puts 512 on the cursor.
 */
public class VaultSlot extends ModularSlot {
    /** Where the slot's items really are. */
    public interface Backing {
        ItemStack get(int index);

        /** Sets the slot; false when refused (nothing changed). */
        boolean set(int index, ItemStack stack);

        int capacity(int index, ItemStack stack);

        boolean mayPlace(int index, ItemStack stack);

        boolean locked(int index);
    }

    @SuppressWarnings("removal")
    private static final net.neoforged.neoforge.items.IItemHandler DUMMY = net.neoforged.neoforge.items.IItemHandler.of(EmptyResourceHandler.instance());

    private final Backing backing;
    public final int channelSlot;
    private ItemStack cached;

    public VaultSlot(Backing backing, int channelSlot) {
        super(DUMMY, 0);
        this.backing = backing;
        this.channelSlot = channelSlot;
    }

    @Override
    public ItemStack getItem() {
        return cached = backing.get(channelSlot);
    }

    @Override
    public boolean hasItem() {
        return !backing.get(channelSlot).isEmpty();
    }

    @Override
    public void set(ItemStack stack) {
        backing.set(channelSlot, stack);
        cached = stack;
    }

    @Override
    public void initialize(ItemStack stack) {
        set(stack);
    }

    @Override
    public void setChanged() {
        if (cached != null && !ItemStack.matches(cached, backing.get(channelSlot))) {
            ItemStack c = cached;
            backing.set(channelSlot, c);
        }
    }

    @Override
    public ItemStack remove(int amount) {
        cached = null;
        return take(amount);
    }

    /** Takes up to {@code amount}, never more than the item's max stack. Returns what really came out. */
    public ItemStack take(int amount) {
        ItemStack cur = backing.get(channelSlot);
        if (cur.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        int n = Math.min(Math.min(amount, cur.getCount()), Math.max(1, cur.getMaxStackSize()));
        if (!backing.set(channelSlot, cur.copyWithCount(cur.getCount() - n))) return ItemStack.EMPTY;
        cached = null;
        return cur.copyWithCount(n);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return !stack.isEmpty() && isActive() && backing.mayPlace(channelSlot, stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return !backing.locked(channelSlot) && !backing.get(channelSlot).isEmpty();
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
