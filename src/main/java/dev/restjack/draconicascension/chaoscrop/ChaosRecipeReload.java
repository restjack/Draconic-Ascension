package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.resource.VanillaServerListeners;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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
 * <p>
 * Each recipe is read by writing it with its own codec ({@link Recipe#CODEC}). Some mod types have a codec that only
 * reads, or hold a value it can't write; those are tried without registry context, then by their recipe-book display's
 * result, then by their fields ({@link ChaosObjectScan}). Each one is named in debug.log.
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
        HolderLookup.Provider lookup = getRegistryLookup();
        DynamicOps<JsonElement> ops = lookup.createSerializationContext(JsonOps.INSTANCE);
        ContextMap displayContext = new ContextMap.Builder().withParameter(SlotDisplayContext.REGISTRIES, lookup).create(SlotDisplayContext.CONTEXT);
        List<RecipeHolder<?>> kept = new ArrayList<>();
        Map<String, Integer> byFieldsPerType = new TreeMap<>();
        int checked = 0, removed = 0, byFields = 0, partly = 0;
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            String id = holder.id().identifier().toString();
            if (id.startsWith(ChaosRecipeFilter.OUR_NAMESPACE + ":")) {
                kept.add(holder);
                continue;
            }
            checked++;
            Recipe<?> recipe = holder.value();
            Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            String typeId = type == null ? "" : type.toString();
            String[] error = new String[1];
            JsonElement json = encode(recipe, ops, error);
            if (json == null) json = encode(recipe, JsonOps.INSTANCE, null); // no registry context: tags become plain lists
            String how;
            boolean remove;
            if (json != null) {
                how = "data";
                remove = ChaosRecipeFilter.shouldRemove(id, typeId, json);
            } else {
                // The codec can't write it (a mod type whose codec only reads, or a value it can't write).
                byFields++;
                byFieldsPerType.merge(typeId, 1, Integer::sum);
                if (ChaosRecipeFilter.shouldRemove(id, typeId, null)) {
                    how = "Farmer id";
                    remove = true;
                } else if (displaysChaos(recipe, displayContext)) {
                    how = "recipe display";
                    remove = true;
                } else {
                    ChaosObjectScan.Result r = ChaosObjectScan.scan(recipe, ChaosRecipeReload::unwrap, ChaosRecipeReload::itemId, ChaosRecipeReload::opaque);
                    how = "fields";
                    remove = r.remove();
                    if (!r.complete() && !remove) partly++;
                    DraconicAscension.LOG.debug("Chaos recipe filter: {} ({}) has no data form ({}); checked its fields{}", id, typeId,
                            error[0], r.complete() ? "" : ", only in part");
                }
            }
            if (remove) {
                removed++;
                DraconicAscension.LOG.info("Chaos recipe filter: removed {} ({}, found by {}): only Draconic Ascension's recipes make Chaos Essence",
                        id, typeId, how);
            } else {
                kept.add(holder);
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        if (removed > 0) {
            if (!swap(RecipeMap.create(kept))) return;
        }
        if (byFields > 0) DraconicAscension.LOG.debug("Chaos recipe filter: recipes with no data form, by type: {}", byFieldsPerType);
        DraconicAscension.LOG.info("Chaos recipe filter: checked {} recipes in {} ms, removed {}; {} had no data form and were checked by their fields{}",
                checked, ms, removed, byFields, partly == 0 ? "" : " (" + partly + " only in part; details in debug.log)");
    }

    /** The recipe as JSON, or null when its codec can't write it ({@code error[0]} gets the reason). */
    private static JsonElement encode(Recipe<?> recipe, DynamicOps<JsonElement> ops, String[] error) {
        try {
            DataResult<JsonElement> r = Recipe.CODEC.encodeStart(ops, recipe);
            if (error != null) r.error().ifPresent(e -> error[0] = shorten(e.message()));
            return r.result().orElse(null);
        } catch (RuntimeException ex) {
            if (error != null) error[0] = shorten(ex.toString());
            return null;
        }
    }

    private static String shorten(String s) {
        return s == null ? "" : s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }

    /** True when a recipe-book display of the recipe shows a chaos item as its result. */
    private static boolean displaysChaos(Recipe<?> recipe, ContextMap context) {
        try {
            for (RecipeDisplay d : recipe.display()) {
                for (ItemStack stack : d.result().resolveForStacks(context)) {
                    String item = itemId(stack);
                    if (ChaosRecipeFilter.ESSENCE.equals(item) || ChaosRecipeFilter.SEEDS.equals(item)) return true;
                }
            }
        } catch (RuntimeException ignored) {
            // A display that needs more context (a level): the field check still runs.
        }
        return false;
    }

    private static Object unwrap(Object o) {
        return o instanceof Holder<?> h && h.isBound() ? h.value() : o;
    }

    private static String itemId(Object o) {
        Item item = null;
        if (o instanceof Item i) item = i;
        else if (o instanceof ItemStack st) item = st.isEmpty() ? null : st.getItem();
        else if (o instanceof ItemStackTemplate t) item = t.item().isBound() ? t.item().value() : null;
        else if (o instanceof ItemLike l) item = l.asItem();
        else if (o instanceof Identifier || o instanceof String) return o.toString();
        return item == null ? null : BuiltInRegistries.ITEM.getKey(item).toString();
    }

    /** Objects the field check doesn't open: tags (not expanded), registries, the world, and Minecraft's own machinery. */
    private static boolean opaque(Object o) {
        if (o instanceof HolderSet.Named<?> || o instanceof TagKey<?> || o instanceof Registry<?> || o instanceof HolderLookup<?>
                || o instanceof HolderLookup.Provider || o instanceof HolderOwner<?> || o instanceof Level || o instanceof MinecraftServer)
            return true;
        String n = o.getClass().getName();
        if (n.startsWith("net.minecraft.") || n.startsWith("net.neoforged.")) {
            // Open only recipe data: recipe classes, ingredients, direct holder sets and records (stacks are leaves).
            return !(n.startsWith("net.minecraft.world.item.crafting.") || n.startsWith("net.neoforged.neoforge.common.crafting.")
                    || o instanceof HolderSet.Direct<?> || o.getClass().isRecord());
        }
        return false;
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
