package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import dev.restjack.draconicascension.rift.api.RiftApi;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Charge and discharge slots (#53) for any Rift block, built here so the Rift Crystal (rift/core) can call two lines:
 * {@code RiftItemSlots.discharge(battery, channel, access, rate)} feeds a battery's power into the channel, and
 * {@code RiftItemSlots.charge(item, channel, access, rate)} charges an item from it. The Rift Charger uses the same
 * slots against its own buffer ({@link ChargerTile}). Both change the stack in place; mark the slot dirty when they
 * return more than 0.
 */
public final class RiftItemSlots {
    private RiftItemSlots() {}

    /** Battery -> channel. Returns OP moved. Only what the channel accepts leaves the battery (nothing lost). */
    public static long discharge(ItemStack battery, UUID channel, RiftApi.Access access, long rate) {
        if (battery.isEmpty() || channel == null || rate <= 0 || !EnergyUtils.canExtractEnergy(battery)) return 0;
        long offer = EnergyUtils.extractEnergy(battery, rate, true);
        if (offer <= 0) return 0;
        long accepted = RiftApi.channels().feed(channel, offer, access, true);
        if (accepted <= 0) return 0;
        long taken = EnergyUtils.extractEnergy(battery, accepted, false);
        if (taken <= 0) return 0;
        long fed = RiftApi.channels().feed(channel, taken, access, false);
        if (fed < taken) EnergyUtils.insertEnergy(battery, taken - fed, false); // refused after all: back into the battery
        return fed;
    }

    /** Battery -> a block's own buffer with {@code room} OP free. Returns OP taken out; the caller stores all of it. */
    public static long dischargeLocal(ItemStack battery, long room) {
        if (battery.isEmpty() || room <= 0 || !EnergyUtils.canExtractEnergy(battery)) return 0;
        return Math.max(0, EnergyUtils.extractEnergy(battery, room, false));
    }

    /** Channel -> item. Returns OP the item received (the engine applies its fee on the draw). */
    public static long charge(ItemStack item, UUID channel, RiftApi.Access access, long rate) {
        // one item only (audit L23): power put into a stack is put into every item of it
        if (item.isEmpty() || item.getCount() != 1 || channel == null || rate <= 0 || !EnergyUtils.canReceiveEnergy(item)) return 0;
        long room = EnergyUtils.insertEnergy(item, rate, true);
        if (room <= 0) return 0;
        long got = RiftApi.channels().draw(channel, room, access, false);
        if (got <= 0) return 0;
        long put = EnergyUtils.insertEnergy(item, got, false);
        if (put < got) RiftApi.channels().feed(channel, got - put, access, false); // didn't fit: back to the channel
        return put;
    }
}
