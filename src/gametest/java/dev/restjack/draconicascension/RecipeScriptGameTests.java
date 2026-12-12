package dev.restjack.draconicascension;

import com.brandon3055.draconicevolution.api.crafting.IFusionRecipe;
import com.brandon3055.draconicevolution.init.DEContent;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.restjack.draconicascension.fusion.FusionStatus;
import dev.restjack.draconicascension.fusion.TileFusionConductor;
import dev.restjack.draconicascension.generator.CompactGenerators;
import dev.restjack.draconicascension.weave.Weave;
import dev.restjack.draconicascension.weave.WeaveDesignCopyRecipe;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #459: pack makers change DA recipes with a datapack or a KubeJS {@code event.custom(...)} script. The GameTest server
 * loads a datapack of its own ({@code src/gametest/resources/dagametest_pack}, always on, on top) that does what a pack
 * maker would: it replaces the Fusion Conductor's fusion recipe with a cheap one, removes the Wyvern Rift Tank recipe
 * (a {@code neoforge:never} condition, the datapack way to remove a recipe) and adds a recipe of DA's own type from the
 * bare JSON {@code event.custom} would send.
 * <ul>
 * <li>The Fusion Conductor (the DA machine that runs fusion recipes) finds the replaced recipe and plans a craft with
 * it: it gets as far as counting injectors.</li>
 * <li>A Fusion Conductor still locked to the removed recipe (an old save) stays idle: "No recipe", nothing taken.</li>
 * <li>DA's own recipe type and data map read from plain JSON, and the added recipe works in a crafting grid.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MODID)
