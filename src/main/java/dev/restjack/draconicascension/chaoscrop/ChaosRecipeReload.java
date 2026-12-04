package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.resource.VanillaServerListeners;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Removes recipes that would make Chaos Essence for free ({@link ChaosRecipeFilter}), such as Mystical Automation's
 * dynamic Farmer recipe for Chaos Seeds.
 * <p>
 * Order (NeoForge 26.1.2.126): every listener's {@code prepare} runs first, and Cucumber fires its
 * {@code RecipeManagerLoadingEvent} inside {@code RecipeManager.prepare} (a mixin after the recipe scan), so MA's
 * Farmer recipes are already in the {@link RecipeMap} that {@code RecipeManager.apply} stores. The {@code apply} steps then
 * run one after another in the sorted listener order, and the dependency {@code RECIPES -> ours} puts this
 * {@code apply} after the recipe manager's. The server then calls {@code finalizeRecipeLoading} (property sets,
 * stonecutter list, displays) and sends {@code recipeMap()} to players (JEI), both on the swapped map.
 * <p>
 * There is no setter for the recipe map, so the private {@code RecipeManager.recipes} field is replaced by reflection
 * (Minecraft 26.1 is not obfuscated). If that fails, it logs and leaves the recipes as they are.
 */
public final class ChaosRecipeReload extends SimplePreparableReloadListener<Void> {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(MODID, "chaos_recipe_filter");
    private static Field recipesField;
    private static boolean reflectionFailed;

    private final RecipeManager manager;

    private ChaosRecipeReload(RecipeManager manager) {
        this.manager = manager;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ChaosRecipeReload::onAddListeners);
    }

    private static void onAddListeners(AddServerReloadListenersEvent e) {
        e.addListener(ID, new ChaosRecipeReload(e.getServerResources().getRecipeManager()));
        e.addDependency(VanillaServerListeners.RECIPES, ID);
    }

    @Override
    protected Void prepare(ResourceManager resources, ProfilerFiller profiler) {
        return null;
    }

    @Override
    protected void apply(Void nothing, ResourceManager resources, ProfilerFiller profiler) {
        try {
            filter();
        } catch (RuntimeException ex) {
            DraconicAscension.LOG.error("Chaos recipe filter failed; recipes left as loaded", ex);
        }
    }

    private void filter() {
        long start = System.nanoTime();
        DynamicOps<JsonElement> ops = getRegistryLookup().createSerializationContext(JsonOps.INSTANCE);
        List<RecipeHolder<?>> kept = new ArrayList<>();
        int removed = 0, unreadable = 0;
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            String id = holder.id().identifier().toString();
            if (id.startsWith(ChaosRecipeFilter.OUR_NAMESPACE + ":")) {
                kept.add(holder);
                continue;
            }
            Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
            String typeId = type == null ? "" : type.toString();
            JsonElement json;
            try {
                json = Recipe.CODEC.encodeStart(ops, holder.value()).result().orElse(null);
            } catch (RuntimeException ex) {
                json = null;
            }
            if (json == null) {
                unreadable++;
                if (ChaosRecipeFilter.FARMER_TYPE.equals(typeId))
                    DraconicAscension.LOG.warn("Chaos recipe filter: can't read Farmer recipe {}; judging it by its id", id);
            }
            if (ChaosRecipeFilter.shouldRemove(id, typeId, json)) {
                removed++;
                DraconicAscension.LOG.info("Chaos recipe filter: removed {} ({}): only Draconic Ascension's recipes make Chaos Essence", id, typeId);
            } else {
                kept.add(holder);
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        if (removed > 0) {
            if (!swap(RecipeMap.create(kept))) return;
        }
        DraconicAscension.LOG.info("Chaos recipe filter: {} recipe(s) removed, {} unreadable, {} ms", removed, unreadable, ms);
    }

    private boolean swap(RecipeMap map) {
        if (reflectionFailed) return false;
        try {
            if (recipesField == null) {
                Field f = RecipeManager.class.getDeclaredField("recipes");
                f.setAccessible(true);
                recipesField = f;
            }
            recipesField.set(manager, map);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            reflectionFailed = true;
            DraconicAscension.LOG.error("Chaos recipe filter: can't replace RecipeManager.recipes; the recipes stay as loaded", ex);
            return false;
        }
    }
}
