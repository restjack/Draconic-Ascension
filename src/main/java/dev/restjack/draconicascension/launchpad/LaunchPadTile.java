package dev.restjack.draconicascension.launchpad;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Launch Pad block entity (#357): only the energy buffer. It never ticks: cables and crystals fill it through the OP and
 * FE capabilities, and a launch takes its cost. Strength, angle and facing live in the block state. The buffer is read
 * from the config when the pad loads (the option needs a restart, #77) and clamped if it was lowered (#165).
 */
public class LaunchPadTile extends TileBCore {
    public final OPStorage energy;
    private final int tier;
    private final boolean creative;
    /** GameTests only: overrides the mobs-and-items switch for this pad (null: the config). Never saved. */
    public @Nullable Boolean flingAllForTest;

    public LaunchPadTile(BlockPos pos, BlockState state) {
        super(LaunchPads.TILE.get(), pos, state);
        LaunchPadBlock b = state.getBlock() instanceof LaunchPadBlock p ? p : null;
        tier = b == null ? 0 : b.tier;
        creative = b != null && b.creative;
        long cap = LaunchMath.buffer(LaunchConfig.tuning(), tier);
        energy = new OPStorage(this, cap, cap, 0); // filled from outside; only a launch takes it out
    }

    public int tier() {
        return tier;
    }

    public boolean creative() {
        return creative;
    }

    /** True when the pad can pay for one launch now. */
    public boolean canPay(long cost) {
        return cost <= 0 || energy.getOPStored() >= cost;
    }

    /** Takes one launch's cost (the caller checked {@link #canPay}). */
    public void pay(long cost) {
        if (cost > 0) {
            energy.modifyEnergyStored(-cost);
            setChanged();
        }
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("lp_e", energy.serializeNBT());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("lp_e").ifPresent(energy::deserializeNBT);
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy); // buffer lowered (#165)
    }
}
