package dev.restjack.draconicascension.vault;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.UUID;

/**
 * The one live inventory of a channel (job 19): every vault, menu and pipe on the channel goes through this object and
 * its one journal, so a pipe that takes from vault A and puts into vault B of the same channel, then rolls back, restores
 * one shared state. Changes off the server thread are refused (return 0), in case a mod runs levels on other threads.
 */
public final class VaultStorage extends SnapshotJournal<VaultModel.Snapshot> implements ResourceHandler<ItemResource> {
    public final UUID id;
    private final VaultItems items;
    private final MinecraftServer server;
    /** Bumped when the slots change (resize) or the channel goes away: open menus see it and close. */
    private int generation;
    private boolean dead;

    VaultStorage(UUID id, VaultItems items, MinecraftServer server) {
        this.id = id;
        this.items = items;
        this.server = server;
    }

    VaultModel<ItemResource> model() {
        return items.model;
    }

    public int generation() {
        return generation;
    }

    public boolean dead() {
        return dead;
    }

    void kill() {
        dead = true;
        generation++;
    }

    /** New slots (never fewer) and multiplier. Open menus close, so their slot lists rebuild. */
    void resize(int slots, int multiplier, long channelBytes, long itemBytes) {
        boolean grew = items.model.grow(slots);
        boolean multChanged = items.model.multiplier() != multiplier;
        items.model.setLimits(multiplier, channelBytes, itemBytes);
        if (grew || multChanged) {
            generation++;
            items.changed();
        }
    }

    private boolean mayChange() {
        return !dead && server.isSameThread();
    }

    // ------------------------------------------------------------------ ResourceHandler

    @Override
    public int size() {
        return items.model.size();
    }

    @Override
    public ItemResource getResource(int index) {
        ItemResource r = items.model.key(index);
        return r == null ? ItemResource.EMPTY : r;
    }

    @Override
    public long getAmountAsLong(int index) {
        return items.model.key(index) == null ? 0 : items.model.count(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        if (resource.isEmpty()) return items.model.isLocked(index) ? 0 : 64L * items.model.multiplier();
        return items.model.capacity(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return !resource.isEmpty() && items.model.mayPlace(index, resource);
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !mayChange()) return 0;
        int n = items.model.insert(index, resource, amount, true);
        if (n <= 0) return 0;
        updateSnapshots(tx);
        return items.model.insert(index, resource, n, false);
    }

    @Override
    public int insert(ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !mayChange()) return 0;
        if (items.model.insert(resource, amount, true) <= 0) return 0;
        updateSnapshots(tx);
        return items.model.insert(resource, amount, false);
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !mayChange()) return 0;
        int n = items.model.extract(index, resource, amount, true);
        if (n <= 0) return 0;
        updateSnapshots(tx);
        return items.model.extract(index, resource, n, false);
    }

    @Override
    public int extract(ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !mayChange()) return 0;
        if (items.model.extract(resource, amount, true) <= 0) return 0;
        updateSnapshots(tx);
        return items.model.extract(resource, amount, false);
    }

    @Override
    protected VaultModel.Snapshot createSnapshot() {
        return items.model.snapshot();
    }

    @Override
    protected void revertToSnapshot(VaultModel.Snapshot snapshot) {
        items.model.restore(snapshot);
    }

    @Override
    protected void onRootCommit(VaultModel.Snapshot original) {
        changed();
    }

    // ------------------------------------------------------------------ menu slots

    /** The slot as a fresh stack (a copy: changing it changes nothing). */
    ItemStack stack(int index) {
        ItemResource r = items.model.key(index);
        return r == null ? ItemStack.EMPTY : r.toStack(items.model.count(index));
    }

    /**
     * Sets a slot from a menu click (vanilla's slot code has already moved the items). Refused while a transaction on
     * this channel is open or off the server thread; the click is then undone by the menu's next sync.
     */
    boolean setDirect(int index, ItemStack stack) {
        if (!mayChange() || isInTransaction() || items.model.isLocked(index)) return false;
        if (stack.isEmpty()) items.model.set(index, null, 0);
        else items.model.set(index, ItemResource.of(stack), stack.getCount());
        changed();
        return true;
    }

    void changed() {
        items.changed();
        VaultNetwork.changed(id);
    }

    public int usedSlots() {
        return items.model.usedSlots();
    }

    public long totalItems() {
        return items.model.totalItems();
    }

    public int multiplier() {
        return items.model.multiplier();
    }
}
