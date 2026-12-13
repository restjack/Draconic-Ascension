package dev.restjack.draconicascension.laserdrill;

import com.mojang.logging.LogUtils;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;

/**
 * #437 part 1: the Laser Restore module. The GameTest world is flat (no seed to ask), so each test gives its fake player
 * its own seed copy ({@link LaserDrills.State#restoreSource}, per player: tests run side by side): solid up to a top,
 * with a seed cave and an ore in it. The real copy ({@link SeedTerrain#make}) is checked on its own, from the overworld's
 * generator, far from anything loaded.
 */
public final class LaserRestoreGameTests {
    private LaserRestoreGameTests() {}

    /** Players whose block placing a stand-in claim cancels. */
    private static final Set<UUID> NO_PLACE = ConcurrentHashMap.newKeySet();
    private static boolean listening;

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_restore_fills_seed_ground", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::fillsSeedGround),
                new DAGameTests.Test("laser_restore_original_no_ores", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::originalNoOres),
                new DAGameTests.Test("laser_restore_not_sure", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::notSure),
                new DAGameTests.Test("laser_restore_claim", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::claim),
                new DAGameTests.Test("laser_restore_drill_and_undo", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::drillAndUndo),
                new DAGameTests.Test("laser_restore_seed_check", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::seedCheck),
                new DAGameTests.Test("laser_restore_real_seed_copy", DAGameTests.AIR_5x4x5, 200, LaserRestoreGameTests::realSeedCopy),
                // 437b
                new DAGameTests.Test("laser_restore_topsoil", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::topsoil),
                new DAGameTests.Test("laser_restore_plants_and_undo", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::plantsAndUndo),
                new DAGameTests.Test("laser_restore_flowing_water", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::flowingWater),
                new DAGameTests.Test("laser_restore_lava_guard", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::lavaGuard),
                new DAGameTests.Test("laser_restore_highlight", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::highlight),
                // 437c
                new DAGameTests.Test("laser_restore_mine_ores", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::mineOres),
                new DAGameTests.Test("laser_restore_mine_and_undo", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::mineAndUndo),
                new DAGameTests.Test("laser_restore_store_collects", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::storeCollects),
                new DAGameTests.Test("laser_restore_store_order", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::storeOrder),
                new DAGameTests.Test("laser_restore_tiers", DAGameTests.AIR_5x4x5, 20, LaserRestoreGameTests::tiers),
                // #467: Take out
                new DAGameTests.Test("laser_restore_store_take_out", DAGameTests.AIR_5x4x5, 20, LaserRestoreGameTests::takeOut),
                new DAGameTests.Test("laser_restore_store_take_out_partial", DAGameTests.AIR_5x4x5, 20, LaserRestoreGameTests::takeOutPartial),
                // #471 / #473: the settings strip's Restore tab
                new DAGameTests.Test("laser_restore_strip_tab", DAGameTests.AIR_5x4x5, 20, LaserRestoreGameTests::stripTab),
                // #472: superflat worlds
                new DAGameTests.Test("laser_restore_flat_layers", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::flatLayers),
                new DAGameTests.Test("laser_restore_flat_seed_check", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::flatSeedCheck),
                new DAGameTests.Test("laser_restore_flat_void", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::flatVoid),
                // #477: the biome's surface in Dirt and stone
                new DAGameTests.Test("laser_restore_surface_desert", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::surfaceDesert),
                new DAGameTests.Test("laser_restore_surface_badlands", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::surfaceBadlands),
                new DAGameTests.Test("laser_restore_surface_snowy", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::surfaceSnowy),
                new DAGameTests.Test("laser_restore_surface_plains", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::surfacePlains),
                new DAGameTests.Test("laser_restore_surface_items", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::surfaceItems),
                new DAGameTests.Test("laser_restore_surface_flat", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::surfaceFlat),
                // #479: Keep fill
                new DAGameTests.Test("laser_restore_keep_fill_on_off", DAGameTests.AIR_9x5x9, 60, LaserRestoreGameTests::keepFillOnOff),
                new DAGameTests.Test("laser_restore_keep_fill_cap", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::keepFillCap),
                new DAGameTests.Test("laser_restore_keep_fill_before_smelt", DAGameTests.AIR_9x5x9, 60, LaserRestoreGameTests::keepFillBeforeSmelt),
                new DAGameTests.Test("laser_restore_keep_fill_undo", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::keepFillUndo),
                new DAGameTests.Test("laser_restore_keep_fill_round_trip", DAGameTests.AIR_9x5x9, 40, LaserRestoreGameTests::keepFillRoundTrip));
    }

    /** #473: the settings strip's Restore tab tiles for {@code stack}, as the strip works them out (#471: whenever the module is fitted). */
    private static List<Integer> restoreTiles(ItemStack stack) {
        return LaserStrip.tiles(LaserStrip.RESTORE, false, LaserModules.fitted(stack).restore(), 0, true);
    }

    /**
     * #471 / #473: the strip's Restore tab has its tiles whenever a Restore module is fitted, on or off ("Restore off"
     * first); none without one. The Creative drill (every module, Restore off as made) has them; the tile's click sends
     * the module toggle, which the server takes and turns the module on.
     */
    static void stripTab(GameTestHelper h) {
        ItemStack plain = drill(1, 0, false);
        h.assertTrue(restoreTiles(plain).isEmpty(), "no Restore module: an empty Restore tab");
        ItemStack wyvern = drill(1, 0, false);
        install(wyvern, LaserModuleGameTests.module("wyvern_laser_restore"));
        h.assertTrue(restoreTiles(wyvern).contains(LaserStrip.RESTORE_ON), "fitted and on: the tiles");
        h.assertTrue(LaserModules.setOn(wyvern, LaserModules.RESTORE, false), "switched off");
        h.assertValueEqual(restoreTiles(wyvern).getFirst(), LaserStrip.RESTORE_ON, "fitted and off: Restore on / off still first");

        ItemStack creative = LaserDrillBuiltIn.stack();
        h.assertTrue(LaserModules.fitted(creative).restore() && !LaserModules.active(creative).restore(), "the Creative drill: Restore in, off");
        h.assertTrue(restoreTiles(creative).contains(LaserStrip.TAKE_OUT), "Creative, Restore off: the tab's tiles");

        FakePlayer p = player(h, creative);
        h.assertFalse(LaserDrillNet.toggle(p, new LaserDrillNet.Toggle(2, LaserModules.RESTORE, true)), "a bad hand is refused");
        h.assertTrue(LaserDrillNet.toggle(p, new LaserDrillNet.Toggle(0, LaserModules.RESTORE, true)), "the click's toggle is taken");
        h.assertTrue(LaserModules.active(p.getMainHandItem()).restore(), "Restore is on");
        h.assertFalse(LaserDrillNet.toggle(player(h, plain), new LaserDrillNet.Toggle(0, LaserModules.RESTORE, true)),
                "no Restore module: the toggle is refused");
        h.succeed();
    }

    // ------------------------------------------------------------------ a fake seed

    /**
     * A seed copy in test coordinates: solid from relative y 0 up to {@code top} (grass on top when {@code grass}, stone below),
     * air above; air at {@code cave}; {@code ore} at {@code oreAt}.
     */
    record FakeCopy(int y0, int top, Block topBlock, @Nullable BlockPos cave, @Nullable BlockPos oreAt, Block ore) implements SeedTerrain.Copy {
        /** {@code cave} and {@code oreAt} relative; kept as world positions. */
        FakeCopy(GameTestHelper h, int top, boolean grass, @Nullable BlockPos cave, @Nullable BlockPos oreAt, Block ore) {
            this(h, top, grass ? Blocks.GRASS_BLOCK : Blocks.STONE, cave, oreAt, ore);
        }

        /** #481: with this top block (dirt: a dirt top, which has dirt under it in Dirt and stone; stone: a bare stone top). */
        FakeCopy(GameTestHelper h, int top, Block topBlock, @Nullable BlockPos cave, @Nullable BlockPos oreAt, Block ore) {
            this(h.absolutePos(BlockPos.ZERO).getY(), h.absolutePos(BlockPos.ZERO).getY() + top, topBlock, cave == null ? null : h.absolutePos(cave),
                    oreAt == null ? null : h.absolutePos(oreAt), ore);
        }

        @Override
        public BlockState at(int x, int y, int z) {
            BlockPos at = new BlockPos(x, y, z);
            if (y < y0 || at.equals(cave)) return Blocks.AIR.defaultBlockState(); // only the test's own space
            if (at.equals(oreAt)) return ore.defaultBlockState();
            if (y > top) return Blocks.AIR.defaultBlockState();
            return (y == top ? topBlock : Blocks.STONE).defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return top;
        }
    }

    /** A source that always has {@code copy} ready, with the verdict given (null: still being made). */
    record FakeSource(SeedTerrain.@Nullable Copy copy, LaserRestore.@Nullable Verdict verdict, boolean failed) implements SeedTerrain.Source {
        @Override
        public boolean supported() {
            return true;
        }

        @Override
        public SeedTerrain.@Nullable Copy copy(int cx, int cz) {
            return copy;
        }

        @Override
        public boolean failed(int cx, int cz) {
            return failed;
        }

        @Override
        public LaserRestore.@Nullable Verdict verdict(ServerLevel level, int cx, int cz) {
            return verdict;
        }
    }

    /** The test area: columns x 2 to 6, z 5 to 7 (relative), a stone floor at y 0, air over it. */
    private static List<int[]> area(GameTestHelper h) {
        List<int[]> cols = new ArrayList<>();
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        return cols;
    }

    private static LaserDrillRestore.Done fill(GameTestHelper h, FakePlayer p, SeedTerrain.Source src, List<int[]> cols, int material,
                                               List<BlockPos> at, List<LaserDrillRestore.Placed> put) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        return LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, material, LaserDrillRestore.FREE,
                LaserDrillRestore.NO_COST, 1000, null, 0, at, put);
    }

    private static boolean is(GameTestHelper h, int x, int y, int z, Block b) {
        return h.getBlockState(new BlockPos(x, y, z)).is(b);
    }

    // ------------------------------------------------------------------ the tests

    /**
     * Dirt and stone: every empty spot the seed had solid gets grass on top and dirt under it; the seed's cave, a block
     * already there and a chest (a block entity) stay as they are; nothing above the seed's top; an ore's spot gets dirt.
     */
    static void fillsSeedGround(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        h.setBlock(new BlockPos(5, 1, 6), Blocks.COBBLESTONE);
        h.setBlock(new BlockPos(6, 1, 7), Blocks.CHEST);
        SeedTerrain.Copy seed = new FakeCopy(h, 2, true, new BlockPos(4, 1, 6), new BlockPos(3, 1, 6), Blocks.IRON_ORE);
        List<BlockPos> at = new ArrayList<>();
        List<LaserDrillRestore.Placed> put = new ArrayList<>();
        LaserDrillRestore.Done d = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.OK, false), cols, LaserRestore.DIRT_STONE, at, put);
        h.assertValueEqual(d.placed(), 15 * 2 - 3, "two a column, but the cave, the cobblestone and the chest");
        h.assertValueEqual(at.size(), d.placed(), "each placed block is kept for undo");
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.assertTrue(is(h, x, 2, z, Blocks.GRASS_BLOCK), "grass on top at " + x + "," + z);
                for (int y = 3; y <= 4; y++) h.assertTrue(is(h, x, y, z, Blocks.AIR), "never above the seed's top");
                h.assertTrue(is(h, x, 0, z, Blocks.STONE), "the floor untouched");
            }
        h.assertTrue(is(h, 4, 1, 6, Blocks.AIR), "the seed's cave stays open");
        h.assertTrue(is(h, 5, 1, 6, Blocks.COBBLESTONE), "never replaces a block");
        h.assertTrue(is(h, 6, 1, 7, Blocks.CHEST), "never touches a block entity");
        h.assertTrue(is(h, 3, 1, 6, Blocks.DIRT), "the ore's spot gets dirt");
        h.assertTrue(is(h, 2, 1, 5, Blocks.DIRT), "dirt under the grass");
        h.succeed();
    }

    /** Original: the seed's own blocks, but an ore never comes back: a deepslate ore's spot gets deepslate. */
    static void originalNoOres(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 2, true, null, new BlockPos(3, 1, 6), Blocks.DEEPSLATE_DIAMOND_ORE);
        LaserDrillRestore.Done d = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.OK, false), cols, LaserRestore.ORIGINAL, new ArrayList<>(),
                new ArrayList<>());
        h.assertValueEqual(d.placed(), 30, "every spot");
        h.assertTrue(is(h, 3, 1, 6, Blocks.DEEPSLATE), "no diamonds: the ore's deepslate");
        h.assertTrue(is(h, 2, 1, 5, Blocks.STONE), "the seed's stone");
        h.assertTrue(is(h, 2, 2, 5, Blocks.GRASS_BLOCK), "the seed's grass");
        h.succeed();
    }

    /** A seed check that says no, is not sure, is still being made or failed: nothing is placed. */
    static void notSure(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 2, true, null, null, Blocks.IRON_ORE);
        LaserDrillRestore.Done mismatch = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.MISMATCH, false), cols, 0, new ArrayList<>(), new ArrayList<>());
        h.assertTrue(mismatch.placed() == 0 && mismatch.mismatch() > 0, "a seed that doesn't match fills nothing");
        LaserDrillRestore.Done unsure = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.UNSURE, false), cols, 0, new ArrayList<>(), new ArrayList<>());
        h.assertTrue(unsure.placed() == 0 && unsure.unsure() > 0, "not sure: nothing");
        LaserDrillRestore.Done waiting = fill(h, p, new FakeSource(null, null, false), cols, 0, new ArrayList<>(), new ArrayList<>());
        h.assertTrue(waiting.placed() == 0 && waiting.waiting() > 0, "copies still being made: nothing yet");
        LaserDrillRestore.Done failed = fill(h, p, new FakeSource(null, null, true), cols, 0, new ArrayList<>(), new ArrayList<>());
        h.assertTrue(failed.placed() == 0 && failed.unsure() > 0, "a copy that could not be made: nothing");
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++)
                for (int y = 1; y <= 4; y++) h.assertTrue(is(h, x, y, z, Blocks.AIR), "all still empty");
        h.succeed();
    }

    /** A stand-in claim: every place event of a player in {@link #NO_PLACE} is cancelled. */
    static synchronized void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getEntity() != null && NO_PLACE.contains(e.getEntity().getUUID())) e.setCanceled(true);
        });
    }

    /** A claim (a cancelled place event) keeps every spot empty, as it stops digging. */
    static void claim(GameTestHelper h) {
        listen();
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 2, true, null, null, Blocks.IRON_ORE);
        NO_PLACE.add(p.getUUID());
        LaserDrillRestore.Done d;
        try {
            d = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.OK, false), cols, 0, new ArrayList<>(), new ArrayList<>());
        } finally {
            NO_PLACE.remove(p.getUUID());
        }
        h.assertValueEqual(d.placed(), 0, "nothing placed");
        h.assertValueEqual(d.blocked(), 30, "every spot protected");
        h.assertTrue(is(h, 4, 1, 6, Blocks.AIR), "still empty");
        h.succeed();
    }

    /**
     * The drill itself: a Wyvern drill with the Restore module aimed at a wall fills the hole in front of it one block
     * a tick, from the player's dirt, for energy; then undo takes it back and gives the dirt back.
     */
    static void drillAndUndo(GameTestHelper h) {
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        h.assertTrue(LaserModules.active(stack).restore(), "the module is in and on");
        FakePlayer p = player(h, stack);
        p.getInventory().add(new ItemStack(Items.DIRT, 16));
        LaserDrills.State s = LaserDrills.of(p);
        // the hole: (4, 0, 4) and (4, 1, 4), in front of a wall at (4, 1, 5); the seed has stone up to y 1 there
        for (int x = 3; x <= 5; x++) for (int z = 4; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(new BlockPos(4, 0, 4), Blocks.AIR);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.STONE);
        s.restoreSource = new FakeSource(new FakeCopy(h, 1, Blocks.DIRT, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
        aim(h, p, new BlockPos(4, 1, 5));
        LaserDrillItem item = (LaserDrillItem) stack.getItem();
        long before = item.getEnergyStored(stack);
        var t1 = LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(t1.broken(), 1, "one block a tick (1x1)");
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(is(h, 4, 0, 4, Blocks.DIRT) && is(h, 4, 1, 4, Blocks.DIRT), "the hole is filled with dirt (the seed's top was dirt)");
        h.assertTrue(is(h, 4, 2, 4, Blocks.AIR), "nothing above the seed's top");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 14, "two dirt used");
        h.assertTrue(item.getEnergyStored(stack) < before, "it used energy");
        h.assertTrue(is(h, 4, 1, 5, Blocks.STONE), "the wall it aimed at is not dug");
        LaserDrillUndo.endDig(p);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertTrue(r.restore(), "the restore is undone");
        h.assertValueEqual(r.restored(), 2, "both blocks taken back");
        h.assertTrue(is(h, 4, 0, 4, Blocks.AIR) && is(h, 4, 1, 4, Blocks.AIR), "the hole is open again");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 16, "the dirt is given back");
        h.succeed();
    }

    /**
     * The seed check against real ground: columns whose ground is where the seed's top is agree (OK); ground well above
     * the seed's top is land the seed never had (MISMATCH); ground well under it tells nothing (UNSURE).
     */
    static void seedCheck(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<int[]> cols = new ArrayList<>();
        for (int x = 0; x <= 3; x++)
            for (int z = 5; z <= 8; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        int ground = h.absolutePos(new BlockPos(0, 1, 0)).getY();
        for (int[] c : cols) h.assertValueEqual(SeedTerrain.ground(level, c[0], c[1]), ground, "the ground is the dirt");
        h.assertValueEqual(check(h, cols, ground), LaserRestore.Verdict.OK, "16 columns agree");
        h.assertValueEqual(check(h, cols, ground - 1 - LaserRestore.SLACK), LaserRestore.Verdict.MISMATCH, "land the seed never had");
        h.assertValueEqual(check(h, cols, ground + 10), LaserRestore.Verdict.UNSURE, "dug far down: too little to tell");
        h.assertValueEqual(SeedTerrain.check(level, (x, z) -> null, cols), LaserRestore.Verdict.UNSURE, "no copies: not sure");
        h.succeed();
    }

    private static LaserRestore.Verdict check(GameTestHelper h, List<int[]> cols, int seedTop) {
        SeedTerrain.Copy copy = new SeedTerrain.Copy() {
            @Override
            public BlockState at(int x, int y, int z) {
                return y <= seedTop ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
            }

            @Override
            public int top(int x, int z) {
                return seedTop;
            }
        };
        return SeedTerrain.check(h.getLevel(), (x, z) -> copy, cols);
    }

    // ------------------------------------------------------------------ #472: superflat worlds

    /** A flat source in test coordinates: layer 0 at the test's relative y 0. */
    static FlatTerrain.Source flat(GameTestHelper h, Block... layers) {
        List<BlockState> l = new ArrayList<>();
        for (Block b : layers) l.add(b.defaultBlockState());
        return FlatTerrain.source(h.absolutePos(BlockPos.ZERO).getY(), l);
    }

    /**
     * #472: on a superflat world the layer list is the original ground: layers bedrock, stone, dirt, grass from relative
     * y 0. Dirt and stone: grass on the grass layer, dirt under it (the stone layer is within the dirt depth); Original:
     * the exact layers. Bedrock is never placed back (its spot stays air); nothing over the top layer; a block already
     * there stays.
     */
    static void flatLayers(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        FlatTerrain.Source flat = flat(h, Blocks.BEDROCK, Blocks.STONE, Blocks.DIRT, Blocks.GRASS_BLOCK);
        h.assertTrue(flat.supported(), "a layer list with ground can be restored");
        SeedTerrain.Copy copy = flat.copy(0, 0);
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        h.assertTrue(copy != null && copy.top(0, 0) == y0 + 3, "the top is the grass layer");
        h.assertTrue(flat.copy(99, -99) == copy && !flat.failed(0, 0), "every chunk the same, always ready");
        List<int[]> cols = new ArrayList<>();
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        h.setBlock(new BlockPos(5, 2, 6), Blocks.COBBLESTONE);
        SeedTerrain.Source src = new FakeSource(copy, LaserRestore.Verdict.OK, false); // the seed check has its own test
        LaserDrillRestore.Done d = fill(h, p, src, cols, LaserRestore.DIRT_STONE, new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 15 * 3 - 1, "three a column (not the bedrock), but the cobblestone");
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.assertTrue(is(h, x, 0, z, Blocks.AIR), "bedrock is never placed at " + x + "," + z);
                h.assertTrue(is(h, x, 3, z, Blocks.GRASS_BLOCK), "grass on top at " + x + "," + z);
                h.assertTrue(is(h, x, 4, z, Blocks.AIR), "nothing over the top layer");
                h.assertTrue(is(h, x, 1, z, Blocks.DIRT), "dirt under the grass (within the dirt depth)");
            }
        h.assertTrue(is(h, 5, 2, 6, Blocks.COBBLESTONE), "never replaces a block");
        // Original: the exact layers, still no bedrock
        for (int x = 2; x <= 6; x++) for (int z = 5; z <= 7; z++) for (int y = 0; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        d = fill(h, p, src, cols, LaserRestore.ORIGINAL, new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 15 * 3, "three a column");
        h.assertTrue(is(h, 3, 0, 6, Blocks.AIR) && is(h, 3, 1, 6, Blocks.STONE) && is(h, 3, 2, 6, Blocks.DIRT) && is(h, 3, 3, 6, Blocks.GRASS_BLOCK),
                "Original: stone, dirt, grass as the layers; bedrock left out");
        h.succeed();
    }

    /**
     * #472: the seed check on a flat world compares the ground now with the top layer, as on a seed world: ground where
     * the top layer is agrees (OK), ground well above it is land the layers never had (MISMATCH). The flat source never
     * waits for a copy. The GameTest world's own source is the flat one when the world is superflat.
     */
    static void flatSeedCheck(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<int[]> cols = new ArrayList<>();
        for (int x = 0; x <= 3; x++)
            for (int z = 5; z <= 8; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        FlatTerrain.Source match = flat(h, Blocks.STONE, Blocks.GRASS_BLOCK); // top at relative y 1, where the dirt is
        h.assertValueEqual(SeedTerrain.check(level, (x, z) -> match.copy(x >> 4, z >> 4), cols), LaserRestore.Verdict.OK, "the ground is the top layer");
        FlatTerrain.Source low = FlatTerrain.source(h.absolutePos(BlockPos.ZERO).getY() - 10,
                List.of(Blocks.BEDROCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState()));
        h.assertValueEqual(SeedTerrain.check(level, (x, z) -> low.copy(x >> 4, z >> 4), cols), LaserRestore.Verdict.MISMATCH,
                "ground far above the top layer: another world");
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 6));
        h.assertTrue(match.verdict(level, a.getX() >> 4, a.getZ() >> 4) != null, "the flat source never waits");
        List<BlockState> own = FlatTerrain.layers(level);
        SeedTerrain.Source real = SeedTerrain.of(level);
        if (own != null) h.assertTrue(real instanceof FlatTerrain.Source, "a superflat level reads its layers");
        else h.assertFalse(real instanceof FlatTerrain.Source, "only a superflat level reads layers");
        h.succeed();
    }

    /**
     * #472: the void preset (only air) and a list with nothing but bedrock or water can't be restored: the beam keeps the
     * "can't be read" message and places nothing.
     */
    static void flatVoid(GameTestHelper h) {
        h.assertFalse(flat(h, Blocks.AIR).supported(), "the void preset");
        h.assertFalse(flat(h, Blocks.BEDROCK, Blocks.AIR).supported(), "bedrock only: nothing to put back");
        h.assertFalse(flat(h, Blocks.WATER).supported(), "water only");
        h.assertTrue(flat(h, Blocks.BEDROCK, Blocks.SAND, Blocks.WATER).supported(), "sand under water can");
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        FakePlayer p = player(h, stack);
        p.getInventory().add(new ItemStack(Items.DIRT, 16));
        LaserDrills.State s = LaserDrills.of(p);
        for (int x = 3; x <= 5; x++) for (int z = 4; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(new BlockPos(4, 0, 4), Blocks.AIR);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.STONE);
        s.restoreSource = flat(h, Blocks.AIR);
        aim(h, p, new BlockPos(4, 1, 5));
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(s.lastRestore.unsupported(), "the red message");
        h.assertTrue(is(h, 4, 0, 4, Blocks.AIR), "nothing placed");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 16, "no dirt used");
        h.succeed();
    }

    // ------------------------------------------------------------------ #477: the biome's surface

    /**
     * A seed column in test coordinates: {@code topBlock} at relative y {@code top}, {@code under} for {@code underDepth}
     * blocks under it, stone below, air above; the seed's biome is {@code biome} (null: the level's).
     */
    record SurfaceCopy(int y0, int top, Block topBlock, Block under, int underDepth, net.minecraft.core.@Nullable Holder<net.minecraft.world.level.biome.Biome> biome)
            implements SeedTerrain.Copy {
        SurfaceCopy(GameTestHelper h, int top, Block topBlock, Block under, int underDepth, net.minecraft.resources.@Nullable ResourceKey<net.minecraft.world.level.biome.Biome> biome) {
            this(h.absolutePos(BlockPos.ZERO).getY(), h.absolutePos(BlockPos.ZERO).getY() + top, topBlock, under, underDepth,
                    biome == null ? null : h.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome));
        }

        @Override
        public BlockState at(int x, int y, int z) {
            if (y < y0 || y > top) return Blocks.AIR.defaultBlockState();
            if (y == top) return topBlock.defaultBlockState();
            return (top - y <= underDepth ? under : Blocks.STONE).defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return top;
        }

        @Override
        public net.minecraft.core.@Nullable Holder<net.minecraft.world.level.biome.Biome> biome(int x, int y, int z) {
            return biome;
        }
    }

    /** Fills the test area ({@link #area}, y 1 to 3 open over a stone floor) from {@code copy} with Dirt and stone, free. */
    private static LaserDrillRestore.Done surfaceFill(GameTestHelper h, SurfaceCopy copy, LaserRestore.Settings set, List<int[]> cols) {
        return fill(h, player(h, ItemStack.EMPTY), new FakeSource(copy, LaserRestore.Verdict.OK, false), cols, set, new ArrayList<>(), new ArrayList<>());
    }

    private static void assertColumns(GameTestHelper h, int y, Block b, String what) {
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) h.assertTrue(is(h, x, y, z, b), what + " at " + x + "," + y + "," + z);
    }

    /** #477: a desert: sand on top and sandstone under it, as the seed had them; no grass, no dirt. */
    static void surfaceDesert(GameTestHelper h) {
        List<int[]> cols = area(h);
        SurfaceCopy seed = new SurfaceCopy(h, 3, Blocks.SAND, Blocks.SANDSTONE, 2, net.minecraft.world.level.biome.Biomes.DESERT);
        LaserDrillRestore.Done d = surfaceFill(h, seed, new LaserRestore.Settings(LaserRestore.DIRT_STONE), cols);
        h.assertValueEqual(d.placed(), 15 * 3, "three a column");
        assertColumns(h, 3, Blocks.SAND, "sand on top");
        assertColumns(h, 2, Blocks.SANDSTONE, "sandstone under it");
        assertColumns(h, 1, Blocks.SANDSTONE, "sandstone under it");
        assertColumns(h, 4, Blocks.AIR, "nothing over the top");
        h.succeed();
    }

    /** #477: badlands: red sand on top, the terracotta band under it, stone below the band. */
    static void surfaceBadlands(GameTestHelper h) {
        List<int[]> cols = area(h);
        SurfaceCopy seed = new SurfaceCopy(h, 3, Blocks.RED_SAND, Blocks.ORANGE_TERRACOTTA, 1, net.minecraft.world.level.biome.Biomes.BADLANDS);
        LaserDrillRestore.Done d = surfaceFill(h, seed, new LaserRestore.Settings(LaserRestore.DIRT_STONE), cols);
        h.assertValueEqual(d.placed(), 15 * 3, "three a column");
        assertColumns(h, 3, Blocks.RED_SAND, "red sand on top");
        assertColumns(h, 2, Blocks.ORANGE_TERRACOTTA, "the band under it");
        assertColumns(h, 1, Blocks.STONE, "#481: stone under the band stays stone (no dirt under sand)");
        h.succeed();
    }

    /**
     * #477: snowy biomes: restored grass gets a snow layer (no item, no plant even with Plants on) and turns snowy; a
     * snowy slope's snow block and powder snow come back as snow blocks. Undo takes the snow back too.
     */
    static void surfaceSnowy(GameTestHelper h) {
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SurfaceCopy plains = new SurfaceCopy(h, 3, Blocks.GRASS_BLOCK, Blocks.DIRT, 3, net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS);
        LaserRestore.Settings set = new LaserRestore.Settings(LaserRestore.DIRT_STONE, false, 4, true, false, false);
        List<BlockPos> at = new ArrayList<>();
        List<LaserDrillRestore.Placed> put = new ArrayList<>();
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillRestore.Done d = fill(h, p, new FakeSource(plains, LaserRestore.Verdict.OK, false), cols, set, at, put);
        h.assertValueEqual(d.placed(), 15 * 4, "grass, two dirt and the snow");
        h.assertValueEqual(d.plants(), 0, "no plants under snow");
        assertColumns(h, 4, Blocks.SNOW, "a snow layer on the grass");
        assertColumns(h, 3, Blocks.GRASS_BLOCK, "grass");
        h.assertTrue(h.getBlockState(new BlockPos(3, 3, 6)).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY),
                "the grass is snowy");
        LaserDrillRestore.record(h.getLevel(), s, at, put);
        LaserDrillUndo.endDig(p);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), d.placed(), "the snow is taken back too");
        for (int y = 1; y <= 4; y++) assertColumns(h, y, Blocks.AIR, "open again");

        SurfaceCopy slope = new SurfaceCopy(h, 3, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, 1, net.minecraft.world.level.biome.Biomes.SNOWY_SLOPES);
        d = surfaceFill(h, slope, new LaserRestore.Settings(LaserRestore.DIRT_STONE), cols);
        h.assertValueEqual(d.placed(), 15 * 3, "three a column, no snow layer on a snow block");
        assertColumns(h, 3, Blocks.SNOW_BLOCK, "the snow block");
        assertColumns(h, 2, Blocks.SNOW_BLOCK, "powder snow comes back as a snow block");
        assertColumns(h, 4, Blocks.AIR, "nothing over the top");
        h.succeed();
    }

    /** #477: a plains (warm) biome is unchanged: grass on top, dirt under it, no snow. */
    static void surfacePlains(GameTestHelper h) {
        List<int[]> cols = area(h);
        SurfaceCopy seed = new SurfaceCopy(h, 3, Blocks.GRASS_BLOCK, Blocks.DIRT, 3, net.minecraft.world.level.biome.Biomes.PLAINS);
        LaserDrillRestore.Done d = surfaceFill(h, seed, new LaserRestore.Settings(LaserRestore.DIRT_STONE), cols);
        h.assertValueEqual(d.placed(), 15 * 3, "three a column");
        assertColumns(h, 3, Blocks.GRASS_BLOCK, "grass");
        assertColumns(h, 2, Blocks.DIRT, "dirt");
        assertColumns(h, 4, Blocks.AIR, "no snow");
        h.assertFalse(h.getBlockState(new BlockPos(3, 3, 6)).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY),
                "plain grass");
        h.succeed();
    }

    /**
     * #477: the items: sand and sandstone are taken (dirt is not used for them); with none the spots are "missing",
     * naming the item, as before; podzol comes from dirt when there is no podzol.
     */
    static void surfaceItems(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        SurfaceCopy desert = new SurfaceCopy(h, 3, Blocks.SAND, Blocks.SANDSTONE, 2, net.minecraft.world.level.biome.Biomes.DESERT);
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        LaserDrillRestore.Done d = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), new FakeSource(desert, LaserRestore.Verdict.OK, false), cols,
                y0, y0 + 4, new LaserRestore.Settings(LaserRestore.DIRT_STONE), LaserDrillRestore.inventory(p), LaserDrillRestore.NO_COST, 1000, null, 0,
                new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 0, "no sand: nothing");
        h.assertTrue(d.missing() > 0 && d.missingItem() == Items.SANDSTONE, "the missing item is named");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 64, "dirt is not used for sand");
        p.getInventory().add(new ItemStack(Items.SAND, 20));
        p.getInventory().add(new ItemStack(Items.SANDSTONE, 40));
        d = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), new FakeSource(desert, LaserRestore.Verdict.OK, false), cols, y0, y0 + 4,
                new LaserRestore.Settings(LaserRestore.DIRT_STONE), LaserDrillRestore.inventory(p), LaserDrillRestore.NO_COST, 1000, null, 0,
                new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 45, "every spot");
        h.assertValueEqual(p.getInventory().countItem(Items.SAND), 5, "15 sand taken");
        h.assertValueEqual(p.getInventory().countItem(Items.SANDSTONE), 10, "30 sandstone taken");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 64, "still no dirt");
        assertColumns(h, 3, Blocks.SAND, "sand on top");

        for (int x = 2; x <= 6; x++) for (int z = 5; z <= 7; z++) for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        SurfaceCopy taiga = new SurfaceCopy(h, 3, Blocks.PODZOL, Blocks.DIRT, 3, net.minecraft.world.level.biome.Biomes.OLD_GROWTH_SPRUCE_TAIGA);
        d = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), new FakeSource(taiga, LaserRestore.Verdict.OK, false), cols, y0, y0 + 4,
                new LaserRestore.Settings(LaserRestore.DIRT_STONE), LaserDrillRestore.inventory(p), LaserDrillRestore.NO_COST, 1000, null, 0,
                new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 45, "every spot");
        assertColumns(h, 3, Blocks.PODZOL, "podzol from dirt");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 64 - 45, "one dirt a block");
        h.succeed();
    }

    /** #477: a superflat world (#472) keeps the old rule: a sand layer gets dirt in Dirt and stone. */
    static void surfaceFlat(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        FlatTerrain.Source flat = flat(h, Blocks.BEDROCK, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SAND);
        List<int[]> cols = new ArrayList<>();
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        SeedTerrain.Source src = new FakeSource(flat.copy(0, 0), LaserRestore.Verdict.OK, false); // the seed check has its own test
        LaserDrillRestore.Done d = fill(h, p, src, cols, LaserRestore.DIRT_STONE, new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 15 * 3, "three a column");
        assertColumns(h, 3, Blocks.DIRT, "the flat path: dirt on top");
        assertColumns(h, 1, Blocks.DIRT, "dirt under it");
        h.succeed();
    }

    // ------------------------------------------------------------------ 437b

    private static LaserDrillRestore.Done fill(GameTestHelper h, FakePlayer p, SeedTerrain.Source src, List<int[]> cols, LaserRestore.Settings set,
                                               List<BlockPos> at, List<LaserDrillRestore.Placed> put) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        return LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, set, LaserDrillRestore.FREE,
                LaserDrillRestore.NO_COST, 1000, null, 0, at, put);
    }

    /** Topsoil only, 2 layers: of a hole the seed had solid up to y 3, only y 3 and 2 are filled; y 1 stays open. */
    static void topsoil(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 3, true, null, null, Blocks.IRON_ORE);
        LaserRestore.Settings set = new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 2, false, false, false);
        LaserDrillRestore.Done d = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.OK, false), cols, set, new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 15 * 2, "two layers a column");
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.assertTrue(is(h, x, 3, z, Blocks.GRASS_BLOCK), "grass on top at " + x + "," + z);
                h.assertTrue(is(h, x, 2, z, Blocks.DIRT), "the second layer");
                h.assertTrue(is(h, x, 1, z, Blocks.AIR), "under the topsoil stays open");
            }
        h.succeed();
    }

    /**
     * Plants back: restored grass gets the column's plant ({@link LaserRestore#plant}: short grass or a flower, the same
     * each time; no saplings with Trees off), only on restored grass; the drill's Undo takes the plants back first, so
     * nothing pops off as an item.
     */
    static void plantsAndUndo(GameTestHelper h) {
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        FakePlayer p = player(h, stack);
        List<int[]> cols = new ArrayList<>();
        for (int x = 0; x <= 8; x++)
            for (int z = 4; z <= 8; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        h.setBlock(new BlockPos(0, 2, 4), Blocks.STONE); // ground already there: no plant on it
        SeedTerrain.Copy seed = new FakeCopy(h, 2, true, null, null, Blocks.IRON_ORE);
        LaserRestore.Settings set = new LaserRestore.Settings(LaserRestore.DIRT_STONE, false, 4, true, false, false);
        List<BlockPos> at = new ArrayList<>();
        List<LaserDrillRestore.Placed> put = new ArrayList<>();
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillRestore.Done d = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.OK, false), cols, set, at, put);
        h.assertTrue(d.plants() > 0, "plants grew back");
        int plants = 0;
        for (int x = 0; x <= 8; x++)
            for (int z = 4; z <= 8; z++) {
                BlockPos a = h.absolutePos(new BlockPos(x, 3, z));
                BlockState over = h.getBlockState(new BlockPos(x, 3, z));
                if (x == 0 && z == 4) {
                    h.assertTrue(over.isAir(), "no plant on ground that was not restored");
                    continue;
                }
                boolean want = LaserRestore.plant(true, false, true, a.getX(), a.getZ()) != LaserRestore.Plant.NONE;
                h.assertValueEqual(!over.isAir(), want, "the column's plant at " + x + "," + z);
                if (over.isAir()) continue;
                plants++;
                h.assertTrue(is(h, x, 2, z, Blocks.GRASS_BLOCK), "a plant only on restored grass");
                h.assertTrue(!over.is(net.minecraft.tags.BlockTags.SAPLINGS), "no saplings with Trees off");
                h.assertTrue(is(h, x, 4, z, Blocks.AIR), "one block tall");
            }
        h.assertValueEqual(d.plants(), plants, "each plant counted");
        h.assertValueEqual(d.placed(), 45 * 2 - 1 + plants, "grass, dirt and the plants");
        LaserDrillRestore.record(h.getLevel(), s, at, put);
        LaserDrillUndo.endDig(p);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertTrue(r.restore(), "the restore is undone");
        h.assertValueEqual(r.restored(), d.placed(), "every block and plant taken back");
        for (int x = 0; x <= 8; x++)
            for (int z = 4; z <= 8; z++)
                for (int y = 1; y <= 4; y++) if (!(x == 0 && z == 4 && y == 2)) h.assertTrue(is(h, x, y, z, Blocks.AIR), "open again at " + x + "," + y + "," + z);
        var box = new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(0, 0, 4))).expandTowards(9, 5, 5);
        h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).isEmpty(), "no plant popped off as an item");
        h.succeed();
    }

    /** Flowing water: off, a flowing spot stays; on, it is filled; a water source stays either way. */
    static void flowingWater(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 2, Blocks.DIRT, null, null, Blocks.IRON_ORE);
        BlockPos source = new BlockPos(2, 1, 5), flowing = new BlockPos(6, 1, 7);
        h.setBlock(source, Blocks.WATER.defaultBlockState());
        h.setBlock(flowing, Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 3));
        h.assertValueEqual(LaserDrillRestore.now(h.getBlockState(flowing)), LaserRestore.Now.FLOWING, "flowing water reads as flowing");
        h.assertValueEqual(LaserDrillRestore.now(h.getBlockState(source)), LaserRestore.Now.FLUID, "a source reads as a fluid");
        FakeSource src = new FakeSource(seed, LaserRestore.Verdict.OK, false);
        LaserDrillRestore.Done off = fill(h, p, src, cols, new LaserRestore.Settings(LaserRestore.DIRT_STONE), new ArrayList<>(), new ArrayList<>());
        h.assertTrue(h.getBlockState(flowing).is(Blocks.WATER), "off: flowing water is left");
        LaserDrillRestore.Done on = fill(h, p, src, cols, new LaserRestore.Settings(LaserRestore.DIRT_STONE, false, 4, false, false, true),
                new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(on.placed(), 1, "on: the flowing spot");
        h.assertTrue(is(h, 6, 1, 7, Blocks.DIRT), "the flowing spot is filled");
        h.assertTrue(h.getBlockState(source).is(Blocks.WATER) && h.getBlockState(source).getFluidState().isSource(), "the source stays");
        h.assertValueEqual(off.placed(), 15 * 2 - 2, "every empty spot but the water");
        h.succeed();
    }

    /** A lava lake the seed copy can't know about: spots beside lava (or obsidian) are not filled. */
    static void lavaGuard(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 2, Blocks.DIRT, null, null, Blocks.IRON_ORE);
        h.setBlock(new BlockPos(4, 1, 6), Blocks.LAVA);
        h.setBlock(new BlockPos(2, 1, 5), Blocks.OBSIDIAN);
        LaserDrillRestore.Done d = fill(h, p, new FakeSource(seed, LaserRestore.Verdict.OK, false), cols, LaserRestore.DIRT_STONE, new ArrayList<>(),
                new ArrayList<>());
        for (BlockPos q : new BlockPos[]{new BlockPos(3, 1, 6), new BlockPos(5, 1, 6), new BlockPos(4, 1, 5), new BlockPos(4, 1, 7), new BlockPos(4, 2, 6),
                new BlockPos(3, 1, 5), new BlockPos(2, 2, 5), new BlockPos(2, 1, 6)})
            h.assertTrue(h.getBlockState(q).isAir(), "beside lava or obsidian stays open: " + q);
        h.assertTrue(is(h, 6, 1, 7, Blocks.DIRT), "away from it, filled");
        h.assertValueEqual(d.placed(), 30 - 2 - 8, "all but the lava, the obsidian and their neighbours");
        h.succeed();
    }

    /**
     * The hole highlight: the spots a fill would place (topsoil and all) are listed without anything placed; after the
     * fill they are gone. The drill's own aim gives the spots ({@link LaserDrillItem#restoreHoles}).
     */
    static void highlight(GameTestHelper h) {
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        FakePlayer p = player(h, stack);
        LaserDrills.State s = LaserDrills.of(p);
        for (int x = 3; x <= 5; x++) for (int z = 4; z <= 6; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(new BlockPos(4, 0, 4), Blocks.AIR);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.STONE);
        s.restoreSource = new FakeSource(new FakeCopy(h, 1, Blocks.DIRT, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
        aim(h, p, new BlockPos(4, 1, 5));
        LaserDrillItem item = (LaserDrillItem) stack.getItem();
        List<BlockPos> holes = LaserDrillItem.restoreHoles(h.getLevel(), p, stack, item.tier, s);
        h.assertValueEqual(holes.size(), 2, "the two spots of the hole");
        h.assertTrue(holes.contains(h.absolutePos(new BlockPos(4, 0, 4))) && holes.contains(h.absolutePos(new BlockPos(4, 1, 4))), "where the hole is");
        h.assertTrue(is(h, 4, 0, 4, Blocks.AIR), "nothing placed by the highlight");
        LaserDrillRestore.setSettings(stack, new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 1, false, false, false));
        holes = LaserDrillItem.restoreHoles(h.getLevel(), p, stack, item.tier, s);
        h.assertValueEqual(holes, List.of(h.absolutePos(new BlockPos(4, 1, 4))), "topsoil 1: only the top spot");
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT);
        p.getAbilities().instabuild = true;
        LaserDrillItem.drillTick(p, stack);
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(is(h, 4, 0, 4, Blocks.DIRT) && is(h, 4, 1, 4, Blocks.DIRT), "the hole is filled");
        // the aim now hits the new dirt, so the column in front of it (solid in this fake seed) may show instead
        List<BlockPos> after = LaserDrillItem.restoreHoles(h.getLevel(), p, stack, item.tier, s);
        h.assertTrue(!after.contains(h.absolutePos(new BlockPos(4, 0, 4))) && !after.contains(h.absolutePos(new BlockPos(4, 1, 4))), "filling clears it");
        LaserModules.setOn(stack, LaserModules.RESTORE, false);
        h.assertValueEqual(LaserDrillItem.restoreHoles(h.getLevel(), p, stack, item.tier, s).size(), 0, "Restore off: no highlight");
        h.succeed();
    }

    /**
     * The real copy: the overworld's own generator (from the registries, a fixed seed) makes chunk terrain far from
     * anything loaded, without loading or making that chunk in the level; the same seed gives the same blocks; bedrock
     * at the bottom and a top inside the world. Logs how long a copy takes.
     */
    static void realSeedCopy(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var ra = level.registryAccess();
        var settings = ra.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var preset = ra.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        NoiseBasedChunkGenerator gen = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(preset), settings);
        long seed = 437L;
        RandomState rs = RandomState.create(settings.value(), ra.lookupOrThrow(Registries.NOISE), seed);
        int minY = settings.value().noiseSettings().minY(), height = settings.value().noiseSettings().height();
        LevelHeightAccessor world = LevelHeightAccessor.create(minY, height);
        int cx = 40_000, cz = -40_000;
        h.assertTrue(!level.hasChunk(cx, cz), "the chunk is not loaded");
        long t0 = System.nanoTime();
        SeedTerrain.Copy a = SeedTerrain.make(gen, rs, seed, ra, world, level.palettedContainerFactory(), cx, cz);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        SeedTerrain.Copy b = SeedTerrain.make(gen, RandomState.create(settings.value(), ra.lookupOrThrow(Registries.NOISE), seed), seed, ra, world,
                level.palettedContainerFactory(), cx, cz);
        LogUtils.getLogger().info("Laser Restore: one seed copy took {} ms", ms);
        h.assertTrue(!level.hasChunk(cx, cz), "making the copy did not load the chunk");
        int x0 = cx << 4, z0 = cz << 4;
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                int top = a.top(x0 + x, z0 + z);
                h.assertTrue(top > minY && top < minY + height, "a top inside the world: " + top);
                h.assertValueEqual(top, b.top(x0 + x, z0 + z), "the same seed, the same top");
                h.assertTrue(a.at(x0 + x, minY, z0 + z).is(Blocks.BEDROCK), "bedrock at the bottom");
                BlockState over = a.at(x0 + x, top + 1, z0 + z);
                h.assertTrue(over.isAir() || !over.getFluidState().isEmpty(), "open over the top");
                for (int y = minY; y <= top; y += 7)
                    h.assertTrue(a.at(x0 + x, y, z0 + z) == b.at(x0 + x, y, z0 + z), "the same seed, the same blocks");
            }
        h.succeed();
    }

    // ------------------------------------------------------------------ 437c

    /** A test miner: breaks the ore (to air), counts it; {@code refuse} says no to every ore (a claim). */
    private static final class TestMiner implements LaserDrillRestore.Miner {
        final ServerLevel level;
        final boolean refuse;
        int mined;

        TestMiner(ServerLevel level, boolean refuse) {
            this.level = level;
            this.refuse = refuse;
        }

        @Override
        public boolean can() {
            return true;
        }

        @Override
        public boolean mine(BlockPos pos, BlockState state) {
            if (refuse) return false;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            mined++;
            return true;
        }
    }

    /**
     * Mine ores (Dirt and stone): every ore in the grid whose spot the seed had solid is mined and gets stone (deep down)
     * in the same step; an ore in a seed cave stays; Mine off or a miner that says no leaves every ore. (The drill's
     * own test checks nothing goes above the seed's top.)
     */
    static void mineOres(GameTestHelper h) {
        FakePlayer p = player(h, ItemStack.EMPTY);
        List<int[]> cols = area(h);
        h.setBlock(new BlockPos(3, 0, 6), Blocks.IRON_ORE);
        h.setBlock(new BlockPos(5, 0, 6), Blocks.DEEPSLATE_IRON_ORE);
        h.setBlock(new BlockPos(4, 1, 6), Blocks.COAL_ORE); // in the seed's cave: never the drill's to fill
        SeedTerrain.Copy seed = new FakeCopy(h, 4, false, new BlockPos(4, 1, 6), null, Blocks.IRON_ORE);
        FakeSource src = new FakeSource(seed, LaserRestore.Verdict.OK, false);
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        LaserRestore.Settings mine = new LaserRestore.Settings(LaserRestore.DIRT_STONE, false, 4, false, false, false, true);
        // Mine off: the ores stay (only air is filled)
        LaserDrillRestore.Done off = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4,
                new LaserRestore.Settings(LaserRestore.DIRT_STONE), LaserDrillRestore.FREE, LaserDrillRestore.NO_COST, 1000, null, 0, new ArrayList<>(),
                new ArrayList<>(), new TestMiner(h.getLevel(), false));
        h.assertValueEqual(off.mined(), 0, "Mine off: nothing mined");
        h.assertTrue(is(h, 3, 0, 6, Blocks.IRON_ORE), "Mine off: the ore stays");
        // a miner that says no (a claim): the ores stay and nothing is used up
        LaserDrillRestore.Done no = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, mine, LaserDrillRestore.FREE,
                LaserDrillRestore.NO_COST, 1000, null, 0, new ArrayList<>(), new ArrayList<>(), new TestMiner(h.getLevel(), true));
        h.assertTrue(no.mined() == 0 && no.blocked() == 2, "refused: both ores blocked");
        h.assertTrue(is(h, 3, 0, 6, Blocks.IRON_ORE) && is(h, 5, 0, 6, Blocks.DEEPSLATE_IRON_ORE), "refused: the ores stay");
        TestMiner miner = new TestMiner(h.getLevel(), false);
        List<BlockPos> at = new ArrayList<>();
        LaserDrillRestore.Done d = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, mine, LaserDrillRestore.FREE,
                LaserDrillRestore.NO_COST, 1000, null, 0, at, new ArrayList<>(), miner);
        h.assertValueEqual(d.mined(), 2, "both ores the seed had solid");
        h.assertValueEqual(miner.mined, 2, "each mined once");
        h.assertValueEqual(d.placed(), 2, "and each spot filled");
        h.assertTrue(is(h, 3, 0, 6, Blocks.STONE) && is(h, 5, 0, 6, Blocks.STONE), "ores removed, stone back (deep under the top)");
        h.assertTrue(is(h, 4, 1, 6, Blocks.COAL_ORE), "an ore in the seed's cave stays");
        h.assertTrue(at.contains(h.absolutePos(new BlockPos(3, 0, 6))), "the fill is kept for undo");
        // the highlight lists an ore it would mine
        h.setBlock(new BlockPos(6, 1, 7), Blocks.GOLD_ORE);
        List<BlockPos> holes = LaserDrillRestore.holes(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, mine, 100, null, 0);
        h.assertValueEqual(holes, List.of(h.absolutePos(new BlockPos(6, 1, 7))), "the highlight shows the ore to mine");
        h.succeed();
    }

    /**
     * Mine ores with the drill itself (a Draconic drill, Original): aimed at an ore, the grid is around the aimed block;
     * each ore is mined (its drops come out, energy is used) and stone put back from the drill's store; nothing above
     * the seed's top. Undo takes the stone back (to the inventory) and leaves the ores mined: nothing doubled, nothing lost.
     */
    static void mineAndUndo(GameTestHelper h) {
        ItemStack stack = drill(2, LaserDrillMath.capacity(u(), 2), false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        LaserDrillRestore.setSettings(stack, new LaserRestore.Settings(LaserRestore.ORIGINAL, false, 4, false, false, false, true));
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:stone", 1).plus("minecraft:cobblestone", 5));
        FakePlayer p = player(h, stack);
        LaserDrills.State s = LaserDrills.of(p);
        h.setBlock(new BlockPos(4, 0, 4), Blocks.IRON_ORE);
        h.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.COAL_ORE);
        s.restoreSource = new FakeSource(new FakeCopy(h, 2, false, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
        aim(h, p, new BlockPos(4, 2, 4));
        LaserDrillItem item = (LaserDrillItem) stack.getItem();
        long before = item.getEnergyStored(stack);
        int mined = 0;
        for (int i = 0; i < 4; i++) {
            LaserDrillItem.drillTick(p, stack);
            mined += s.lastRestore.mined();
        }
        h.assertValueEqual(mined, 2, "both ores mined");
        h.assertTrue(is(h, 4, 0, 4, Blocks.STONE) && is(h, 4, 2, 4, Blocks.STONE), "ores removed, stone back");
        h.assertTrue(is(h, 4, 1, 4, Blocks.STONE), "the stone between untouched");
        h.assertTrue(is(h, 4, 3, 4, Blocks.AIR) && is(h, 4, 4, 4, Blocks.AIR), "nothing above the seed's top");
        h.assertValueEqual(LaserDrillRestore.store(stack), LaserRestore.Store.EMPTY.plus("minecraft:cobblestone", 4), "the store's stone, then a cobblestone");
        h.assertTrue(item.getEnergyStored(stack) < before, "it used energy");
        int raw = drops(h, p, Items.RAW_IRON), coal = drops(h, p, Items.COAL);
        h.assertTrue(raw >= 1 && coal >= 1, "the ores' drops came out: " + raw + " raw iron, " + coal + " coal");
        LaserDrillUndo.endDig(p);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertTrue(r.restore(), "the restore is undone");
        h.assertValueEqual(r.restored(), 2, "both stones taken back");
        h.assertTrue(is(h, 4, 0, 4, Blocks.AIR) && is(h, 4, 2, 4, Blocks.AIR), "the ores stay mined");
        h.assertTrue(p.getInventory().countItem(Items.STONE) == 1 && p.getInventory().countItem(Items.COBBLESTONE) == 1, "the stone and cobblestone given back");
        h.assertValueEqual(drops(h, p, Items.RAW_IRON), raw, "no ore came back to be mined twice");
        h.succeed();
    }

    /** Items of {@code item} in the player's inventory and on the ground of the test. */
    private static int drops(GameTestHelper h, FakePlayer p, net.minecraft.world.item.Item item) {
        int n = p.getInventory().countItem(item);
        var box = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(9, 5, 9).inflate(2);
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box))
            if (e.getItem().is(item)) n += e.getItem().getCount();
        return n;
    }

    /**
     * The Restore store: a drill with the module fitted (switched off, so it digs) and Keep fill on puts the dirt it digs in its store
     * instead of dropping it; the store keeps only dirt and stone, up to its size; it survives save and load.
     */
    static void storeCollects(GameTestHelper h) {
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        LaserModules.setOn(stack, LaserModules.RESTORE, false);
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT.withKeep(true)); // #479: Keep fill
        FakePlayer p = player(h, stack);
        LaserDrillGameTests.wall(h, p, Blocks.DIRT);
        for (int i = 0; i < 60 && !h.getBlockState(new BlockPos(4, 2, 4)).isAir(); i++) LaserDrillItem.drillTick(p, stack);
        h.assertTrue(h.getBlockState(new BlockPos(4, 2, 4)).isAir(), "the dirt is dug");
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:dirt"), 1, "the dirt went into the store");
        h.assertValueEqual(drops(h, p, Items.DIRT), 0, "not dropped too");
        // only dirt and stone, up to the size
        List<ItemStack> drops = List.of(new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.DIRT, 5));
        h.assertValueEqual(LaserDrillRestore.collect(stack, drops, 4), 3, "room for 3 more under a size of 4");
        h.assertTrue(drops.get(0).getCount() == 7 && drops.get(1).getCount() == 2 && drops.get(2).getCount() == 5, "the rest goes where drops go");
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), 4, "full");
        // saved and loaded with the drill
        ItemStack loaded = LaserPowerGameTests.saveAndLoad(h, stack);
        h.assertValueEqual(LaserDrillRestore.store(loaded), LaserDrillRestore.store(stack), "the store survives save and load");
        h.assertValueEqual(LaserDrillRestore.store(loaded).count("minecraft:cobblestone"), 3, "with its counts");
        LaserDrillRestore.setSettings(stack, new LaserRestore.Settings(LaserRestore.DIRT_STONE, false, 4, false, false, false, true));
        h.assertTrue(LaserDrillRestore.settings(LaserPowerGameTests.saveAndLoad(h, stack)).mine(), "Mine ores is saved too");
        h.assertTrue(!LaserDrillRestore.settings(LaserPowerGameTests.saveAndLoad(h, drill(1, 0, false))).mine(), "a drill without it: off");
        h.succeed();
    }

    // ------------------------------------------------------------------ #479: Keep fill

    /** A drill of {@code tier} with a 3x3 grid, full energy, a Restore module (switched off, so it digs) and Keep fill {@code keep}. */
    private static ItemStack keepDrill(int tier, boolean keep, String... more) {
        ItemStack stack = drill(tier, LaserDrillMath.capacity(u(), tier), true);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        for (String m : more) install(stack, LaserModuleGameTests.module(m));
        LaserModules.setOn(stack, LaserModules.RESTORE, false);
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT.withKeep(keep));
        return stack;
    }

    /** Digs the 3x3 wall of {@code block} (holding use until it is gone), then lets go. */
    private static void dig(GameTestHelper h, FakePlayer p, ItemStack stack, Block block) {
        LaserDrillGameTests.wall(h, p, block);
        for (int i = 0; i < 400 && LaserDrillGameTests.count(h, block) > 0; i++) LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(LaserDrillGameTests.count(h, block), 0, "the " + block + " wall is dug");
        LaserDrillUndo.endDig(p);
    }

    /**
     * #479: Keep fill off (the default, and an old drill): the dug dirt goes where drops go, the store stays empty.
     * Switched on: the next dig's dirt goes into the store, nothing dropped; a surface block (sand) too; an old drill's
     * settings (no Keep fill saved) read off, and Keep fill is saved with the drill.
     */
    static void keepFillOnOff(GameTestHelper h) {
        ItemStack stack = keepDrill(1, false);
        FakePlayer p = player(h, stack);
        dig(h, p, stack, Blocks.DIRT);
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), 0, "Keep fill off: nothing kept");
        h.assertValueEqual(drops(h, p, Items.DIRT), 9, "the dirt dropped as before");
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(9, 5, 9).inflate(2))) e.discard();
        p.getInventory().clearContent();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        LaserDrillRestore.setSettings(stack, LaserRestore.step(LaserDrillRestore.settings(stack), LaserRestore.OPT_KEEP, 1));
        h.assertTrue(LaserDrillRestore.keepsFill(stack), "Keep fill on");
        dig(h, p, stack, Blocks.DIRT);
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:dirt"), 9, "Keep fill on: the dirt went into the store");
        h.assertValueEqual(drops(h, p, Items.DIRT), 0, "not dropped too");
        dig(h, p, stack, Blocks.SAND);
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:sand"), 9, "#477's surface blocks too");
        h.assertValueEqual(drops(h, p, Items.SAND), 0, "no sand dropped");
        h.assertTrue(LaserDrillRestore.settings(LaserPowerGameTests.saveAndLoad(h, stack)).keep(), "Keep fill is saved");
        ItemStack old = drill(1, 0, false);
        LaserDrillRestore.setSettings(old, new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 2, false, false, false, true, false));
        h.assertFalse(LaserDrillRestore.settings(LaserPowerGameTests.saveAndLoad(h, old)).keep(), "an old drill's settings: Keep fill off");
        h.assertTrue(LaserDrillRestore.settings(LaserPowerGameTests.saveAndLoad(h, old)).mine(), "and the rest as saved");
        // the strip's packet: taken while a Restore module is fitted, refused without one
        ItemStack plain = drill(1, 0, false);
        FakePlayer q = player(h, plain);
        h.assertFalse(LaserDrillNet.set(plain, 1, LaserDrillMath.K_RESTORE, LaserRestore.Settings.DEFAULT.withKeep(true).pack()), "no Restore module: refused");
        h.assertFalse(LaserDrillRestore.keepsFill(q.getMainHandItem()), "and nothing kept");
        ItemStack fresh = keepDrill(1, false);
        h.assertTrue(LaserDrillNet.set(fresh, 1, LaserDrillMath.K_RESTORE, LaserRestore.Settings.DEFAULT.withKeep(true).pack()), "the tile's packet is taken");
        h.assertTrue(LaserDrillRestore.keepsFill(fresh), "a Wyvern drill may keep fill");
        h.succeed();
    }

    /** #479: the store takes only up to its size ({@code restoreStore}); the rest of the dig goes where drops go. */
    static void keepFillCap(GameTestHelper h) {
        int cap = LaserDrillConfig.restoreStore();
        ItemStack stack = keepDrill(1, true);
        int room = Math.min(4, cap);
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:cobblestone", cap - room));
        FakePlayer p = player(h, stack);
        dig(h, p, stack, Blocks.DIRT);
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), cap, "the store is full");
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:dirt"), room, "it took what fit");
        h.assertValueEqual(drops(h, p, Items.DIRT), 9 - room, "the rest dropped");
        h.succeed();
    }

    /**
     * #479: the store takes the drops as mined, before Smelt: with a Smelt module, dug cobblestone goes into the store as
     * cobblestone and sand as sand (not stone and glass); what isn't fill (an ore) is still smelted.
     */
    static void keepFillBeforeSmelt(GameTestHelper h) {
        ItemStack stack = keepDrill(2, true, "draconic_laser_smelt");
        h.assertTrue(LaserModules.active(stack).smelt(), "Smelt on");
        FakePlayer p = player(h, stack);
        dig(h, p, stack, Blocks.COBBLESTONE);
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:cobblestone"), 9, "cobblestone kept as cobblestone");
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:stone"), 0, "not smelted first");
        dig(h, p, stack, Blocks.SAND);
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:sand"), 9, "sand kept as sand");
        h.assertValueEqual(drops(h, p, Items.GLASS), 0, "no glass");
        dig(h, p, stack, Blocks.IRON_ORE);
        h.assertTrue(drops(h, p, Items.IRON_INGOT) >= 9, "an ore is not fill: smelted as before");
        h.succeed();
    }

    /**
     * #479: Undo of a dig whose dirt Keep fill put in the store: the inventory's dirt first, then the store's; all nine
     * back, nothing made or lost. Take out still empties the store into the inventory.
     */
    static void keepFillUndo(GameTestHelper h) {
        ItemStack stack = keepDrill(1, true);
        FakePlayer p = player(h, stack);
        dig(h, p, stack, Blocks.DIRT);
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:dirt"), 9, "kept");
        p.getInventory().add(new ItemStack(Items.DIRT, 2));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.status(), LaserDrillUndo.Status.DONE, "undone");
        h.assertValueEqual(r.restored(), 9, "all nine back");
        h.assertValueEqual(LaserDrillGameTests.count(h, Blocks.DIRT), 9, "the wall is whole again");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 0, "the inventory's two first");
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:dirt"), 2, "then seven from the store");
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 0), LaserDrillRestore.TakeOut.ALL, "Take out as before");
        h.assertTrue(p.getInventory().countItem(Items.DIRT) == 2 && LaserDrillRestore.store(stack).total() == 0, "the last two out");
        h.succeed();
    }

    /** #479: dig, then restore: the dirt Keep fill kept fills the holes, from the store, the inventory untouched. */
    static void keepFillRoundTrip(GameTestHelper h) {
        ItemStack stack = keepDrill(1, true);
        FakePlayer p = player(h, stack);
        dig(h, p, stack, Blocks.DIRT);
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), 9, "nine dirt kept");
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        List<int[]> cols = area(h);
        SeedTerrain.Copy seed = new FakeCopy(h, 1, true, null, null, Blocks.IRON_ORE);
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        LaserDrillRestore.Done d = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), new FakeSource(seed, LaserRestore.Verdict.OK, false), cols,
                y0, y0 + 4, LaserRestore.DIRT_STONE, LaserDrillRestore.stored(stack, LaserDrillRestore.inventory(p)), LaserDrillRestore.NO_COST, 9, null, 0,
                new ArrayList<>(), new ArrayList<>());
        h.assertValueEqual(d.placed(), 9, "nine grass tops back");
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), 0, "all from the store");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 64, "the inventory untouched");
        h.succeed();
    }

    /** Filling takes from the store first, then the inventory; an item given back goes back where it came from; nothing is free. */
    static void storeOrder(GameTestHelper h) {
        ItemStack stack = drill(1, LaserDrillMath.capacity(u(), 1), false);
        FakePlayer p = player(h, stack);
        p.getInventory().add(new ItemStack(Items.DIRT, 2));
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 1));
        LaserDrillRestore.Filler f = LaserDrillRestore.stored(stack, LaserDrillRestore.inventory(p));
        h.assertValueEqual(f.take(List.of(Items.DIRT)), Items.DIRT, "one dirt");
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), 0, "from the store first");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 2, "the inventory not yet");
        f.giveBack(Items.DIRT);
        h.assertValueEqual(LaserDrillRestore.store(stack).count("minecraft:dirt"), 1, "given back to the store it came from");
        f.take(List.of(Items.DIRT));
        h.assertValueEqual(f.take(List.of(Items.DIRT)), Items.DIRT, "then the inventory");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 1, "one from the inventory");
        f.giveBack(Items.DIRT);
        h.assertTrue(p.getInventory().countItem(Items.DIRT) == 2 && LaserDrillRestore.store(stack).total() == 0, "given back to the inventory it came from");
        // a list of choices: the store's kind wins even when the inventory has the first
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:cobblestone", 1));
        p.getInventory().add(new ItemStack(Items.STONE, 1));
        h.assertValueEqual(f.take(List.of(Items.STONE, Items.COBBLESTONE)), Items.COBBLESTONE, "the store first");
        h.assertValueEqual(f.take(List.of(Items.STONE, Items.COBBLESTONE)), Items.STONE, "then the inventory");
        h.assertTrue(f.take(List.of(Items.STONE, Items.COBBLESTONE)) == null, "nothing is free");
        h.succeed();
    }

    /**
     * #467: Take out moves the whole store into the inventory (onto the stack already there, then empty slots): every
     * block once, the store left empty. A second Take out (the packet sent twice) finds it empty and gives nothing.
     * No drill in that hand, or a hand that isn't one, is refused.
     */
    static void takeOut(GameTestHelper h) {
        ItemStack stack = drill(1, 0, false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        FakePlayer p = player(h, stack);
        p.getInventory().setItem(5, new ItemStack(Items.DIRT, 10));
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 100).plus("minecraft:cobblestone", 70));
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 0), LaserDrillRestore.TakeOut.ALL, "all out");
        h.assertValueEqual(LaserDrillRestore.store(stack).total(), 0, "the store is empty");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 110, "100 dirt added to the 10");
        h.assertValueEqual(p.getInventory().getItem(5).getCount(), 64, "the stack there filled first");
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 70, "70 cobblestone");
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 0), LaserDrillRestore.TakeOut.EMPTY, "again: the store is empty");
        h.assertTrue(p.getInventory().countItem(Items.DIRT) == 110 && p.getInventory().countItem(Items.COBBLESTONE) == 70, "nothing made twice");
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 1), LaserDrillRestore.TakeOut.REFUSED, "no drill in the off hand");
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 2), LaserDrillRestore.TakeOut.REFUSED, "no such hand");
        h.succeed();
    }

    /**
     * #467: an inventory with room for 68 dirt: those go out, the other 32 dirt and the 70 cobblestone stay in the store
     * (nothing dropped, nothing lost); with no room at all nothing moves. A renamed dirt stack is not added to.
     */
    static void takeOutPartial(GameTestHelper h) {
        ItemStack stack = drill(1, 0, false);
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        FakePlayer p = player(h, stack);
        var slots = p.getInventory().getNonEquipmentItems();
        for (int i = 1; i < slots.size(); i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        ItemStack named = new ItemStack(Items.DIRT, 1);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("keep"));
        p.getInventory().setItem(33, named);
        p.getInventory().setItem(34, new ItemStack(Items.DIRT, 60));
        p.getInventory().setItem(35, ItemStack.EMPTY);
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 100).plus("minecraft:cobblestone", 70));
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 0), LaserDrillRestore.TakeOut.PART, "part out");
        LaserRestore.Store left = LaserDrillRestore.store(stack);
        h.assertValueEqual(left.count("minecraft:dirt"), 32, "32 dirt stay");
        h.assertValueEqual(left.count("minecraft:cobblestone"), 70, "the cobblestone stays");
        h.assertValueEqual(p.getInventory().getItem(33).getCount(), 1, "the renamed stack is left alone");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT) - 1 + left.count("minecraft:dirt"), 160, "dirt: 60 + 100 in all, no more, no less");
        h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4)).isEmpty(),
                "nothing dropped");
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 0), LaserDrillRestore.TakeOut.FULL, "full: nothing moves");
        h.assertValueEqual(LaserDrillRestore.store(stack), left, "the store as it was");
        h.succeed();
    }

    /**
     * The tier table: a Wyvern drill works with Dirt and stone, Topsoil and Mine ores only (the rest locked, saved as it
     * was); Draconic adds Original and Plants; Chaotic adds Flowing water; the Creative drill has everything. The wheel
     * can't switch a locked option on.
     */
    static void tiers(GameTestHelper h) {
        LaserRestore.Settings all = new LaserRestore.Settings(LaserRestore.ORIGINAL, true, 3, true, true, true, true);
        ItemStack wyvern = drill(1, 0, false), draconic = drill(2, 0, false), chaotic = drill(3, 0, false);
        ItemStack creative = new ItemStack(LaserDrills.CREATIVE.get());
        for (ItemStack st : List.of(wyvern, draconic, chaotic)) install(st, LaserModuleGameTests.module("wyvern_laser_restore"));
        for (ItemStack st : List.of(wyvern, draconic, chaotic, creative)) LaserDrillRestore.setSettings(st, all);
        h.assertValueEqual(LaserDrillRestore.effective(wyvern), new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 3, false, false, false, true),
                "Wyvern: dirt and stone, topsoil, mine ores");
        h.assertValueEqual(LaserDrillRestore.effective(draconic), new LaserRestore.Settings(LaserRestore.ORIGINAL, true, 3, true, true, false, true),
                "Draconic: Original and plants, no flowing water");
        h.assertValueEqual(LaserDrillRestore.effective(chaotic), all, "Chaotic: everything");
        h.assertValueEqual(LaserDrillRestore.effective(creative), all, "the Creative drill: everything");
        h.assertValueEqual(LaserDrillRestore.settings(wyvern), all, "what is saved stays (a drill fused up gets it back)");
        // the wheel's packet on a Wyvern drill: a locked option keeps its value, an allowed one changes
        ItemStack w2 = drill(1, 0, false);
        install(w2, LaserModuleGameTests.module("wyvern_laser_restore"));
        h.assertTrue(LaserDrillNet.set(w2, 1, LaserDrillMath.K_RESTORE, all.pack()), "the packet is taken");
        h.assertValueEqual(LaserDrillRestore.settings(w2), new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 3, false, false, false, true),
                "Original, plants and flowing water stay off on a Wyvern drill");
        ItemStack d2 = drill(2, 0, false);
        install(d2, LaserModuleGameTests.module("wyvern_laser_restore"));
        LaserDrillNet.set(d2, 2, LaserDrillMath.K_RESTORE, all.pack());
        h.assertValueEqual(LaserDrillRestore.settings(d2).material(), LaserRestore.ORIGINAL, "Draconic: Original");
        h.assertTrue(!LaserDrillRestore.settings(d2).flowing(), "Draconic: no flowing water");
        h.succeed();
    }
}
