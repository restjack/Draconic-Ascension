package dev.restjack.draconicascension.quarry;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.data.MCDataOutput;
import com.brandon3055.brandonscore.lib.datamanager.AbstractManagedData;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import net.minecraft.nbt.CompoundTag;

import java.util.Objects;

/**
 * A synced compound tag for the Crystal Quarry that is only ever replaced, never changed in place. Brandon's Core's
 * {@code ManagedNBT} keeps a copy of the last value and compares the whole tag with it every tick (and copies the tag on
 * every set), so a quarry with a big job map paid for a deep compare of each of its tags on every tick. This one
 * compares only on {@link #set} (like {@code ManagedNBT}) and is dirty when it holds a different tag object from the
 * one last synced, so the tick check is one reference compare.
 * <p>
 * Rule: never change a tag from {@link #get} in place; build a new one (or a copy) and {@link #set} it.
 */
public class QuarrySyncTag extends AbstractManagedData<CompoundTag> {
    private CompoundTag value;
    private CompoundTag synced;

    public QuarrySyncTag(String name, CompoundTag defaultValue, DataFlags... flags) {
        super(name, flags);
        this.value = defaultValue;
        this.synced = defaultValue;
    }

    /** Sets a new value when it differs from the one held (by content); returns the value held now. */
    public CompoundTag set(CompoundTag value) {
        if (!Objects.equals(this.value, value)) {
            this.value = value;
            markDirty();
            notifyListeners(value);
        }
        return this.value;
    }

    public CompoundTag get() {
        return value;
    }

    @Override
    public boolean isDirty(boolean reset) {
        boolean moved = value != synced;
        if (reset) synced = value;
        return super.isDirty(reset) || moved;
    }

    @Override
    public void validate() {}

    @Override
    public void toBytes(MCDataOutput output) {
        output.writeCompoundNBT(value);
    }

    @Override
    public void fromBytes(MCDataInput input) {
        value = input.readCompoundNBT();
        notifyListeners(value);
    }

    @Override
    public void toNBT(CompoundTag compound) {
        compound.put(name, value);
    }

    @Override
    public void fromNBT(CompoundTag compound) {
        value = compound.getCompoundOrEmpty(name);
        notifyListeners(value);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + ":[" + getName() + "=" + value + "]";
    }
}
