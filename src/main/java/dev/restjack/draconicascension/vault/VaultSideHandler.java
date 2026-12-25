package dev.restjack.draconicascension.vault;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * What pipes see on one side of a Rift Vault (job 19): the channel's one {@link VaultStorage}, filtered by the side's
 * mode (run 2f: the sides alone decide, the export switch is gone), the vault's filter (Allow or Block list) and the
 * vault owner's access (pipes act as the owner). Pinned slots never give items to pipes (run 2f). Pipes keep this
 * object, so it looks the channel up again on every call; a re-key also invalidates the capability. A null side (a mod
 * looking without a side, such as an info overlay) can read a Public vault but never move items; it sees nothing of a
 * Personal or Team vault.
 * <p>
 * Run 2g: the channel's Void card works here, on pipe inserts only (a player's own clicks go through the menu and are
 * never destroyed). Always: a listed item is taken and destroyed. Only when full: what fits goes in, the rest of a
 * listed item is destroyed. What is destroyed is logged with the transaction, so a rolled back insert destroyed nothing.
 * While the channel has a Void card, pipes see one extra, always empty slot at the end (the "void slot"): hoppers skip a
 * full inventory, so without it a full channel would never see the items it should destroy. An insert into it is an
 * insert anywhere in the channel.
 * <p>
 * #677: on a Personal or Team channel, a side set Off or In shows every slot as empty (their number and size only), so
 * a block next to it can't read the channel; an insert there goes wherever the item goes.
 */
final class VaultSideHandler implements ResourceHandler<ItemResource> {
    private final VaultTile tile;
    private final @Nullable Direction side;
    /** A Weave I/O whose owner may use this channel: it works as its owner's hand, so the side's setting doesn't stop it. */
    private final boolean asOwner;
    /** #677: a machine whose owner may use this channel: it sees the items on any side; the side's setting still decides what moves. */
    private final boolean ownerSees;

    VaultSideHandler(VaultTile tile, @Nullable Direction side) {
        this(tile, side, false, false);
    }

    VaultSideHandler(VaultTile tile, @Nullable Direction side, boolean asOwner, boolean ownerSees) {
        this.tile = tile;
        this.side = side;
        this.asOwner = asOwner;
        this.ownerSees = ownerSees;
    }

    private int mode() {
        return asOwner ? VaultLogic.BOTH : tile.sideMode(side);
    }

    /**
     * The storage, or null. A null side (a mod looking without a side) sees nothing unless the vault is Public (run 2d,
     * audit finding 6): a Personal or Team channel's contents are not shown to whoever looks.
     */
    private @Nullable VaultStorage st() {
        if (side == null && (tile.key() == null || tile.key().scope() != VaultKey.Scope.PUBLIC)) return null;
        return tile.storageForAutomation();
    }

    /** #677: this side shows the channel's items; else its slots read as empty (their number and size only). */
    private boolean shows() {
        return asOwner || ownerSees || side != null && VaultLogic.showsContents(tile.key() != null && tile.key().scope() == VaultKey.Scope.PUBLIC, mode());
    }

    private boolean mayInsert(ItemResource r) {
        return side != null && VaultLogic.mayInsert(mode(), tile.filterAllows(r));
    }

    private boolean mayExtract() {
        return side != null && VaultLogic.mayExtract(mode());
    }

    /** The void slot's index (run 2g), or -1 when the channel has no working Void card or this side takes nothing in. */
    private int voidSlot(VaultStorage st) {
        return side != null && VaultLogic.mayInsert(mode(), true) && tile.hasVoidCard() ? st.size() : -1;
    }

    @Override
    public int size() {
        VaultStorage st = st();
        if (st == null) return 0;
        return voidSlot(st) >= 0 ? st.size() + 1 : st.size();
    }

    @Override
    public ItemResource getResource(int index) {
        VaultStorage st = st();
        return st == null || index < 0 || index >= st.size() || !shows() ? ItemResource.EMPTY : st.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        VaultStorage st = st();
        return st == null || index < 0 || index >= st.size() || !shows() ? 0 : st.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        VaultStorage st = st();
        if (st != null && index == voidSlot(st)) return resource.isEmpty() ? 64 : resource.getMaxStackSize();
        return st == null || index < 0 || index >= st.size() ? 0 : st.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        VaultStorage st = st();
        if (st != null && index == voidSlot(st)) return !resource.isEmpty() && mayInsert(resource) && tile.voidFor(resource) != null;
        if (st == null || index < 0 || index >= st.size() || !mayInsert(resource)) return false;
        // #677: a side that shows empty slots says any slot may take an item the side lets in (the insert finds its place)
        return shows() ? st.isValid(index, resource) : !resource.isEmpty();
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
        VaultStorage st = st();
        if (st != null && index == voidSlot(st)) return insert(resource, amount, tx);
        if (st == null || index < 0 || index >= st.size() || !mayInsert(resource)) return 0;
        if (!shows()) return insert(resource, amount, tx); // #677: a side that shows empty slots puts items where they go
        VaultVoid.Setup v = tile.voidFor(resource);
        if (v == null) return st.insert(index, resource, amount, tx);
        if (v.mode() == VaultVoid.ALWAYS) return destroy(st, resource, amount, tx);
        // only when full: this slot first; the rest is destroyed only when no slot of the channel takes it
        int in = st.insert(index, resource, amount, tx);
        if (in >= amount) return in;
        try (var probe = net.neoforged.neoforge.transfer.transaction.Transaction.open(tx)) {
            if (st.insert(resource, amount - in, probe) > 0) return in;
        }
        return in + destroy(st, resource, amount - in, tx);
    }

    @Override
    public int insert(ItemResource resource, int amount, TransactionContext tx) {
        VaultStorage st = st();
        if (st == null || !mayInsert(resource)) return 0;
        VaultVoid.Setup v = tile.voidFor(resource);
        if (v == null) return st.insert(resource, amount, tx);
        if (v.mode() == VaultVoid.ALWAYS) return destroy(st, resource, amount, tx);
        int in = st.insert(resource, amount, tx);
        return in + destroy(st, resource, amount - in, tx);
    }

    private static int destroy(VaultStorage st, ItemResource r, int n, TransactionContext tx) {
        if (n <= 0) return 0;
        st.destroyed(r, n, tx);
        return n;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
        VaultStorage st = st();
        if (st == null || index < 0 || index >= st.size() || !mayExtract() || st.pinned(index)) return 0;
        return st.extract(index, resource, amount, tx);
    }

    @Override
    public int extract(ItemResource resource, int amount, TransactionContext tx) {
        VaultStorage st = st();
        if (st == null || !mayExtract()) return 0;
        return st.extractUnpinned(resource, amount, tx);
    }
}
