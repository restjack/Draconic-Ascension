package dev.restjack.draconicascension.chaoscrop.agritech.mixin;

import com.misterd.agritechevolved.blockentity.custom.PlanterBlockEntity;
import dev.restjack.draconicascension.chaoscrop.agritech.ChaosFertilizer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Issue #385: the basic planter screen's fertilizer slot has its own item check (it doesn't ask the inventory), so it
 * refuses fertilizer here too while Chaos Seeds are planted. Without this, a click would take the item off the cursor
 * and the inventory would then refuse it. Taking fertilizer out still works.
 */
@Pseudo
@Mixin(targets = "com.misterd.agritechevolved.gui.custom.BasicPlanterMenu$FertilizerSlot", remap = false)
abstract class BasicFertilizerSlotMixin {
    @Unique
    private PlanterBlockEntity draconicascension$planter;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void draconicascension$keepPlanter(PlanterBlockEntity planter, int index, int x, int y, CallbackInfo ci) {
        draconicascension$planter = planter;
    }

    @Inject(method = "mayPlace(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void draconicascension$noChaosFertilizer(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        PlanterBlockEntity p = draconicascension$planter;
        if (p != null && ChaosFertilizer.refusesFor(p.getStack(0))) cir.setReturnValue(false);
    }
}
