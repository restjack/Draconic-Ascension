package dev.restjack.draconicascension.chaoscrop.agritech.mixin;

import dev.restjack.draconicascension.chaoscrop.agritech.ChaosFertilizer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Issue #385: the basic planter's inventory refuses fertilizer while Chaos Seeds are planted. Every insert goes through
 * this check (item handler, hoppers, pipes, Fertilizer Spreader, shift-click, the screen's slots except the fertilizer
 * slot itself, see {@link BasicFertilizerSlotMixin}). Loading a saved planter does not use it, so nothing is lost.
 */
@Pseudo
@Mixin(targets = "com.misterd.agritechevolved.blockentity.custom.PlanterBlockEntity$1", remap = false)
abstract class PlanterInventoryMixin {
    @Inject(method = "isValid(ILnet/neoforged/neoforge/transfer/item/ItemResource;)Z", at = @At("HEAD"), cancellable = true)
    private void draconicascension$noChaosFertilizer(int index, ItemResource resource, CallbackInfoReturnable<Boolean> cir) {
        if (index != ChaosFertilizer.BASIC_SLOT) return;
        ItemStacksResourceHandler self = (ItemStacksResourceHandler) (Object) this;
        if (ChaosFertilizer.refusesFor(self.getResource(0).toStack())) cir.setReturnValue(false);
    }
}
