package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Chaos recipe filter GameTest (job 22, part C, run 3). The fixtures are recipes in the {@code dagametest} namespace
 * (src/gametest/resources/data/dagametest/recipe), loaded with the real datapacks, so {@link ChaosRecipeReload} has
 * already run on them (and swapped {@code RecipeManager.recipes}) when the test starts.
 * <p>
 * The {@code unwritable_*} fixtures use a test-only recipe type whose codec reads but can't write, so the filter can't
 * get a data form and falls back to the field scan ({@link ChaosObjectScan}).
 */
@EventBusSubscriber(modid = MODID)
public final class ChaosFilterGameTests {
    private ChaosFilterGameTests() {}

    static final String NS = "dagametest";

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("chaos_recipe_filter", DAGameTests.AIR_5x4x5, 20, ChaosFilterGameTests::filter));
    }

    // ------------------------------------------------------------------ the test-only "no data form" recipe type

    /** A recipe whose codec reads {@code result} and {@code inputs} but refuses to write (like some mods' types). */
    record UnwritableRecipe(ItemStackTemplate result, List<ItemStackTemplate> inputs) implements Recipe<RecipeInput> {
        static final MapCodec<UnwritableRecipe> READ = RecordCodecBuilder.mapCodec(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(UnwritableRecipe::result),
                ItemStackTemplate.CODEC.listOf().optionalFieldOf("inputs", List.of()).forGetter(UnwritableRecipe::inputs)
        ).apply(i, UnwritableRecipe::new));
        static final MapCodec<UnwritableRecipe> CODEC = READ.flatXmap(DataResult::success,
                r -> DataResult.error(() -> "gametest recipe can't be written"));
        static final StreamCodec<RegistryFriendlyByteBuf, UnwritableRecipe> STREAM = StreamCodec.of(
                (buf, r) -> { throw new UnsupportedOperationException("gametest recipe is never sent"); },
                buf -> { throw new UnsupportedOperationException("gametest recipe is never sent"); });
        static final RecipeSerializer<UnwritableRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM);
        static final RecipeType<UnwritableRecipe> TYPE = RecipeType.simple(Identifier.fromNamespaceAndPath(MODID, "gametest_unwritable"));

        @Override public boolean matches(RecipeInput input, Level level) { return false; }
        @Override public ItemStack assemble(RecipeInput input) { return result.create(); }
        @Override public boolean showNotification() { return false; }
        @Override public String group() { return ""; }
        @Override public RecipeSerializer<UnwritableRecipe> getSerializer() { return SERIALIZER; }
        @Override public RecipeType<UnwritableRecipe> getType() { return TYPE; }
        @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
        @Override public List<RecipeDisplay> display() { return List.of(); } // no display: the filter must scan the fields
        @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        Identifier id = Identifier.fromNamespaceAndPath(MODID, "gametest_unwritable");
        event.register(Registries.RECIPE_TYPE, helper -> helper.register(id, UnwritableRecipe.TYPE));
        event.register(Registries.RECIPE_SERIALIZER, helper -> helper.register(id, UnwritableRecipe.SERIALIZER));
    }

    // ------------------------------------------------------------------ the test

    static ResourceKey<Recipe<?>> key(String namespace, String path) {
        return ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(namespace, path));
    }

    static void filter(GameTestHelper h) {
        RecipeManager rm = h.getLevel().getServer().getRecipeManager();
        List<String> wrong = new ArrayList<>();

        // removed: another namespace makes Chaos Essence or Seeds, or takes Chaos Seeds
        for (String p : List.of("makes_chaos_essence", "makes_chaos_seeds", "unwritable_makes_essence", "unwritable_takes_seeds"))
            if (rm.byKey(key(NS, p)).isPresent()) wrong.add(NS + ":" + p + " should be removed");
        // kept: Chaos Essence only as an input, and a plain control recipe
        for (String p : List.of("uses_chaos_essence", "control", "unwritable_uses_essence"))
            if (rm.byKey(key(NS, p)).isEmpty()) wrong.add(NS + ":" + p + " should be kept");
        // the kept unwritable fixture really is the test type (so the removed ones were loaded too, not just broken)
        rm.byKey(key(NS, "unwritable_uses_essence")).ifPresent(r -> {
            if (!(r.value() instanceof UnwritableRecipe)) wrong.add("unwritable_uses_essence is not the test recipe type");
            else if (Recipe.CODEC.encodeStart(JsonOps.INSTANCE, r.value()).result().isPresent())
                wrong.add("the test recipe type can be written, so the field scan was not used");
        });
        // DA's own chaos recipes stay (the ones whose mods are loaded here: MA + DE)
        for (String p : List.of("chaos_crop/chaos_fragment_from_essence"))
            if (rm.byKey(key(MODID, p)).isEmpty()) wrong.add(MODID + ":" + p + " (DA's own) should be kept");

        // and no recipe outside DA makes a chaos item, by its data form or its recipe-book result
        var lookup = h.getLevel().registryAccess();
        var ops = lookup.createSerializationContext(JsonOps.INSTANCE);
        ContextMap ctx = new ContextMap.Builder().withParameter(SlotDisplayContext.REGISTRIES, lookup).create(SlotDisplayContext.CONTEXT);
        int checked = 0;
        for (RecipeHolder<?> holder : rm.getRecipes()) {
            String id = holder.id().identifier().toString();
            if (id.startsWith(MODID + ":")) continue;
            checked++;
            Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
            JsonElement json = Recipe.CODEC.encodeStart(ops, holder.value()).result().orElse(null);
            if (json != null && ChaosRecipeFilter.shouldRemove(id, type == null ? "" : type.toString(), json))
                wrong.add(id + " still gives a chaos item (data form)");
            try {
                for (RecipeDisplay d : holder.value().display())
                    for (ItemStack s : d.result().resolveForStacks(ctx)) {
                        String item = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
                        if (ChaosRecipeFilter.ESSENCE.equals(item) || ChaosRecipeFilter.SEEDS.equals(item))
                            wrong.add(id + " still shows " + item + " as its result");
                    }
            } catch (RuntimeException ignored) {
                // a display that needs a level; the data form check above still ran
            }
        }
        h.assertTrue(checked > 100, "only " + checked + " recipes outside DA were loaded; the datapacks did not load as expected");
        h.assertTrue(wrong.isEmpty(), "Chaos recipe filter: " + String.join("; ", wrong));
        h.succeed();
    }
}
