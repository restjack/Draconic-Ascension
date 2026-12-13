package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.VaultStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;

/**
 * #478: Restore's preview. The preview is the fill run dry ({@link LaserDrillRestore#preview}) and the items counted as
 * the fill's supply takes them ({@link RestorePlan#plan}), so what it says is what a fill then puts down: block by block
 * kind, and the spots short of an item. Each test has its own player, seed copy and limits (tests run side by side; no
 * global config is changed).
 */
public final class LaserRestorePreviewGameTests {
    private LaserRestorePreviewGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_restore_preview_matches_fill", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::matchesFill),
                new DAGameTests.Test("laser_restore_preview_short", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::shortOfBlocks),
                new DAGameTests.Test("laser_restore_preview_surface", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::surface),
                new DAGameTests.Test("laser_restore_preview_area_count", DAGameTests.AIR_9x5x9, 40, LaserRestorePreviewGameTests::areaCount),
                new DAGameTests.Test("laser_restore_preview_vault", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::vault));
    }

    /** The test area: columns x 2 to 6, z 5 to 7 (relative), a stone floor at y 0, air over it to y 4. */
    private static List<int[]> area(GameTestHelper h) {
        List<int[]> cols = new ArrayList<>();
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        return cols;
    }

    /** A Wyvern drill with a Restore module, full of energy. */
    private static ItemStack restoreDrill() {
        ItemStack st = drill(1, LaserDrillMath.capacity(u(), 1), false);
        install(st, LaserModuleGameTests.module("wyvern_laser_restore"));
        return st;
    }

    /** The seed: grass at relative y 3, stone under it (Dirt and stone: grass on top, then dirt). */
    private static SeedTerrain.Source grassSeed(GameTestHelper h) {
        return new LaserRestoreGameTests.FakeSource(new LaserRestoreGameTests.FakeCopy(h, 3, true, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
    }

    private static LaserDrillRestore.Preview preview(GameTestHelper h, FakePlayer p, SeedTerrain.Source src, List<int[]> cols, LaserRestore.Settings set) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        return LaserDrillRestore.preview(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, set, LaserDrillRestore.HOLE_MAX, null, 0);
    }

    /** The real fill with the drill's own supply (store, inventory, Vault), no energy asked; what it put down by block id. */
    private static Map<String, Integer> fill(GameTestHelper h, FakePlayer p, ItemStack stack, SeedTerrain.Source src, List<int[]> cols,
                                             LaserRestore.Settings set, LaserDrillRestore.Done[] done) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        List<LaserDrillRestore.Placed> put = new ArrayList<>();
        done[0] = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, set, LaserDrillRestore.supply(p, stack, 1),
                LaserDrillRestore.NO_COST, 100_000, null, 0, new ArrayList<>(), put);
        Map<String, Integer> out = new LinkedHashMap<>();
        for (LaserDrillRestore.Placed q : put) out.merge(BuiltInRegistries.BLOCK.getKey(q.state().getBlock()).toString(), 1, Integer::sum);
        return out;
    }

    private static Map<String, Integer> kinds(RestorePlan.Result r) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (RestorePlan.Kind k : r.kinds()) out.put(k.block(), k.count());
        return out;
    }

    /**
     * With enough blocks, the preview's count is what the fill then puts down, kind by kind (15 grass, 30 dirt); the
     * preview places and takes nothing, and its supply line counts the store and the inventory.
     */
    static void matchesFill(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SeedTerrain.Source src = grassSeed(h);
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 10));
        LaserRestore.Settings set = LaserRestore.Settings.DEFAULT;
        LaserDrillRestore.Preview v = preview(h, p, src, cols, set);
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), v.spots());
        h.assertValueEqual(r.total(), 45, "three spots a column");
        h.assertValueEqual(v.shown().size(), 45, "every spot shown");
        h.assertValueEqual(kinds(r), Map.of("minecraft:dirt", 30, "minecraft:grass_block", 15), "grass on top, dirt under it");
        h.assertTrue(!r.isShort() && r.haveStore() == 10 && r.haveInventory() == 64 && !r.vault(), "you have 74 (store 10, inventory 64)");
        h.assertTrue(h.getBlockState(new BlockPos(2, 1, 5)).isAir() && p.getInventory().countItem(Items.DIRT) == 64
                && LaserDrillRestore.store(stack).total() == 10, "the preview places and takes nothing");
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, src, cols, set, d);
        h.assertValueEqual(placed, kinds(r), "the fill puts down what the preview said");
        h.assertValueEqual(d[0].placed(), r.total(), "as many blocks");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT) + LaserDrillRestore.store(stack).total(), 74 - 45, "one item a block");
        h.assertValueEqual(LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, set).spots()).total(), 0,
                "filled: nothing left to preview");
        h.succeed();
    }

    /**
     * Short of blocks: the store's dirt first, then the inventory's, as the fill takes them; the grass spots take a
     * grass block when the dirt is gone. The preview's "short" is the fill's "missing", and the rest is what it puts down.
     */
    static void shortOfBlocks(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SeedTerrain.Source src = grassSeed(h);
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 10));
        p.getInventory().add(new ItemStack(Items.DIRT, 20));
        p.getInventory().add(new ItemStack(Items.GRASS_BLOCK, 5));
        LaserRestore.Settings set = LaserRestore.Settings.DEFAULT;
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, set).spots());
        h.assertValueEqual(r.total(), 45, "45 spots");
        h.assertTrue(r.isShort() && r.shortBy() == 10, "10 short");
        h.assertTrue(r.haveStore() == 10 && r.haveInventory() == 25, "store 10, inventory 25 (dirt and grass blocks)");
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, src, cols, set, d);
        h.assertValueEqual(d[0].missing(), r.shortBy(), "the fill misses as many as the preview said");
        h.assertValueEqual(d[0].placed(), r.total() - r.shortBy(), "and puts down the rest");
        h.assertValueEqual(placed, Map.of("minecraft:dirt", 30, "minecraft:grass_block", 5), "30 dirt, then 5 grass from grass blocks");
        h.succeed();
    }

    /**
     * #477's biome surface: a desert's sand and sandstone in the preview as the fill puts them down; Topsoil 1 counts
     * only the top layer, as the fill fills it. The same rules, so the same numbers.
     */
    static void surface(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SeedTerrain.Source src = new LaserRestoreGameTests.FakeSource(new LaserRestoreGameTests.SurfaceCopy(h, 3, Blocks.SAND, Blocks.SANDSTONE, 2,
                net.minecraft.world.level.biome.Biomes.DESERT), LaserRestore.Verdict.OK, false);
        p.getInventory().add(new ItemStack(Items.SAND, 64));
        p.getInventory().add(new ItemStack(Items.SANDSTONE, 64));
        LaserRestore.Settings topsoil = new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 1, false, false, false);
        RestorePlan.Result top = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, topsoil).spots());
        h.assertValueEqual(kinds(top), Map.of("minecraft:sand", 15), "Topsoil 1: the sand on top only");
        LaserRestore.Settings set = LaserRestore.Settings.DEFAULT;
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, set).spots());
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, src, cols, set, d);
        h.assertTrue(r.total() > 15 && placed.equals(kinds(r)), "the desert's blocks as the fill puts them: " + kinds(r) + " / " + placed);
        h.succeed();
    }

    /**
     * Area mode: the box's count, worked a share a tick ({@link LaserDrillRestore#stepAreaCount}, as the job works
     * chunk by chunk), comes to what a fill of the box puts down. A new box starts a new count; the same box keeps it.
     */
    static void areaCount(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        LaserDrills.State s = LaserDrills.of(p);
        s.restoreSource = grassSeed(h);
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 5)), b = h.absolutePos(new BlockPos(6, 4, 7));
        String dim = h.getLevel().dimension().identifier().toString();
        LaserRestore.Area box = new LaserRestore.Area(dim, new LaserRestore.Corner(a.getX(), a.getY(), a.getZ()),
                new LaserRestore.Corner(b.getX(), b.getY(), b.getZ()), 0, 0, List.of(), 0, 0, 0, 0, "");
        RestorePlan.AreaCount c = new RestorePlan.AreaCount(box);
        h.assertTrue(!c.done() && c.percent() < 100, "counting");
        for (int i = 0; i < 64 && !c.done(); i++) LaserDrillRestore.stepAreaCount(h.getLevel(), p, stack, s, c, i);
        h.assertTrue(c.done() && c.percent() == 100 && c.skipped == 0, "counted, every chunk loaded");
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), c.spots);
        h.assertValueEqual(kinds(r), Map.of("minecraft:dirt", 30, "minecraft:grass_block", 15), "the box: 15 grass, 30 dirt");
        h.assertTrue(c.sameBox(box) && !c.sameBox(new LaserRestore.Area(dim, box.a(), new LaserRestore.Corner(b.getX(), b.getY(), b.getZ() + 1), 0, 0,
                List.of(), 0, 0, 0, 0, "")), "a new box is a new count");
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, s.restoreSource, cols, LaserRestore.Settings.DEFAULT, d);
        h.assertValueEqual(placed, kinds(r), "the fill of the box puts down what the count said");
        h.succeed();
    }

    /** #476's Vault: the preview counts what the linked Vault holds of the blocks the fill can use (Chest on), and none with Chest off. */
    static void vault(GameTestHelper h) {
        ItemStack stack = LaserRestoreVaultGameTests.drillWithLink(false);
        FakePlayer p = player(h, stack);
        VaultStorage st = LaserRestoreVaultGameTests.vault(h, p);
        LaserRestoreVaultGameTests.put(st, Items.DIRT, 50);
        LaserRestoreVaultGameTests.put(st, Items.SAND, 7); // not used by these spots: not counted
        List<int[]> cols = area(h);
        SeedTerrain.Source src = grassSeed(h);
        LaserRestoreVaultGameTests.chest(stack, true);
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, LaserRestore.Settings.DEFAULT).spots());
        h.assertTrue(r.vault() && r.haveVault() == 50 && r.haveStore() == 0 && r.haveInventory() == 0, "Vault 50 (the sand not counted)");
        h.assertTrue(!r.isShort(), "50 dirt in the Vault cover the 45 spots");
        h.assertValueEqual(LaserRestoreVaultGameTests.count(st, Items.DIRT), 50L, "the preview takes nothing from the Vault");
        LaserRestoreVaultGameTests.chest(stack, false);
        RestorePlan.Result off = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, LaserRestore.Settings.DEFAULT).spots());
        h.assertTrue(!off.vault() && off.haveVault() == 0 && off.isShort() && off.shortBy() == 45, "Chest off: no Vault, all 45 short");
        h.succeed();
    }
}
