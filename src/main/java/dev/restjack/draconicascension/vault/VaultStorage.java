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

    /**
     * New slots (never fewer) and multiplier. Open menus close when the slots grew, so their slot lists rebuild; a new
     * multiplier (a stack card in or out, run 2g) only reaches them through the screen's state.
     */
    void resize(int slots, int multiplier, long channelBytes, long itemBytes) {
        boolean grew = items.model.grow(slots);
        boolean multChanged = items.model.multiplier() != multiplier;
        items.model.setLimits(multiplier, channelBytes, itemBytes);
        if (grew) generation++;
        if (grew || multChanged) items.changed();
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

    /** Readable items by kind outside pinned slots (what automation may take). */
    java.util.Map<ItemResource, Long> unpinnedTotals() {
        java.util.Map<ItemResource, Long> m = new java.util.LinkedHashMap<>();
        VaultModel<ItemResource> md = items.model;
        for (int i = 0; i < md.size(); i++) {
            ItemResource k = md.key(i);
            if (k != null && !md.pinned(i)) m.merge(k, (long) md.count(i), Long::sum);
        }
        return m;
    }

    // ------------------------------------------------------------------ run 2g: upgrade cards

    /** The card in a socket (EMPTY when free). */
    public ItemStack card(int socket) {
        return socket < 0 || socket >= items.cards.length ? ItemStack.EMPTY : items.cards[socket];
    }

    /** Whether any socket holds a card (or an unreadable one): such a channel is never removed as empty. */
    boolean hasCards() {
        for (int i = 0; i < items.cards.length; i++) if (!items.cards[i].isEmpty() || items.cardLocked(i)) return true;
        return false;
    }

    /** Whether a socket holds a card that could not be loaded. */
    public boolean cardLocked(int socket) {
        return items.cardLocked(socket);
    }

    /** What each socket holds, as card rules see it (null: free, or a card that could not be loaded). */
    VaultCards.Card[] cardKinds() {
        VaultCards.Card[] c = new VaultCards.Card[VaultLogic.MAX_CARDS];
        for (int i = 0; i < c.length; i++) c[i] = VaultCardItem.card(items.cards[i]);
        return c;
    }

    /** A card in a working socket (one of the first {@code sockets}) of this kind, or EMPTY. */
    ItemStack activeCard(VaultCards.Kind kind, int sockets) {
        for (int i = 0; i < Math.min(sockets, items.cards.length); i++) {
            VaultCards.Card c = VaultCardItem.card(items.cards[i]);
            if (c != null && c.kind() == kind) return items.cards[i];
        }
        return ItemStack.EMPTY;
    }

    /** Puts a card into a socket (EMPTY clears it). The caller checked the rules. */
    void setCard(int socket, ItemStack card) {
        if (socket < 0 || socket >= items.cards.length || items.cardLocked(socket)) return;
        items.cards[socket] = card == null ? ItemStack.EMPTY : card.copyWithCount(card.isEmpty() ? 0 : 1);
        cardGeneration++;
        items.changed();
        VaultNetwork.cardsChanged(id);
    }

    /** Bumped when a card goes in, out, or its setup changes: open menus send the cards again. */
    public int cardGeneration() {
        return cardGeneration;
    }

    private int cardGeneration;

    // ------------------------------------------------------------------ run 2g: the Void card's tray and day count

    /** Recently destroyed (not saved) and "Destroyed today". */
    final VaultVoid.Tray<ItemResource> tray = new VaultVoid.Tray<>();
    final VaultVoid.Day day = new VaultVoid.Day();
    /** Destroyed items of transactions still open; they reach the tray when the outermost one commits. */
    private final VoidLog voidLog = new VoidLog();
    private int trayGeneration;

    public int trayGeneration() {
        return trayGeneration;
    }

    /** Pipes brought {@code n} of {@code r} and the Void card destroyed them: logged with the transaction. */
    void destroyed(ItemResource r, int n, TransactionContext tx) {
        if (n <= 0) return;
        voidLog.add(r, n, tx);
    }

    static long today() {
        return java.time.LocalDate.now().toEpochDay();
    }

    long destroyedToday() {
        return day.count(today());
    }

    private record Destroyed(ItemResource item, int count) {}

    /** Destroyed items wait here until their transaction commits (a rolled back insert destroyed nothing). */
    private final class VoidLog extends SnapshotJournal<Integer> {
        private final java.util.List<Destroyed> pending = new java.util.ArrayList<>();

        void add(ItemResource r, int n, TransactionContext tx) {
            updateSnapshots(tx);
            pending.add(new Destroyed(r, n));
        }

        @Override
        protected Integer createSnapshot() {
            return pending.size();
        }

        @Override
        protected void revertToSnapshot(Integer size) {
            while (pending.size() > size) pending.remove(pending.size() - 1);
        }

        @Override
        protected void onRootCommit(Integer original) {
            long now = System.currentTimeMillis(), d = today();
            for (Destroyed e : pending) {
                tray.add(e.item(), e.count(), now);
                day.add(e.count(), d);
            }
            if (!pending.isEmpty()) trayGeneration++;
            pending.clear();
        }
    }

    /** Takes up to one stack of tray entry {@code index} back; returns it (EMPTY when there is none). */
    ItemStack takeFromTray(int index, long keepMs) {
        long now = System.currentTimeMillis();
        tray.prune(now, keepMs);
        VaultVoid.Entry<ItemResource> e = tray.get(index);
        if (e == null) return ItemStack.EMPTY;
        int max = Math.max(1, e.item().getMaxStackSize());
        long n = tray.take(index, max);
        trayGeneration++;
        return n <= 0 ? ItemStack.EMPTY : e.item().toStack((int) n);
    }

    /** Puts what the player could not take back into the tray. */
    void trayPutBack(int index, ItemResource r, long n) {
        tray.putBack(index, r, n, System.currentTimeMillis());
        trayGeneration++;
    }
}
