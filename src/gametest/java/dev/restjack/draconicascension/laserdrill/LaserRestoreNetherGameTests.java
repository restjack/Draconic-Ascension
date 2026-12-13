package dev.restjack.draconicascension.laserdrill;

import com.mojang.logging.LogUtils;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;

/**
 * #481: Laser Restore's Dirt and stone on bare peaks, in the Nether and in the End. Like {@link LaserRestoreGameTests},
 * each test gives its own seed copy (the test world is flat); the real Nether and End generators are checked on their
 * own, far from anything loaded.
 */
public final class LaserRestoreNetherGameTests {
    private LaserRestoreNetherGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_restore_peaks", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::peaks),
                new DAGameTests.Test("laser_restore_nether_wastes", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::netherWastes),
                new DAGameTests.Test("laser_restore_nether_soul", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::netherSoul),
                new DAGameTests.Test("laser_restore_nether_forests", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::netherForests),
                new DAGameTests.Test("laser_restore_nether_basalt", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::netherBasalt),
                new DAGameTests.Test("laser_restore_nether_never", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::netherNever),
                new DAGameTests.Test("laser_restore_nether_seed_check", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::netherSeedCheck),
                new DAGameTests.Test("laser_restore_end", DAGameTests.AIR_9x5x9, 20, LaserRestoreNetherGameTests::end),
                new DAGameTests.Test("laser_restore_real_nether_copy", DAGameTests.AIR_5x4x5, 400, LaserRestoreNetherGameTests::realNetherCopy),
                new DAGameTests.Test("laser_restore_real_end_copy", DAGameTests.AIR_5x4x5, 400, LaserRestoreNetherGameTests::realEndCopy));
    }

    /** How far over the test's floor a {@link LayerCopy}'s roof starts (out of the fill's window). */
    private static final int ROOF = 40;

    /**
     * A seed column in test coordinates: {@code layers} from relative y {@code top} down (the last one repeats down to y
     * 0), air over the top. With {@code ceiling} (the Nether) a netherrack roof over it from {@link #ROOF} with bedrock
     * on its top, and {@link #top} gives the roof's top: the fill must count depths from the floor's own run.
     */
    record LayerCopy(int y0, int top, List<Block> layers, boolean ceiling) implements SeedTerrain.Copy {
        LayerCopy(GameTestHelper h, int top, boolean ceiling, Block... layers) {
            this(h.absolutePos(BlockPos.ZERO).getY(), h.absolutePos(BlockPos.ZERO).getY() + top, List.of(layers), ceiling);
        }

        @Override
        public BlockState at(int x, int y, int z) {
            if (y < y0) return Blocks.AIR.defaultBlockState();
            if (ceiling && y >= y0 + ROOF) return (y == y0 + ROOF + 4 ? Blocks.BEDROCK : y > y0 + ROOF + 4 ? Blocks.AIR : Blocks.NETHERRACK).defaultBlockState();
            if (y > top) return Blocks.AIR.defaultBlockState();
            return layers.get(Math.min(top - y, layers.size() - 1)).defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return ceiling ? y0 + ROOF + 4 : top;
        }

        @Override
        public boolean ceiling() {
            return ceiling;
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

    /** Opens y 1 to 4 of the area again. */
    private static void clear(GameTestHelper h) {
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++)
                for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    }

    /** Fills y 0 to 4 of the area from {@code copy}, from {@code filler} (FREE: anything, nothing taken). */
    private static LaserDrillRestore.Done fill(GameTestHelper h, FakePlayer p, SeedTerrain.Copy copy, LaserRestore.Settings set,
                                               LaserDrillRestore.Filler filler, List<int[]> cols) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        return LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), new LaserRestoreGameTests.FakeSource(copy, LaserRestore.Verdict.OK, false), cols,
                y0, y0 + 4, set, filler, LaserDrillRestore.NO_COST, 1000, null, 0, new ArrayList<>(), new ArrayList<>());
    }

    private static LaserDrillRestore.Done free(GameTestHelper h, SeedTerrain.Copy copy, int material, List<int[]> cols) {
        return fill(h, player(h, ItemStack.EMPTY), copy, new LaserRestore.Settings(material), LaserDrillRestore.FREE, cols);
    }

    private static void assertColumns(GameTestHelper h, int y, Block b, String what) {
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                BlockState st = h.getBlockState(new BlockPos(x, y, z));
                h.assertTrue(st.is(b), what + " at " + x + "," + y + "," + z + ": " + st);
            }
    }

    private static int count(FakePlayer p, Item item) {
        return p.getInventory().countItem(item);
    }

    // ------------------------------------------------------------------ peaks

    /**
     * Bare stone tops (a stony peak, andesite and tuff, stone under gravel, snow, calcite or packed ice) come back as
     * stone, from stone or cobblestone, never dirt or grass; Original still puts the seed's own block.
     */
    static void peaks(GameTestHelper h) {
        List<int[]> cols = area(h);
        FakePlayer p = player(h, ItemStack.EMPTY);
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        LaserDrillRestore.Done d = fill(h, p, new LayerCopy(h, 3, false, Blocks.STONE), new LaserRestore.Settings(LaserRestore.DIRT_STONE),
                LaserDrillRestore.inventory(p), cols);
        h.assertValueEqual(d.placed(), 45, "three a column");
        for (int y = 1; y <= 3; y++) assertColumns(h, y, Blocks.STONE, "a stony peak: stone");
        assertColumns(h, 4, Blocks.AIR, "nothing over the top");
        h.assertValueEqual(count(p, Items.DIRT), 64, "no dirt used");
        h.assertValueEqual(count(p, Items.COBBLESTONE), 64 - 45, "stone from cobblestone");

        clear(h);
        h.assertValueEqual(free(h, new LayerCopy(h, 3, false, Blocks.ANDESITE, Blocks.TUFF, Blocks.DIORITE), LaserRestore.DIRT_STONE, cols).placed(), 45, "andesite");
        for (int y = 1; y <= 3; y++) assertColumns(h, y, Blocks.STONE, "the stone family as stone");

        Block[][] tops = {{Blocks.GRAVEL, Blocks.GRAVEL}, {Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK}, {Blocks.CALCITE, Blocks.CALCITE},
                {Blocks.PACKED_ICE, Blocks.SNOW_BLOCK}};
        for (Block[] t : tops) {
            clear(h);
            h.assertValueEqual(free(h, new LayerCopy(h, 3, false, t[0], Blocks.STONE), LaserRestore.DIRT_STONE, cols).placed(), 45, t[0] + " on stone");
            assertColumns(h, 3, t[1], t[0] + " on top");
            assertColumns(h, 2, Blocks.STONE, "stone under " + t[0]);
            assertColumns(h, 1, Blocks.STONE, "stone under " + t[0]);
        }

        clear(h);
        free(h, new LayerCopy(h, 3, false, Blocks.ANDESITE), LaserRestore.ORIGINAL, cols);
        for (int y = 1; y <= 3; y++) assertColumns(h, y, Blocks.ANDESITE, "Original: the seed's own block");
        h.succeed();
    }

    // ------------------------------------------------------------------ the Nether

    /**
     * Nether wastes: netherrack only from netherrack (with dirt and stone only, the spots are missing and netherrack is
     * named); under the roof, Topsoil counts from the floor's top, not the roof.
     */
    static void netherWastes(GameTestHelper h) {
        List<int[]> cols = area(h);
        FakePlayer p = player(h, ItemStack.EMPTY);
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        LayerCopy wastes = new LayerCopy(h, 3, true, Blocks.NETHERRACK);
        LaserRestore.Settings set = new LaserRestore.Settings(LaserRestore.DIRT_STONE);
        LaserDrillRestore.Done d = fill(h, p, wastes, set, LaserDrillRestore.inventory(p), cols);
        h.assertValueEqual(d.placed(), 0, "no netherrack: nothing");
        h.assertTrue(d.missing() > 0 && d.missingItem() == Items.NETHERRACK, "the missing item is netherrack");
        h.assertTrue(count(p, Items.DIRT) == 64 && count(p, Items.COBBLESTONE) == 64, "no dirt or stone in the Nether");
        p.getInventory().add(new ItemStack(Items.NETHERRACK, 64));
        d = fill(h, p, wastes, set, LaserDrillRestore.inventory(p), cols);
        h.assertValueEqual(d.placed(), 45, "every spot");
        for (int y = 1; y <= 3; y++) assertColumns(h, y, Blocks.NETHERRACK, "netherrack");
        assertColumns(h, 4, Blocks.AIR, "nothing over the floor's top");
        h.assertValueEqual(count(p, Items.NETHERRACK), 64 - 45, "one netherrack a block");

        clear(h);
        d = fill(h, p, wastes, new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 1, false, false, false), LaserDrillRestore.FREE, cols);
        h.assertValueEqual(d.placed(), 15, "Topsoil, one layer: the floor's top only");
        assertColumns(h, 3, Blocks.NETHERRACK, "the top layer");
        assertColumns(h, 2, Blocks.AIR, "under it left");
        h.succeed();
    }

    /** Soul sand valleys: soul sand on top, soul soil under it. */
    static void netherSoul(GameTestHelper h) {
        List<int[]> cols = area(h);
        LaserDrillRestore.Done d = free(h, new LayerCopy(h, 3, true, Blocks.SOUL_SAND, Blocks.SOUL_SOIL), LaserRestore.DIRT_STONE, cols);
        h.assertValueEqual(d.placed(), 45, "three a column");
        assertColumns(h, 3, Blocks.SOUL_SAND, "soul sand");
        assertColumns(h, 2, Blocks.SOUL_SOIL, "soul soil");
        assertColumns(h, 1, Blocks.SOUL_SOIL, "soul soil");
        h.succeed();
    }

    /** Crimson and warped forests: nylium on top (its own item first, else netherrack, as grass from dirt), netherrack under. */
    static void netherForests(GameTestHelper h) {
        List<int[]> cols = area(h);
        FakePlayer p = player(h, ItemStack.EMPTY);
        p.getInventory().add(new ItemStack(Items.NETHERRACK, 64));
        LaserDrillRestore.Done d = fill(h, p, new LayerCopy(h, 3, true, Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK),
                new LaserRestore.Settings(LaserRestore.DIRT_STONE), LaserDrillRestore.inventory(p), cols);
        h.assertValueEqual(d.placed(), 45, "every spot");
        assertColumns(h, 3, Blocks.CRIMSON_NYLIUM, "crimson nylium from netherrack");
        assertColumns(h, 2, Blocks.NETHERRACK, "netherrack under it");
        h.assertValueEqual(count(p, Items.NETHERRACK), 64 - 45, "one netherrack a block");

        clear(h);
        p.getInventory().add(new ItemStack(Items.NETHERRACK, 64));
        p.getInventory().add(new ItemStack(Items.WARPED_NYLIUM, 20));
        int rack = count(p, Items.NETHERRACK);
        d = fill(h, p, new LayerCopy(h, 3, true, Blocks.WARPED_NYLIUM, Blocks.NETHERRACK), new LaserRestore.Settings(LaserRestore.DIRT_STONE),
                LaserDrillRestore.inventory(p), cols);
        h.assertValueEqual(d.placed(), 45, "every spot");
        assertColumns(h, 3, Blocks.WARPED_NYLIUM, "warped nylium");
        h.assertValueEqual(count(p, Items.WARPED_NYLIUM), 5, "its own item first");
        h.assertValueEqual(count(p, Items.NETHERRACK), rack - 30, "netherrack for the rest");
        h.succeed();
    }

    /** Basalt deltas: basalt and blackstone, as the seed had them. */
    static void netherBasalt(GameTestHelper h) {
        List<int[]> cols = area(h);
        LaserDrillRestore.Done d = free(h, new LayerCopy(h, 3, true, Blocks.BASALT, Blocks.BLACKSTONE), LaserRestore.DIRT_STONE, cols);
        h.assertValueEqual(d.placed(), 45, "three a column");
        assertColumns(h, 3, Blocks.BASALT, "basalt");
        assertColumns(h, 2, Blocks.BLACKSTONE, "blackstone");
        assertColumns(h, 1, Blocks.BLACKSTONE, "blackstone");
        h.succeed();
    }

    /** Bedrock (the roof) is never put back, in either material; glowstone and magma come back as netherrack. */
    static void netherNever(GameTestHelper h) {
        List<int[]> cols = area(h);
        for (int material : new int[]{LaserRestore.DIRT_STONE, LaserRestore.ORIGINAL}) {
            clear(h);
            free(h, new LayerCopy(h, 3, true, Blocks.NETHERRACK, Blocks.NETHERRACK, Blocks.BEDROCK), material, cols);
            assertColumns(h, 3, Blocks.NETHERRACK, "netherrack");
            assertColumns(h, 1, Blocks.AIR, "bedrock is never put back (material " + material + ")");
        }
        clear(h);
        free(h, new LayerCopy(h, 3, true, Blocks.GLOWSTONE, Blocks.MAGMA_BLOCK), LaserRestore.DIRT_STONE, cols);
        for (int y = 1; y <= 3; y++) assertColumns(h, y, Blocks.NETHERRACK, "glowstone and magma as netherrack");
        h.succeed();
    }

    /**
     * Under a roof the seed check compares the ground under it, not the roof: a floor at y 1 and a roof at y 4 agree
     * with a roofed copy whose ground's top is y 1; without the roof rule the roof reads as ground over the seed's.
     */
    static void netherSeedCheck(GameTestHelper h) {
        List<int[]> cols = area(h);
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.NETHERRACK);
                h.setBlock(new BlockPos(x, 4, z), Blocks.NETHERRACK);
            }
        int floor = h.absolutePos(new BlockPos(0, 1, 0)).getY();
        h.assertValueEqual(SeedTerrain.ground(h.getLevel(), cols.getFirst()[0], cols.getFirst()[1], true), floor, "the ground under the roof");
        h.assertValueEqual(SeedTerrain.ground(h.getLevel(), cols.getFirst()[0], cols.getFirst()[1], false), floor + 3, "the roof, without the rule");
        h.assertValueEqual(SeedTerrain.check(h.getLevel(), (x, z) -> roofed(floor, true), cols), LaserRestore.Verdict.OK, "a roofed copy agrees");
        h.assertValueEqual(SeedTerrain.check(h.getLevel(), (x, z) -> roofed(floor, false), cols), LaserRestore.Verdict.MISMATCH,
                "read as open sky, the roof is higher than the seed's ground");
        h.succeed();
    }

    /** A copy whose ground's top is {@code floor} (the check only asks the top). */
    private static SeedTerrain.Copy roofed(int floor, boolean ceiling) {
        return new SeedTerrain.Copy() {
            @Override
            public BlockState at(int x, int y, int z) {
                return y <= floor ? Blocks.NETHERRACK.defaultBlockState() : Blocks.AIR.defaultBlockState();
            }

            @Override
            public int top(int x, int z) {
                return floor;
            }

            @Override
            public boolean ceiling() {
                return ceiling;
            }
        };
    }

    // ------------------------------------------------------------------ the End

    /** The End: end stone only from end stone (dirt and stone are not used). */
    static void end(GameTestHelper h) {
        List<int[]> cols = area(h);
        FakePlayer p = player(h, ItemStack.EMPTY);
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        p.getInventory().add(new ItemStack(Items.STONE, 64));
        LayerCopy island = new LayerCopy(h, 3, false, Blocks.END_STONE);
        LaserRestore.Settings set = new LaserRestore.Settings(LaserRestore.DIRT_STONE);
        LaserDrillRestore.Done d = fill(h, p, island, set, LaserDrillRestore.inventory(p), cols);
        h.assertTrue(d.placed() == 0 && d.missingItem() == Items.END_STONE, "no end stone: missing, named");
        p.getInventory().add(new ItemStack(Items.END_STONE, 50));
        d = fill(h, p, island, set, LaserDrillRestore.inventory(p), cols);
        h.assertValueEqual(d.placed(), 45, "every spot");
        for (int y = 1; y <= 3; y++) assertColumns(h, y, Blocks.END_STONE, "end stone");
        h.assertTrue(count(p, Items.DIRT) == 64 && count(p, Items.STONE) == 64 && count(p, Items.END_STONE) == 5, "only end stone used");
        h.succeed();
    }

    // ------------------------------------------------------------------ the real generators

    /** A generator from the registries (the Nether's or the End's settings and biome source). */
    private static NoiseBasedChunkGenerator generator(ServerLevel level, ResourceKey<NoiseGeneratorSettings> key, BiomeSource biomes) {
        return new NoiseBasedChunkGenerator(biomes, level.registryAccess().lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(key));
    }

    /**
     * Every solid block of a real copy (bedrock left out) is one Dirt and stone puts a cheap block back for (a surface
     * block or a plain stone), and never an ore. Returns the ids seen.
     */
    private static Set<String> checkBlocks(GameTestHelper h, SeedTerrain.Copy copy, int cx, int cz, int minY, int maxY) {
        Set<String> seen = new TreeSet<>();
        for (int x = cx << 4; x < (cx << 4) + 16; x++)
            for (int z = cz << 4; z < (cz << 4) + 16; z++)
                for (int y = minY; y <= maxY; y++) {
                    BlockState s = copy.at(x, y, z);
                    if (s.isAir() || !s.getFluidState().isEmpty()) continue;
                    String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
                    seen.add(id);
                    if (LaserRestore.neverBack(id)) continue;
                    h.assertFalse(LaserDrillRestore.seedOre(s), "no ore in the copy: " + id);
                    h.assertTrue(LaserRestore.surface(id) || LaserRestore.stoneKind(id), "Dirt and stone has a block for " + id);
                }
        return seen;
    }

    /**
     * The Nether's own generator makes copies (a fixed seed, chunks far apart, so several biomes): bedrock floor and
     * roof, the tops are the ground under the roof, every block has a cheap Dirt and stone block, no ores.
     */
    static void realNetherCopy(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var ra = level.registryAccess();
        var preset = ra.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER);
        NoiseBasedChunkGenerator gen = generator(level, NoiseGeneratorSettings.NETHER, MultiNoiseBiomeSource.createFromPreset(preset));
        NoiseGeneratorSettings ns = gen.generatorSettings().value();
        long seed = 481L;
        RandomState rs = RandomState.create(ns, ra.lookupOrThrow(Registries.NOISE), seed);
        int minY = ns.noiseSettings().minY(), height = ns.noiseSettings().height(), maxY = minY + height - 1;
        LevelHeightAccessor world = LevelHeightAccessor.create(minY, height);
        Set<String> seen = new TreeSet<>();
        int tops = 0;
        for (int i = 0; i < 8; i++) {
            int cx = 30_000 + i * 40, cz = -30_000 + i * 53;
            SeedTerrain.Copy copy = SeedTerrain.make(gen, rs, seed, ra, world, level.palettedContainerFactory(), cx, cz, true);
            h.assertTrue(copy.ceiling(), "a roofed copy");
            seen.addAll(checkBlocks(h, copy, cx, cz, minY, maxY));
            for (int x = cx << 4; x < (cx << 4) + 16; x++)
                for (int z = cz << 4; z < (cz << 4) + 16; z++) {
                    h.assertTrue(copy.at(x, minY, z).is(Blocks.BEDROCK), "bedrock at the bottom");
                    h.assertTrue(copy.at(x, maxY, z).is(Blocks.BEDROCK), "bedrock at the roof");
                    int top = copy.top(x, z);
                    if (top == Integer.MIN_VALUE) continue;
                    tops++;
                    h.assertTrue(top > minY && top < maxY - 1, "the ground's top is under the roof: " + top);
                    BlockState over = copy.at(x, top + 1, z);
                    h.assertTrue(over.isAir() || !over.getFluidState().isEmpty(), "open over the ground's top");
                }
        }
        h.assertTrue(tops > 0, "some columns have ground under the roof");
        h.assertTrue(seen.contains("minecraft:netherrack"), "netherrack: " + seen);
        LogUtils.getLogger().info("Laser Restore: blocks in the Nether copies: {}", seen);
        h.succeed();
    }

    /** The End's own generator: the main island is end stone only; no roof. */
    static void realEndCopy(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var ra = level.registryAccess();
        NoiseBasedChunkGenerator gen = generator(level, NoiseGeneratorSettings.END, TheEndBiomeSource.create(ra.lookupOrThrow(Registries.BIOME)));
        NoiseGeneratorSettings ns = gen.generatorSettings().value();
        long seed = 481L;
        RandomState rs = RandomState.create(ns, ra.lookupOrThrow(Registries.NOISE), seed);
        int minY = ns.noiseSettings().minY(), height = ns.noiseSettings().height(), maxY = minY + height - 1;
        LevelHeightAccessor world = LevelHeightAccessor.create(minY, height);
        Set<String> seen = new TreeSet<>();
        int tops = 0;
        for (int[] c : new int[][]{{1, 1}, {-2, 1}, {120, -40}}) {
            SeedTerrain.Copy copy = SeedTerrain.make(gen, rs, seed, ra, world, level.palettedContainerFactory(), c[0], c[1]);
            h.assertFalse(copy.ceiling(), "no roof in the End");
            seen.addAll(checkBlocks(h, copy, c[0], c[1], minY, maxY));
            for (int x = c[0] << 4; x < (c[0] << 4) + 16; x++)
                for (int z = c[1] << 4; z < (c[1] << 4) + 16; z++)
                    if (copy.top(x, z) != Integer.MIN_VALUE) tops++;
        }
        h.assertTrue(tops >= 256, "the main island has ground: " + tops);
        h.assertValueEqual(seen, Set.of("minecraft:end_stone"), "end stone only");
        h.succeed();
    }
}
