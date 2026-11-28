package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The Rift Crystal's two item slots (#53): 0 = charge (an item filled from the channel), 1 = discharge (a battery feeding
 * it). Hoppers and pipes (through NeoForge's WorldlyContainerWrapper) may only put chargeable items into 0 and batteries
 * into 1, and only take a full item out of 0 or an empty battery out of 1. Any change marks the block entity dirty.
 */
public class RiftSlotContainer extends SimpleContainer implements WorldlyContainer {
    public static final int CHARGE = 0, DISCHARGE = 1;
    private static final int[] SLOTS = {CHARGE, DISCHARGE};
    private final Runnable dirty;

    public RiftSlotContainer(Runnable dirty) {
        super(2);
        this.dirty = dirty;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        dirty.run();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    public static boolean chargeable(ItemStack s) {
        return !s.isEmpty() && EnergyUtils.canReceiveEnergy(s);
    }

    public static boolean battery(ItemStack s) {
        return !s.isEmpty() && EnergyUtils.canExtractEnergy(s);
    }

    /** Nothing more fits (or it can't take power at all): done charging. */
    public static boolean full(ItemStack s) {
        return !chargeable(s) || EnergyUtils.insertEnergy(s, 1, true) <= 0;
    }

    /** Nothing more comes out: done discharging. */
    public static boolean empty(ItemStack s) {
        return !battery(s) || EnergyUtils.extractEnergy(s, 1, true) <= 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == CHARGE ? chargeable(stack) : slot == DISCHARGE && battery(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return getItem(slot).isEmpty() && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == CHARGE ? full(stack) : empty(stack);
    }

    /** For screens: item id, name, stored / max power of each slot. */
    public JsonArray json() {
        JsonArray a = new JsonArray();
        for (int i = 0; i < 2; i++) {
            ItemStack s = getItem(i);
            JsonObject o = new JsonObject();
            if (!s.isEmpty()) {
                o.addProperty("id", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
                o.addProperty("n", s.getHoverName().getString());
                o.addProperty("e", EnergyUtils.getEnergyStored(s));
                o.addProperty("m", EnergyUtils.getMaxEnergyStored(s));
            }
            a.add(o);
        }
        return a;
    }
}
