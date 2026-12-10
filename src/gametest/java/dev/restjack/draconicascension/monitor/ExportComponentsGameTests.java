package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Issue #226: the screen export draws at the title screen, where fluids have no data components bound, and the four
 * Rift Tank shots failed in {@code new FluidStack(...)} ("Components not bound yet"). This test puts every fluid back
 * in that state, runs {@link ExportComponents#bindMissing()} (what the export runs before its shots), and builds the
 * stacks the tank shots draw (water and lava) and one of every other fluid. It puts the real components back after.
 */
public final class ExportComponentsGameTests {
    private ExportComponentsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("screen_export_tank_fluid_stacks", DAGameTests.AIR_5x4x5, 20, ExportComponentsGameTests::tankFluids));
    }

    static void tankFluids(GameTestHelper h) {
        Map<Holder.Reference<Fluid>, DataComponentMap> saved = new IdentityHashMap<>();
        BuiltInRegistries.FLUID.listElements().forEach(ref -> saved.put(ref, ref.components()));
        try {
            saved.keySet().forEach(ref -> ref.bindComponents(null)); // as at the title screen
            h.assertTrue(!canBuild(Fluids.WATER), "the title-screen state should break new FluidStack (test setup)");

            int bound = ExportComponents.bindMissing();
            h.assertTrue(bound == saved.size(), "bindMissing bound " + bound + " entries, expected the " + saved.size() + " fluids only");
            for (Fluid f : new Fluid[]{Fluids.WATER, Fluids.LAVA})
                h.assertTrue(canBuild(f), "a Rift Tank shot cannot build its " + BuiltInRegistries.FLUID.getKey(f) + " stack");
            for (var ref : saved.keySet())
                h.assertTrue(canBuild(ref.value()), "cannot build a stack of " + ref.key().identifier());
        } finally {
            saved.forEach(Holder.Reference::bindComponents);
        }
        h.succeed();
    }

    private static boolean canBuild(Fluid f) {
        try {
            new FluidStack(f, 1_000).getAmount();
            return true;
        } catch (NullPointerException e) {
            return false;
        }
    }
}
