package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryModuleGameTests.runToEnd;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.chest;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.put;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.quarry;

/**
 * #516: the Crystal Quarry makes liquids solid before it mines them. A lake freezes to packed ice (no drop without Silk
 * Touch), a waterlogged block is drained, lava sources turn to obsidian and flowing lava to cobblestone, nothing is
 * left to pour into the pit; liquid outside the area is never touched, and an edge spot with liquid outside is sealed
 * (or, with Safe Edges, kept). Lava to Power and Liquid Void keep priority; each liquid made solid costs the config's
 * percent of a block; Drain only clears the liquid and mines nothing else. Numbers go on each test's own block
 * ({@link QuarryTile#testEffects}, {@link QuarryTile#testCosts}), never in the shared config. Ores only freezes nothing.
 */
public final class QuarryLiquidGameTests {
    private QuarryLiquidGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_liquid_lake", box, 200, QuarryLiquidGameTests::lake),
                new DAGameTests.Test("quarry_liquid_lava", box, 200, QuarryLiquidGameTests::lava),
                new DAGameTests.Test("quarry_liquid_outside", box, 200, QuarryLiquidGameTests::outside),
                new DAGameTests.Test("quarry_liquid_safe_edges", box, 200, QuarryLiquidGameTests::safeEdges),
                new DAGameTests.Test("quarry_liquid_priority", box, 200, QuarryLiquidGameTests::priority),
                new DAGameTests.Test("quarry_liquid_cost", box, 200, QuarryLiquidGameTests::cost),
                new DAGameTests.Test("quarry_liquid_silk", box, 200, QuarryLiquidGameTests::silk),
                new DAGameTests.Test("quarry_liquid_drain_only", box, 200, QuarryLiquidGameTests::drainOnly),
                new DAGameTests.Test("quarry_liquid_ores_only", box, 200, QuarryLiquidGameTests::oresOnly));
    }

    /** A quarry of {@code tier} (fast, full of power, the default module costs and effects) with a chest, F dirt at y 1 to 2. */
    static QuarryTile dirtSite(GameTestHelper h, Site s, int tier) {
        floor(h);
        fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = quarry(h, s, tier, 400);
        t.testEffects = QuarryModules.Effects.DEFAULT;
        return t;
    }

    /** Asserts no fluid at all in F from (x0, z0) to (x1, z1), y 1 to 3. */
    static void noFluid(GameTestHelper h, Site s, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = 1; y <= 3; y++)
                    h.assertTrue(h.getBlockState(s.inF(x, y, z)).getFluidState().isEmpty(), "liquid left at " + x + ", " + y + ", " + z);
    }

    static boolean waterSource(GameTestHelper h, BlockPos p) {
        var f = h.getBlockState(p).getFluidState();
        return f.isSource() && f.is(FluidTags.WATER);
    }

    /** One block's cost for a quarry in F's next chunk ({@code tier}, no modules). */
    static long each(QuarryTile t, int tier) {
        return QuarryMath.cost(t.testTuning, tier, 1);
    }

    /**
     * Drake, a 10 x 10 box two high with a 4 x 4 lake on top and a waterlogged slab under it: the lake freezes to packed ice
     * and is mined (no ice in the chest), the slab is drained and mined; no water is left and none flowed into the pit;
     * each liquid made solid cost one block at the default 100%.
     */
    static void lake(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        for (int x = 4; x <= 7; x++)
            for (int z = 4; z <= 7; z++) h.setBlock(s.inF(x, 2, z), Blocks.WATER);
        h.setBlock(s.inF(5, 1, 5), Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true)
                .setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM));
        boxInF(h, t, s, 2, 1, 2, 11, 2, 11);
        long full = t.energy.getOPStored(), c = each(t, QuarryMath.DRAKE);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(40) // anything left would flow by now
                .thenExecute(() -> {
                    h.assertValueEqual(t.testSolid, 16, "sixteen water frozen");
                    h.assertValueEqual(t.testDrained, 1, "the slab drained");
                    h.assertValueEqual(t.mined.get(), 200L, "the whole box mined, ice too");
                    noFluid(h, s, 0, 0, 15, 15);
                    for (int x = 2; x <= 11; x++)
                        for (int z = 2; z <= 11; z++)
                            for (int y = 1; y <= 2; y++) h.assertTrue(h.getBlockState(s.inF(x, y, z)).isAir(), "the pit is empty at " + x + ", " + y + ", " + z);
                    h.assertValueEqual(countIn(h, chest(s), Items.PACKED_ICE) + countIn(h, chest(s), Items.ICE), 0, "no ice without Silk Touch");
                    h.assertValueEqual(countIn(h, chest(s), Items.STONE_SLAB), 1, "the slab");
                    h.assertValueEqual(countIn(h, chest(s), Items.DIRT), 200 - 17, "the dirt");
                    h.assertValueEqual(t.energy.getOPStored(), full - 217 * c, "200 blocks and 17 liquids at one block each");
                })
                .thenSucceed();
    }

    /** Drake, three lava sources and one flowing lava: obsidian x3 and cobblestone x1 in the chest, no lava left. */
    static void lava(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        for (int x = 4; x <= 6; x++) h.setBlock(s.inF(x, 2, 5), Blocks.LAVA);
        h.setBlock(s.inF(7, 2, 5), Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 2));
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testSolid, 4, "four lava made solid");
            h.assertValueEqual(countIn(h, chest(s), Items.OBSIDIAN), 3, "obsidian from the sources");
            h.assertValueEqual(countIn(h, chest(s), Items.COBBLESTONE), 1, "cobblestone from the flowing lava");
            noFluid(h, s, 0, 0, 15, 15);
        });
    }

    /**
     * Drake, no Safe Edges: water outside the box (one right at its edge, one further off) is never touched; the edge spot
     * next to it is mined and sealed with packed ice, so no water gets into the pit.
     */
    static void outside(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        h.setBlock(s.inF(10, 2, 5), Blocks.WATER);
        h.setBlock(s.inF(12, 2, 5), Blocks.WATER);
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertTrue(waterSource(h, s.inF(10, 2, 5)), "the water at the edge is untouched");
                    h.assertTrue(waterSource(h, s.inF(12, 2, 5)), "the water further off is untouched");
                    h.assertBlockPresent(Blocks.PACKED_ICE, s.inF(9, 2, 5));
                    h.assertValueEqual(t.testSealed, 1, "one edge spot sealed");
                    h.assertValueEqual(t.testSolid, 0, "no liquid inside to freeze");
                    h.assertValueEqual(t.mined.get(), 80L, "the whole box mined");
                    noFluid(h, s, 2, 3, 9, 7);
                })
                .thenSucceed();
    }

    /** Drake, Safe Edges: water on the box's edge, with more water just outside, is frozen and kept as the wall. */
    static void safeEdges(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        h.setBlock(s.inF(9, 2, 5), Blocks.WATER);
        h.setBlock(s.inF(10, 2, 5), Blocks.WATER);
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        put(h, t, QuarryModules.Kind.SAFE_EDGES);
        runToEnd(h, t, () -> {
            h.assertBlockPresent(Blocks.PACKED_ICE, s.inF(9, 2, 5));
            h.assertTrue(waterSource(h, s.inF(10, 2, 5)), "the water outside is untouched");
            h.assertValueEqual(t.testSolid, 1, "one frozen");
            h.assertTrue(t.testEdgeKept >= 1, "kept as the wall");
            h.assertValueEqual(t.testSealed, 0, "Safe Edges keeps, it doesn't seal");
            noFluid(h, s, 2, 3, 9, 7);
        });
    }

    /** Draconic with Lava to Power and Liquid Void: lava sources go to power, water is cleared; nothing is made solid. */
    static void priority(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRACONIC);
        for (int x = 3; x <= 4; x++) h.setBlock(s.inF(x, 2, 5), Blocks.WATER);
        for (int x = 6; x <= 7; x++) h.setBlock(s.inF(x, 2, 5), Blocks.LAVA);
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        put(h, t, QuarryModules.Kind.LAVA_POWER);
        QuarryModuleGameTests.put(h, t, "item_drake_laser_liquid_void");
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testLava, 2, "two lava sources pumped to power");
            h.assertValueEqual(t.testVoided, 2, "two water cleared by Liquid Void");
            h.assertValueEqual(t.testSolid, 0, "nothing made solid");
            h.assertValueEqual(countIn(h, chest(s), Items.OBSIDIAN), 0, "no obsidian");
            noFluid(h, s, 2, 3, 9, 7);
        });
    }

    /** Drake, the cost set to 50% on this block: four water cost half a block each to freeze, and one block each to mine. */
    static void cost(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        t.testEffects = QuarryModules.Effects.DEFAULT.withSolidify(50);
        for (int x = 2; x <= 5; x++) h.setBlock(s.inF(x, 2, 5), Blocks.WATER);
        boxInF(h, t, s, 2, 2, 5, 5, 2, 5);
        long full = t.energy.getOPStored(), c = each(t, QuarryMath.DRAKE);
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testSolid, 4, "four frozen");
            h.assertValueEqual(t.mined.get(), 4L, "four mined");
            h.assertValueEqual(t.energy.getOPStored(), full - 4 * c - 4 * QuarryMath.solidifyCost(c, 50), "a block each and half a block each");
        });
    }

    /** Drake with Silk Touch: the frozen water comes out as packed ice. */
    static void silk(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        for (int x = 3; x <= 4; x++) h.setBlock(s.inF(x, 2, 5), Blocks.WATER);
        boxInF(h, t, s, 2, 2, 3, 9, 2, 7);
        QuarryModuleGameTests.put(h, t, "item_drake_laser_silk");
        runToEnd(h, t, () -> h.assertValueEqual(countIn(h, chest(s), Items.PACKED_ICE), 2, "two packed ice with Silk Touch"));
    }

    /**
     * Drake, Drain only: refused without Liquid Void; with it, the water and lava in the box are cleared and not one block
     * of dirt is mined. Ores only goes off when Drain only goes on.
     */
    static void drainOnly(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        for (int x = 3; x <= 4; x++) h.setBlock(s.inF(x, 2, 5), Blocks.WATER);
        h.setBlock(s.inF(7, 2, 5), Blocks.LAVA);
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        h.assertValueEqual(t.setInfo(null, QuarryTile.INFO_DRAIN, true), "drain_needs_void", "needs Liquid Void");
        h.assertTrue(!t.drainOnly.get(), "still off");
        ok(h, t.setInfo(null, QuarryTile.INFO_ORES, true), "Ores only on");
        QuarryModuleGameTests.put(h, t, "item_drake_laser_liquid_void");
        ok(h, t.setInfo(null, QuarryTile.INFO_DRAIN, true), "Drain only on");
        h.assertTrue(t.drainOnly.get() && !t.oresOnly.get(), "Drain only on, Ores only off");
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testVoided, 3, "three liquids cleared");
            h.assertValueEqual(t.mined.get(), 0L, "nothing mined");
            h.assertValueEqual(countIn(h, chest(s), Items.DIRT), 0, "no dirt dug");
            int dirt = 0;
            for (int x = 2; x <= 9; x++)
                for (int z = 3; z <= 7; z++)
                    for (int y = 1; y <= 2; y++) if (h.getBlockState(s.inF(x, y, z)).is(Blocks.DIRT)) dirt++;
            h.assertValueEqual(dirt, 80 - 3, "the dirt stays");
            noFluid(h, s, 2, 3, 9, 7);
        });
    }

    /** Drake, Ores only: no pit is dug, so the water stays as it is (nothing frozen, no ice left in the ground). */
    static void oresOnly(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = dirtSite(h, s, QuarryMath.DRAKE);
        h.setBlock(s.inF(4, 2, 5), Blocks.WATER);
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        ok(h, t.setInfo(null, QuarryTile.INFO_ORES, true), "Ores only on");
        runToEnd(h, t, () -> {
            h.assertTrue(waterSource(h, s.inF(4, 2, 5)), "the water stays");
            h.assertValueEqual(t.testSolid, 0, "nothing frozen");
            h.assertValueEqual(t.mined.get(), 0L, "no ores, nothing mined");
        });
    }
}
