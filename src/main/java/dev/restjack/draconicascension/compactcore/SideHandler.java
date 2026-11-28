package dev.restjack.draconicascension.compactcore;

import com.brandon3055.brandonscore.api.power.IOInfo;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.api.power.OPStorage;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.IntSupplier;

/**
 * One face of a Compact Energy Core as cables see it (OP and FE): an Input face only takes, an Output face only gives
 * (it pushes by itself too), an Off face does neither. Reads the face's mode live, so changing it needs no capability
 * refresh beyond the neighbour update the tile sends.
 */
public final class SideHandler implements IOPStorage, EnergyHandler {
    private final OPStorage core;
    private final IntSupplier mode;

    SideHandler(OPStorage core, IntSupplier mode) {
        this.core = core;
        this.mode = mode;
    }

    private boolean in() {
        return mode.getAsInt() == CompactCoreLogic.SIDE_IN;
    }

    private boolean out() {
        return mode.getAsInt() == CompactCoreLogic.SIDE_OUT;
    }

    @Override public long receiveOP(long max, boolean simulate) { return in() ? core.receiveOP(max, simulate) : 0; }
    @Override public long extractOP(long max, boolean simulate) { return out() ? core.extractOP(max, simulate) : 0; }
    @Override public long getOPStored() { return core.getOPStored(); }
    @Override public long getMaxOPStored() { return core.getMaxOPStored(); }
    @Override public boolean canExtract() { return out(); }
    @Override public boolean canReceive() { return in(); }
    @Override public long maxExtract() { return out() ? core.maxExtract() : 0; }
    @Override public long maxReceive() { return in() ? core.maxReceive() : 0; }
    @Override public IOInfo getIOInfo() { return core.getIOInfo(); }

    /** Draconic crystals add or remove energy directly; only in the direction this face allows. */
    @Override
    public long modifyEnergyStored(long amount) {
        if ((amount > 0 && !in()) || (amount < 0 && !out())) return 0;
        return core.modifyEnergyStored(amount);
    }

    @Override public long getAmountAsLong() { return core.getAmountAsLong(); }
    @Override public long getCapacityAsLong() { return core.getCapacityAsLong(); }
    @Override public int insert(int amount, TransactionContext tx) { return in() ? core.insert(amount, tx) : 0; }
    @Override public int extract(int amount, TransactionContext tx) { return out() ? core.extract(amount, tx) : 0; }
}
