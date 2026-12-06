package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;
import java.util.Set;

/**
 * Which loaded recipes give a free way to Chaos Essence (pure; no Minecraft types, so it is unit tested).
 * <p>
 * Mystical Automation's Farmer builds a recipe for every resource crop at load time (through Cucumber's
 * {@code RecipeManagerLoadingEvent}), and other mods may copy crops the same way. Only DA's own recipes may take Chaos
 * Seeds or make Chaos Essence, so any other recipe that mentions Chaos Seeds, or has Chaos Essence under an output-like
 * key, is removed after the recipes load ({@link ChaosRecipeReload}).
 */
public final class ChaosRecipeFilter {
    private ChaosRecipeFilter() {}

    public static final String OUR_NAMESPACE = "draconicascension";
    public static final String SEEDS = "mysticalagriculture:chaos_seeds";
    public static final String ESSENCE = "mysticalagriculture:chaos_essence";
    /** Mystical Automation's Farmer recipe type, used only when a recipe can't be read as JSON. */
    public static final String FARMER_TYPE = "mysticalautomation:farmer";
    /** Keys whose contents are a recipe's products. */
    public static final Set<String> OUTPUT_KEYS = Set.of("result", "results", "output", "outputs", "drops");

    /**
     * Runs one recipe write; null (with the reason in {@code error[0]}) when it throws. A StackOverflowError is caught
     * too: without registry context a registry value is written inline, and some mod data refers back to itself, so the
     * write never ends (FTB Evolution 2 server, 2026-12-05: "Failed to load datapacks", fixed in 1.8.1).
     */
    static <R> R guarded(java.util.function.Supplier<R> write, String[] error) {
        try {
            return write.get();
        } catch (RuntimeException | StackOverflowError ex) {
            if (error != null) error[0] = shorten(ex.toString());
            return null;
        }
    }

    static String shorten(String s) {
        return s == null ? "" : s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }

    /**
     * @param recipeId the recipe's id ({@code namespace:path})
     * @param typeId   the recipe type's id
     * @param json     the recipe encoded as JSON, or null when it could not be encoded
     * @return true when the recipe must be removed
     */
    public static boolean shouldRemove(String recipeId, String typeId, JsonElement json) {
        if (recipeId == null || recipeId.startsWith(OUR_NAMESPACE + ":")) return false;
        if (json == null) {
            // Can't read it: only drop a Farmer recipe whose id names the chaos crop.
            return FARMER_TYPE.equals(typeId) && recipeId.substring(recipeId.indexOf(':') + 1).contains("chaos");
        }
        return mentions(json, SEEDS) || outputs(json, ESSENCE, false);
    }

    /** True when any string anywhere in {@code e} (a value or a key) equals {@code id}. */
    static boolean mentions(JsonElement e, String id) {
        if (e == null || e.isJsonNull()) return false;
        if (e.isJsonPrimitive()) return e.getAsJsonPrimitive().isString() && id.equals(e.getAsString());
        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) if (mentions(c, id)) return true;
            return false;
        }
        for (Map.Entry<String, JsonElement> en : e.getAsJsonObject().entrySet()) {
            if (id.equals(en.getKey()) || mentions(en.getValue(), id)) return true;
        }
        return false;
    }

    /** True when {@code id} appears inside any output-like key's value (at any depth). */
    static boolean outputs(JsonElement e, String id, boolean inOutput) {
        if (e == null || e.isJsonNull()) return false;
        if (inOutput) return mentions(e, id);
        if (e.isJsonPrimitive()) return false;
        if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) if (outputs(c, id, false)) return true;
            return false;
        }
        JsonObject o = e.getAsJsonObject();
        for (Map.Entry<String, JsonElement> en : o.entrySet()) {
            if (outputs(en.getValue(), id, OUTPUT_KEYS.contains(en.getKey()))) return true;
        }
        return false;
    }
}
