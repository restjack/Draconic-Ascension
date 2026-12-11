package dev.restjack.draconicascension.elevator;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Elevator Crystal block entity (#358): only the energy buffer, filled like the Launch Pad's. It never ticks: cables and
 * crystals fill it through the OP and FE capabilities, and a use takes its cost from the crystal the player leaves. The
 * buffer is read from the config when the crystal loads (the option needs a restart, #77) and clamped if it was lowered
 * (#165).
 */
public class ElevatorTile extends TileBCore {
    public final OPStorage energy;
    private final int tier;
    private final boolean creative;

    public ElevatorTile(BlockPos pos, BlockState state) {
        super(Elevators.TILE.get(), pos, state);
        ElevatorBlock b = state.getBlock() instanceof ElevatorBlock e ? e : null;
        tier = b == null ? 0 : b.tier;
        creative = b != null && b.creative;
        long cap = ElevatorMath.buffer(ElevatorConfig.tuning(), tier);
        energy = new OPStorage(this, cap, cap, 0); // filled from outside; only a use takes it out
    }

    public int tier() {
        return tier;
    }

    public boolean creative() {
        return creative;
    }

    /** True when the crystal can pay for one use now. */
    public boolean canPay(long cost) {
        return cost <= 0 || energy.getOPStored() >= cost;
    }

    /** Takes one use's cost (the caller checked {@link #canPay}). */
    public void pay(long cost) {
        if (cost > 0) {
            energy.modifyEnergyStored(-cost);
            setChanged();
        }
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("el_e", energy.serializeNBT());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("el_e").ifPresent(energy::deserializeNBT);
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy); // buffer lowered (#165)
    }
}
