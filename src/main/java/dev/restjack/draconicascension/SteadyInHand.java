package dev.restjack.draconicascension;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemExtension;

/**
 * #508: an item whose stack data changes often while it is held (energy from a Rift Charger, Charge Pad or worn
 * chestpiece, a mode or a counter). Without this the hand plays the put-away and take-out animation and resets mining
 * progress on every change. Rule, the same as Draconic Evolution's own gear: only a slot change or a different item
 * counts; any change of the stack's data alone does not.
 */
public interface SteadyInHand extends IItemExtension {
    @Override
    default boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return SteadyHandRule.reequip(oldStack.getItem(), newStack.getItem(), slotChanged);
    }

    @Override
    default boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return SteadyHandRule.reequip(oldStack.getItem(), newStack.getItem(), false);
    }
}
