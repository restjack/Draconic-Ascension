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
 */
final class VaultSideHandler implements ResourceHandler<ItemResource> {
    private final VaultTile tile;
    private final @Nullable Direction side;

    VaultSideHandler(VaultTile tile, @Nullable Direction side) {
        this.tile = tile;
        this.side = side;
    }

    /**
     * The storage, or null. A null side (a mod looking without a side) sees nothing unless the vault is Public (run 2d,
     * audit finding 6): a Personal or Team channel's contents are not shown to whoever looks.
     */
    private @Nullable VaultStorage st() {
        if (side == null && (tile.key() == null || tile.key().scope() != VaultKey.Scope.PUBLIC)) return null;
        return tile.storageForAutomation();
    }

    private boolean mayInsert(ItemResource r) {
        return side != null && VaultLogic.mayInsert(tile.sideMode(side), tile.filterAllows(r));
    }

    private boolean mayExtract() {
        return side != null && VaultLogic.mayExtract(tile.sideMode(side));
    }

    @Override
    public int size() {
        VaultStorage st = st();
        return st == null ? 0 : st.size();
    }

    @Override
    public ItemResource getResource(int index) {
        VaultStorage st = st();
        return st == null || index < 0 || index >= st.size() ? ItemResource.EMPTY : st.getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        VaultStorage st = st();
        return st == null || index < 0 || index >= st.size() ? 0 : st.getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        VaultStorage st = st();
        return st == null || index < 0 || index >= st.size() ? 0 : st.getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        VaultStorage st = st();
        return st != null && index >= 0 && index < st.size() && mayInsert(resource) && st.isValid(index, resource);
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
        VaultStorage st = st();
        if (st == null || index < 0 || index >= st.size() || !mayInsert(resource)) return 0;
        return st.insert(index, resource, amount, tx);
    }

    @Override
    public int insert(ItemResource resource, int amount, TransactionContext tx) {
        VaultStorage st = st();
        if (st == null || !mayInsert(resource)) return 0;
        return st.insert(resource, amount, tx);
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
