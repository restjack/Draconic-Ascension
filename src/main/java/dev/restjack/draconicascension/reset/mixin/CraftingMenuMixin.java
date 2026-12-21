package dev.restjack.draconicascension.reset.mixin;

import dev.restjack.draconicascension.reset.CraftingPreview;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * #612: marks the player while the crafting table's or the inventory's grid works out its result (both use this
 * method), so the reset recipe knows the modules it hands back have a player to go to ({@link CraftingPreview}).
 */
@Mixin(CraftingMenu.class)
abstract class CraftingMenuMixin {
    @Inject(method = "slotChangedCraftingGrid", at = @At("HEAD"))
    private static void draconicascension$previewStart(AbstractContainerMenu menu, ServerLevel level, Player player, CraftingContainer container,
                                                       ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipeHint, CallbackInfo ci) {
        CraftingPreview.set(player);
    }

    @Inject(method = "slotChangedCraftingGrid", at = @At("RETURN"))
    private static void draconicascension$previewEnd(AbstractContainerMenu menu, ServerLevel level, Player player, CraftingContainer container,
                                                     ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipeHint, CallbackInfo ci) {
        CraftingPreview.set(null);
    }
}
