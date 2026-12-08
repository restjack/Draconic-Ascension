package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.api.power.OPStorage;

/**
 * #165: a store whose capacity was lowered in the config keeps no OP above the new capacity. The capacity is read when
 * the block loads (those options wait for a world restart, #77), so the Rift Charger, Rift Magnet, Rift Vault and Vault
 * Terminal clamp right after loading their saved OP; the Rift Crystal clamps in its resize, which runs at the end of its
 * load (#167). Above the capacity, Brandon's Core's receive would go negative.
 */
public final class EnergyStores {
    private EnergyStores() {}

    /** Drops the OP above the capacity; returns how much was dropped (0 when it fits). */
    public static long clampToCapacity(OPStorage s) {
        long over = s.getOPStored() - s.getMaxOPStored();
        if (over <= 0) return 0;
        s.modifyEnergyStored(-over);
        return over;
    }
}