public final class RecipeScriptGameTests {
    private RecipeScriptGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("recipe_script_conductor_override", DAGameTests.AIR_5x4x5, 100, RecipeScriptGameTests::conductorOverride),
                new DAGameTests.Test("recipe_script_conductor_removed", DAGameTests.AIR_5x4x5, 100, RecipeScriptGameTests::conductorRemoved),
                new DAGameTests.Test("recipe_script_custom_json", DAGameTests.AIR_5x4x5, 20, RecipeScriptGameTests::customJson));
    }

    /** The test datapack: always on, above DA's own data, so its files replace DA's. */
    @SubscribeEvent
    static void packs(AddPackFindersEvent e) {
        e.addPackFinders(Identifier.fromNamespaceAndPath(MODID, "dagametest_pack"), PackType.SERVER_DATA,
                Component.literal("DA GameTest recipes"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private static final BlockPos CORE = new BlockPos(2, 1, 2);
    private static final Identifier CONDUCTOR_RECIPE = Identifier.fromNamespaceAndPath(MODID, "machines/fusion_conductor");
    private static final Identifier REMOVED_RECIPE = Identifier.fromNamespaceAndPath(MODID, "rift_tank/wyvern_rift_tank");
    private static final Identifier CUSTOM_RECIPE = Identifier.fromNamespaceAndPath(MODID, "dagametest/weave_copy_custom");

    private static Optional<RecipeHolder<?>> recipe(GameTestHelper h, Identifier id) {
        return h.getLevel().getServer().getRecipeManager().getRecipes().stream().filter(r -> r.id().identifier().equals(id)).findFirst();
    }

    private static TileFusionConductor conductorOnCore(GameTestHelper h) {
        h.setBlock(CORE, DEContent.CRAFTING_CORE.get());
        h.setBlock(CORE.above(), DAContent.FUSION_CONDUCTOR.get());
        return h.getBlockEntity(CORE.above(), TileFusionConductor.class);
    }

    private static String statusKey(TileFusionConductor t) {
        Component s = t.status.get();
        return s != null && s.getContents() instanceof TranslatableContents tc ? tc.getKey() : "";
    }

    private static ItemStack item(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
    }

    /** The replaced Fusion Conductor recipe (dirt + cobblestone) is the one the machine sees and plans with. */
    static void conductorOverride(GameTestHelper h) {
        var holder = recipe(h, CONDUCTOR_RECIPE);
        h.assertTrue(holder.isPresent() && holder.get().value() instanceof IFusionRecipe, "the datapack's conductor recipe loaded");
        IFusionRecipe r = (IFusionRecipe) holder.get().value();
        h.assertTrue(r.getCatalyst().test(new ItemStack(Items.DIRT)), "the replaced recipe's catalyst is dirt");
        h.assertTrue(!r.getCatalyst().test(item("draconicevolution:wyvern_relay_crystal", 1)), "DA's own recipe is gone");

        TileFusionConductor t = conductorOnCore(h);
        t.setLock(CONDUCTOR_RECIPE);
        h.assertValueEqual(t.recipeLock.get(), CONDUCTOR_RECIPE, "the conductor takes a lock on the replaced recipe");
        h.assertTrue(t.acceptsInput(new ItemStack(Items.DIRT)) && t.acceptsInput(new ItemStack(Items.COBBLESTONE)), "its input filter follows the new recipe");
        h.assertTrue(!t.acceptsInput(item("draconicevolution:wyvern_relay_crystal", 1)), "and not the old one");
        t.itemHandler.setStackInSlot(0, new ItemStack(Items.DIRT));
        t.itemHandler.setStackInSlot(1, new ItemStack(Items.COBBLESTONE));
        // No injectors around the core: with every item of the new recipe in place, the plan stops at the injector count.
        h.succeedWhen(() -> h.assertValueEqual(statusKey(t), FusionStatus.PREFIX + "injectors", "the conductor planned the new recipe"));
    }

    /** A conductor locked to a recipe a datapack removed stays idle: no error, nothing taken, "No recipe". */
    static void conductorRemoved(GameTestHelper h) {
        h.assertTrue(recipe(h, REMOVED_RECIPE).isEmpty(), "the datapack removed the Wyvern Rift Tank recipe");
        TileFusionConductor t = conductorOnCore(h);
        t.setLock(REMOVED_RECIPE);
        h.assertTrue(t.recipeLock.get() == null, "a lock on a missing recipe is refused");
        t.recipeLock.set(REMOVED_RECIPE); // as an old save holds it
        h.assertTrue(t.lockedRecipe() == null, "the old lock finds no recipe");
        List<ItemStack> in = List.of(item("draconicascension:drake_rift_tank", 1), item("draconicevolution:wyvern_core", 1), new ItemStack(Items.ENDER_PEARL, 2));
        for (int i = 0; i < in.size(); i++) t.itemHandler.setStackInSlot(i, in.get(i).copy());
        t.acceptsInput(new ItemStack(Items.ENDER_PEARL)); // the input filter falls back to "any fusion item", no error
        h.succeedWhen(() -> {
            h.assertValueEqual(statusKey(t), FusionStatus.PREFIX + "no_recipe", "idle with No recipe");
            for (int i = 0; i < in.size(); i++)
                h.assertTrue(ItemStack.matches(t.itemHandler.getStackInSlot(i), in.get(i)), "input " + i + " untouched");
            var core = t.getCore();
            h.assertTrue(core != null && core.getCatalystStack().isEmpty() && !core.isCrafting(), "nothing loaded on the core");
        });
    }

    /** DA's own recipe type and data map from plain JSON (what event.custom and a datapack send), and the added recipe works. */
    static void customJson(GameTestHelper h) {
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonElement json = JsonParser.parseString("{\"type\":\"draconicascension:weave_design_copy\"}");
        Recipe<?> parsed = Recipe.CODEC.parse(ops, json).getOrThrow();
        h.assertTrue(parsed instanceof WeaveDesignCopyRecipe, "the JSON reads as the copy recipe");
        JsonElement back = Recipe.CODEC.encodeStart(ops, parsed).getOrThrow();
        h.assertValueEqual(back, json, "and writes back the same JSON");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        Recipe.STREAM_CODEC.encode(buf, parsed);
        h.assertTrue(Recipe.STREAM_CODEC.decode(buf) instanceof WeaveDesignCopyRecipe, "it syncs to clients");

        var fuel = CompactGenerators.FluidFuel.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"burn_ticks_per_mb\":40}")).getOrThrow();
        h.assertValueEqual(fuel.burnTicksPerMb(), 40, "a fluid fuel entry reads from JSON");
        h.assertTrue(CompactGenerators.FluidFuel.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"burn_ticks_per_mb\":-1}")).isError(), "a bad value is refused, not loaded");

        var added = recipe(h, CUSTOM_RECIPE);
        h.assertTrue(added.isPresent() && added.get().value() instanceof WeaveDesignCopyRecipe, "the datapack's added copy recipe loaded");
        ItemStack src = new ItemStack(Weave.DESIGN_CARD.get());
        CompoundTag d = new CompoundTag();
        d.putInt("v", dev.restjack.draconicascension.weave.WeaveDesign.VERSION);
        d.putString("dn", "Smelter");
        src.set(Weave.DESIGN.get(), CustomData.of(d));
        CraftingInput grid = CraftingInput.of(2, 1, new ArrayList<>(List.of(src, new ItemStack(Weave.DESIGN_CARD.get()))));
        var found = h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, h.getLevel());
        h.assertTrue(found.isPresent() && found.get().value() instanceof WeaveDesignCopyRecipe, "a crafting grid finds it");
        h.succeed();
    }
}
