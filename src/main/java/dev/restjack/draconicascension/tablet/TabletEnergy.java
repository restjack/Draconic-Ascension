package dev.restjack.draconicascension.tablet;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import dev.restjack.draconicascension.pedestal.PedestalConfig;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A tablet's charge (job 07), as OP over the {@code tablet_op} component of the stack, written in place (Brandon's
 * Core charges items this way; a worn tablet's slot is written back by whoever charges it). <b>Receive only:</b> the
 * tablet is never a battery for anything else ({@code canExtract} false), so the pedestal's capacitor slot, Rift
 * charging sources and DE's chargers can't take OP out of it. Its own spending goes through {@link #spend}.
 */
public final class TabletEnergy implements IOPStorage {
    private final ItemStack stack;

    public TabletEnergy(ItemStack stack) {
        this.stack = stack;
    }

    static int tier(ItemStack stack) {
        return stack.getItem() instanceof TabletItem t ? t.tier : 0;
    }

    public static long capacity(ItemStack stack) {
        // the Vault Tablet (job 19 part 2, a separate item) keeps its charge the same way, with its own capacities
        if (stack.getItem() instanceof dev.restjack.draconicascension.vault.RiftTabletItem r)
            return dev.restjack.draconicascension.vault.VaultConfig.remote().capacity(r.tier);
        return TabletLogic.capacity(PedestalConfig.tablet(), tier(stack));
    }

    public static long stored(ItemStack stack) {
        Long v = stack.get(Tablets.OP.get());
        return Math.max(0, Math.min(v == null ? 0 : v, capacity(stack)));
    }

    static void set(ItemStack stack, long op) {
        stack.set(Tablets.OP.get(), Math.max(0, op));
    }

    /** Takes {@code op} from the tablet. False (nothing taken) when it holds less. */
    public static boolean spend(ItemStack stack, long op) {
        long after = TabletLogic.afterSpend(stored(stack), op);
        if (after < 0) return false;
        set(stack, after);
        return true;
    }

    private long rate() {
        long cap = capacity(stack);
        return TabletLogic.receiveRate(cap, PedestalConfig.tablet().receivePerTickDivisor());
    }

    @Override
    public long receiveOP(long maxReceive, boolean simulate) {
        long cap = capacity(stack), stored = stored(stack);
        long got = TabletLogic.receive(stored, cap, rate(), maxReceive);
        if (!simulate && got > 0) set(stack, stored + got);
        return got;
    }

    @Override
    public long extractOP(long maxExtract, boolean simulate) {
        return 0;
    }

    @Override
    public long getOPStored() {
        return stored(stack);
    }

    @Override
    public long getMaxOPStored() {
        return capacity(stack);
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    @Override
    public long maxExtract() {
        return 0;
    }

    @Override
    public long maxReceive() {
        return rate();
    }

    /** Draconic crystals add energy directly; never below 0 or above the capacity, never out. */
    @Override
    public long modifyEnergyStored(long amount) {
        if (amount <= 0) return 0;
        long stored = stored(stack);
        long got = Math.min(amount, capacity(stack) - stored);
        if (got > 0) set(stack, stored + got);
        return Math.max(0, got);
    }

    /** The FE handler for an item stored this way (also the Vault Tablet's, job 19 part 2). */
    public static EnergyHandler fe(net.minecraft.world.item.Item item, ItemAccess access) {
        return new Fe(item, access);
    }

    /** FE chargers (NeoForge's transfer API), like DE's own modular items: insert only. */
    record Fe(net.minecraft.world.item.Item item, ItemAccess access) implements EnergyHandler {
        @Override
        public long getAmountAsLong() {
            ItemResource r = access.getResource();
            return r.is(item) ? stored(r.toStack()) : 0;
        }

        @Override
        public long getCapacityAsLong() {
            ItemResource r = access.getResource();
            return r.is(item) ? capacity(r.toStack()) : 0;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            ItemResource current = access.getResource();
            if (amount == 0 || !current.is(item)) return 0;
            ItemStack updated = current.toStack();
            int moved = (int) new TabletEnergy(updated).receiveOP(amount, false);
            if (moved <= 0) return 0;
            ItemResource next = ItemResource.of(updated);
            return current.equals(next) ? moved : access.exchange(next, 1, transaction) * moved;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    }
}
