package dev.restjack.draconicascension.lance;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A Chaos Lance's charge (#374), as OP over the {@code lance_op} component of the stack, written in place: the same
 * pattern as the Portal Tablet's {@code TabletEnergy}. <b>Receive only:</b> Rift Chargers, Charge Pads, Draconic's
 * chargers and any FE charger fill it; nothing can take OP out of it ({@code canExtract} false), so the Rift charging
 * page never counts it as a battery. Only a shot spends it ({@link #spend}).
 */
public final class LanceEnergy implements IOPStorage {
    private final ItemStack stack;

    public LanceEnergy(ItemStack stack) {
        this.stack = stack;
    }

    static int tier(ItemStack stack) {
        return stack.getItem() instanceof ChaosLanceItem l ? l.tier : 0;
    }

    public static long capacity(ItemStack stack) {
        return LanceMath.capacity(LanceConfig.tuning(), tier(stack));
    }

    public static long stored(ItemStack stack) {
        Long v = stack.get(ChaosLances.OP.get());
        return Math.max(0, Math.min(v == null ? 0 : v, capacity(stack)));
    }

    static void set(ItemStack stack, long op) {
        stack.set(ChaosLances.OP.get(), Math.max(0, op));
    }

    /** Takes {@code op} from the lance. False (nothing taken) when it holds less. */
    public static boolean spend(ItemStack stack, long op) {
        long after = LanceMath.afterShot(stored(stack), op);
        if (after < 0) return false;
        if (op > 0) set(stack, after);
        return true;
    }

    private long rate() {
        return LanceMath.receiveRate(capacity(stack));
    }

    @Override
    public long receiveOP(long maxReceive, boolean simulate) {
        long stored = stored(stack);
        long got = LanceMath.receive(stored, capacity(stack), rate(), maxReceive);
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

    /** FE chargers (NeoForge's transfer API), like Draconic's own modular items: insert only. */
    record Fe(Item item, ItemAccess access) implements EnergyHandler {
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
            int moved = (int) new LanceEnergy(updated).receiveOP(amount, false);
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
