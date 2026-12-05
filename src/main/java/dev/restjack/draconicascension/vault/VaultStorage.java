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
    /** Bumped when slot memory or a pin changes: open menus send the new settings. */
    private int slotSettings;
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

    /** Pipes (run 2f): as {@link #extract(ItemResource, int, TransactionContext)}, but pinned slots give nothing. */
    int extractUnpinned(ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !mayChange()) return 0;
        if (items.model.extract(resource, amount, true, true) <= 0) return 0;
        updateSnapshots(tx);
        return items.model.extract(resource, amount, false, true);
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

    /** The slot's item for a menu slot, or null when empty or locked. */
    ItemResource key(int index) {
        return items.model.key(index);
    }

    int count(int index) {
        return items.model.count(index);
    }

    /** May a menu click change the channel now (server thread, no transaction open on it, not gone)? */
    boolean mayClick() {
        return mayChange() && !isInTransaction();
    }

    /**
     * A menu slot's new contents (run 2d, audit finding 2): through {@link VaultModel#put}, so capacity, slot memory and
     * the data budget apply as for any insert. Returns how many it took (the menu gives the rest back), or -1 when it
     * can't change now: a transaction on this channel is open, off the server thread, a locked slot, or the channel is
     * gone. Menus refuse clicks in those cases ({@link #mayClick}), so a click never meets a -1.
     */
    int putDirect(int index, ItemResource key, int count) {
        if (!mayClick()) return -1;
        int took = items.model.put(index, key == null || key.isEmpty() ? null : key, count);
        if (took >= 0) changed();
        return took;
    }

    // ------------------------------------------------------------------ run 2b: sort, fill existing, slot settings

    /**
     * "Fill existing stacks": puts {@code amount} only into slots that already hold the item or are kept for it (slot
     * memory). Part of a transaction like any insert.
     */
    int insertExisting(ItemResource resource, int amount, TransactionContext tx) {
        if (resource.isEmpty() || amount <= 0 || !mayChange()) return 0;
        if (items.model.insertExisting(resource, amount, true) <= 0) return 0;
        updateSnapshots(tx);
        return items.model.insertExisting(resource, amount, false);
    }

    /**
     * Sorts the whole channel at once, on the server thread, never while a transaction on it is open (so a pipe's
     * pending change can't be rolled back over a sorted layout). Memory, pinned and locked slots stay put.
     */
    boolean sort(java.util.Comparator<ItemResource> order) {
        if (!mayChange() || isInTransaction()) return false;
        boolean moved = items.model.sort(order);
        if (moved) changed();
        return moved;
    }

    /**
     * Why keeping a slot for {@code key} would be refused (see {@link VaultModel#memoryRefusal}), or null when it is fine.
     */
    String memoryRefusal(int slot, ItemResource key) {
        if (!mayChange() || isInTransaction()) return "busy";
        return items.model.memoryRefusal(slot, key == null || key.isEmpty() ? null : key);
    }

    /**
     * Keeps a slot for an item (null forgets). False when refused: another item is in it, it is locked, or the item is
     * over the data limits (run 2d, audit finding 4: memories are sent to every viewer, so they pay into the budget).
     */
    boolean setMemory(int slot, ItemResource key) {
        if (!mayChange() || isInTransaction()) return false;
        if (!items.model.setMemory(slot, key == null || key.isEmpty() ? null : key)) return false;
        items.memoryChanged(slot);
        slotSettings++;
        return true;
    }

    boolean setPinned(int slot, boolean on) {
        if (!mayChange() || slot < 0 || slot >= size()) return false;
        items.model.setPinned(slot, on);
        items.changed();
        slotSettings++;
        return true;
    }

    public int slotSettings() {
        return slotSettings;
    }

    public ItemResource memory(int slot) {
        return items.model.memory(slot);
    }

    public boolean pinned(int slot) {
        return items.model.pinned(slot);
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
