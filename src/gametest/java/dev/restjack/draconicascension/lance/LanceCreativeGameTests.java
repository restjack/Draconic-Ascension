package dev.restjack.draconicascension.lance;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.lance.LanceGameTests.aim;
import static dev.restjack.draconicascension.lance.LanceGameTests.pig;
import static dev.restjack.draconicascension.lance.LanceGameTests.shooter;
import static dev.restjack.draconicascension.lance.LanceGameTests.u;

/**
 * #428: the Creative Chaos Lance, in the same 20-block room as {@link LanceGameTests}. A survival player fires it with
 * no charge at all (it costs nothing and stays empty; no charge bar, no energy store for chargers); with the default
 * config it has no wait (two shots in one tick); it hits with its own numbers and pierces more than the Chaotic lance;
 * no recipe makes it.
 */
public final class LanceCreativeGameTests {
    private LanceCreativeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("lance_creative_fires_empty", DAGameTests.AIR_20x4x5, 40, LanceCreativeGameTests::firesEmpty),
                new DAGameTests.Test("lance_creative_no_wait", DAGameTests.AIR_20x4x5, 40, LanceCreativeGameTests::noWait),
                new DAGameTests.Test("lance_creative_pierce", DAGameTests.AIR_20x4x5, 40, LanceCreativeGameTests::pierce),
                new DAGameTests.Test("lance_creative_no_recipe", DAGameTests.AIR_5x4x5, 20, LanceCreativeGameTests::noRecipe));
    }

    static LanceMath.Stats stats() {
        return LanceMath.creative(u(), LanceConfig.creative());
    }

    /** A survival player with the Creative lance in the main hand. */
    static FakePlayer survival(GameTestHelper h, ItemStack stack) {
        FakePlayer p = shooter(h, stack);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    /** No charge at all, in survival: it fires, hits for its own damage, and takes nothing (it stays empty). */
    static void firesEmpty(GameTestHelper h) {
        ItemStack stack = new ItemStack(ChaosLances.CREATIVE.get());
        stack.set(ChaosLances.OP.get(), 0L);
        h.assertTrue(stack.getItem() instanceof ChaosLanceItem l && l.creative, "the Creative lance");
        FakePlayer p = survival(h, stack);
        h.assertTrue(!p.getAbilities().instabuild, "a survival player (not free by creative mode)");
        Pig pig = pig(h, 8);
        aim(p, pig);
        float before = pig.getHealth();
        ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
        h.assertValueEqual(shot.result(), ChaosLanceItem.Result.FIRED, "fired with no charge");
        h.assertValueEqual(shot.hits(), 1, "one hit");
        h.assertTrue(stats().damage() >= before, "the test needs its damage to finish a pig");
        h.assertTrue(!pig.isAlive() || pig.getHealth() <= 0, "the pig took the Creative damage");
        h.assertValueEqual(LanceEnergy.stored(stack), 0L, "still empty: the shot cost nothing");
        h.assertValueEqual(stats().cost(), 0L, "no energy a shot");
        h.assertTrue(!stack.getItem().isBarVisible(stack), "no charge bar");
        h.assertTrue(!EnergyUtils.isEnergyItem(stack), "no energy store, so chargers leave it alone");
        h.succeed();
    }

    /** The default config has no wait: a second pull in the same tick fires too, and the hotbar shows no cooldown. */
    static void noWait(GameTestHelper h) {
        h.assertValueEqual(stats().cooldown(), 0, "the test needs the default wait (none)");
        ItemStack stack = new ItemStack(ChaosLances.CREATIVE.get());
        FakePlayer p = survival(h, stack);
        Pig pig = pig(h, 8);
        aim(p, pig);
        h.assertValueEqual(ChaosLanceItem.fire(p, stack).result(), ChaosLanceItem.Result.FIRED, "first shot");
        h.assertValueEqual(ChaosLanceItem.fire(p, stack).result(), ChaosLanceItem.Result.FIRED, "second shot in the same tick");
        h.assertTrue(!p.getCooldowns().isOnCooldown(stack), "no hotbar cooldown");
        h.succeed();
    }

    /** Five pigs in a line: the Chaotic lance hits 4, the Creative one all 5 (it pierces 8). */
    static void pierce(GameTestHelper h) {
        h.assertTrue(stats().pierce() > 5 && LanceMath.pierce(u(), LanceMath.CHAOTIC) < 5, "the test needs the default targets");
        ItemStack stack = new ItemStack(ChaosLances.CREATIVE.get());
        FakePlayer p = survival(h, stack);
        List<Pig> pigs = new ArrayList<>();
        for (int x = 3; x <= 15; x += 3) pigs.add(pig(h, x));
        aim(p, pigs.getLast());
        ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
        h.assertValueEqual(shot.hits(), 5, "five hits");
        for (Pig pig : pigs) h.assertTrue(!pig.isAlive() || pig.getHealth() <= 0, "every pig in the line was hit");
        h.succeed();
    }

    /** No recipe on the server makes it (each recipe written out by its own codec; its id too). */
    static void noRecipe(GameTestHelper h) {
        String id = "draconicascension:creative_chaos_lance";
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<String> makers = new ArrayList<>();
        int read = 0;
        for (RecipeHolder<?> holder : h.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (holder.id().identifier().toString().contains("creative_chaos_lance")) makers.add(holder.id().identifier().toString());
            JsonElement json;
            try {
                json = Recipe.CODEC.encodeStart(ops, holder.value()).result().orElse(null);
            } catch (RuntimeException e) {
                json = null; // a codec that can't write this recipe: its id was checked
            }
            if (json == null) continue;
            read++;
            if (json.toString().contains(id)) makers.add(holder.id().identifier().toString());
        }
        h.assertTrue(read > 0, "recipes were read");
        h.assertTrue(makers.isEmpty(), "recipes naming the Creative lance: " + makers);
        h.succeed();
    }
}
