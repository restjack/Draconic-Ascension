package dev.restjack.draconicascension.reset;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** #612: the reset recipe type ({@link ModularResetRecipe}). */
public final class Resets {
    private Resets() {}

    private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ModularResetRecipe>> MODULAR_RESET =
            RECIPES.register("modular_reset", () -> ModularResetRecipe.SERIALIZER);

    /** The JEI and tooltip lines. */
    public static final String KEY_LOST = "jei.draconicascension.modular_reset.lost";
    public static final String KEY_BACK = "jei.draconicascension.modular_reset.back";
    public static final String KEY_KEPT = "jei.draconicascension.modular_reset.kept";
    public static final String KEY_INFO = "jei.draconicascension.modular_reset.info";

    public static void register(IEventBus modBus) {
        RECIPES.register(modBus);
        // a look-up that threw would leave its player marked: clear it every tick
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> CraftingPreview.set(null));
    }
}
