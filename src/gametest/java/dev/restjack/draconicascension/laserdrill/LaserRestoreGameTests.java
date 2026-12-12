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
                new DAGameTests.Test("laser_restore_highlight", DAGameTests.AIR_9x5x9, 20, LaserRestoreGameTests::highlight));
    }

    // ------------------------------------------------------------------ a fake seed

    /**
     * A seed copy in test coordinates: solid from relative y 0 up to {@code top} (grass on top when {@code grass}, stone below),
     * air above; air at {@code cave}; {@code ore} at {@code oreAt}.
     */
    private record FakeCopy(int y0, int top, boolean grass, @Nullable BlockPos cave, @Nullable BlockPos oreAt, Block ore) implements SeedTerrain.Copy {
        /** {@code cave} and {@code oreAt} relative; kept as world positions. */
        FakeCopy(GameTestHelper h, int top, boolean grass, @Nullable BlockPos cave, @Nullable BlockPos oreAt, Block ore) {
            this(h.absolutePos(BlockPos.ZERO).getY(), h.absolutePos(BlockPos.ZERO).getY() + top, grass, cave == null ? null : h.absolutePos(cave),
                    oreAt == null ? null : h.absolutePos(oreAt), ore);
        }

        @Override
        public BlockState at(int x, int y, int z) {
            BlockPos at = new BlockPos(x, y, z);
            if (y < y0 || at.equals(cave)) return Blocks.AIR.defaultBlockState(); // only the test's own space
            if (at.equals(oreAt)) return ore.defaultBlockState();
            if (y > top) return Blocks.AIR.defaultBlockState();
            return (y == top && grass ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return top;
        }
    }

    /** A source that always has {@code copy} ready, with the verdict given (null: still being made). */
    private record FakeSource(SeedTerrain.@Nullable Copy copy, LaserRestore.@Nullable Verdict verdict, boolean failed) implements SeedTerrain.Source {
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
        s.restoreSource = new FakeSource(new FakeCopy(h, 1, false, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
        aim(h, p, new BlockPos(4, 1, 5));
        LaserDrillItem item = (LaserDrillItem) stack.getItem();
        long before = item.getEnergyStored(stack);
        var t1 = LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(t1.broken(), 1, "one block a tick (1x1)");
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(is(h, 4, 0, 4, Blocks.DIRT) && is(h, 4, 1, 4, Blocks.DIRT), "the hole is filled with dirt (the seed's top was stone)");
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
        SeedTerrain.Copy seed = new FakeCopy(h, 2, false, null, null, Blocks.IRON_ORE);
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
        SeedTerrain.Copy seed = new FakeCopy(h, 2, false, null, null, Blocks.IRON_ORE);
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
        s.restoreSource = new FakeSource(new FakeCopy(h, 1, false, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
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
}
