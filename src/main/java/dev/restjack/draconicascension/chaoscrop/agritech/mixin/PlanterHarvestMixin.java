package dev.restjack.draconicascension.chaoscrop.agritech.mixin;

import com.misterd.agritechevolved.blockentity.custom.PlanterBlockEntity;
import dev.restjack.draconicascension.chaoscrop.agritech.ChaosFertilizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Issue #385: a Chaos harvest in the basic planter uses up no fertilizer (fertilizer already in the slot stays). */
@Pseudo
@Mixin(targets = "com.misterd.agritechevolved.blockentity.custom.PlanterBlockEntity", remap = false)
abstract class PlanterHarvestMixin {
    @Inject(method = "consumeFertilizer()V", at = @At("HEAD"), cancellable = true)
    private void draconicascension$keepFertilizer(CallbackInfo ci) {
        if (ChaosFertilizer.refusesFor(((PlanterBlockEntity) (Object) this).getStack(0))) ci.cancel();
    }
}
