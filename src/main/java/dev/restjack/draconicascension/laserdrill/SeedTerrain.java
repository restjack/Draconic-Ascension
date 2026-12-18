package dev.restjack.draconicascension.laserdrill;

import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #437 part 1 (437a): the Restore module's seed check, the copy of what the world generator first put in a chunk.
 * <p>
 * How it asks the seed, without loading, generating or touching a real chunk: a throwaway {@link ProtoChunk} (never
 * added to the level, never saved) is run through the same steps the server uses for a new chunk, with the level's own
 * generator, random state and seed: biomes, noise (terrain shape, noise caves, aquifers, ore veins), surface (grass,
 * dirt, sand, deepslate, bedrock) and carvers (the older caves and canyons, worked out from the 17x17 chunks around it
 * exactly as the server does). Features (trees, ores, lakes, geodes) and structures are left out: their spots count as
 * the plain terrain, so ores never come back and structures are guarded where the restore runs
 * ({@link LaserDrillRestore#guarded}). Copies are made one at a time on DA's own low-priority thread (a chunk takes a
 * few tens of milliseconds), kept for the last {@link #CACHE} chunks, and read on the server thread once done.
 * <p>
 * Only worlds whose generator is the usual noise generator (the Overworld, the Nether, the End and data-pack worlds
 * built the same way) can be asked; a superflat world reads its layer list instead ({@link FlatTerrain}, #472); a void
 * or debug world, or another mod's generator, says {@link Source#supported()} false and nothing is filled. A chunk made by an older game version, another seed or
 * other world-generation mods is caught by the check that compares the ground now with the copy
 * ({@link #check}): when they don't match, nothing is filled.
 */
public final class SeedTerrain {
    private SeedTerrain() {}

    private static final Logger LOG = LogUtils.getLogger();

    /** Ground the seed check compares with the copy's top (dirt, stone, sand, terracotta...); packs can add. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "laser_restore_ground"));
    /** #589: never ground, whatever mod it is from: logs, leaves, planks, wool, glass, storage blocks, bricks; packs can add. */
    public static final TagKey<Block> NOT_GROUND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "laser_restore_not_ground"));

    /**
     * #589: is this block ground for the ground scan: in {@link #GROUND} (vanilla ground and the common {@code c:} stone,
     * sandstone, gravel and ore tags), or another mod's solid full-cube natural block (a modded stone no tag lists), but
     * never one in {@link #NOT_GROUND}, one with a block entity, a liquid, or a vanilla or Draconic block outside the tag
     * (those are built: bricks, concrete, planks...).
     */
    public static boolean isGround(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState s) {
        if (s.is(GROUND)) return true;
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.is(NOT_GROUND)) return false;
        String ns = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace();
        if (!modGround(ns)) return false;
        return s.canOcclude() && s.isCollisionShapeFullBlock(level, pos);
    }

    /** #589: may a full cube from mod {@code namespace} be ground: not vanilla's and not this mod's or Draconic Evolution's (their blocks are built). */
    public static boolean modGround(String namespace) {
        return !namespace.equals("minecraft") && !namespace.equals(MODID) && !namespace.equals("draconicevolution") && !namespace.equals("brandonscore");
    }

    /** Chunks kept, copies being made at most at once, and how long (ticks) a chunk's verdict is kept. */
    static final int CACHE = 48, PENDING = 6, VERDICT_TICKS = 100;
    /** How far down from the top the ground scan looks past things that are not ground (trees, buildings). */
    static final int SCAN = 64;

    /** One chunk of first-generated terrain, read on the server thread. */
    public interface Copy {
        /** The seed's block at a spot of this chunk (air outside the world's height). */
        BlockState at(int x, int y, int z);

        /**
         * The highest block of the column that is neither air nor a fluid; {@link Integer#MIN_VALUE} for none. #481: in a
         * world with a roof ({@link #ceiling}) the ground's top under the roof ({@link LaserRestore#ceilingTop}).
         */
        int top(int x, int z);

        /** #481: the world has a roof (the Nether): {@link #top} is the ground under it, and depths count from a spot's own run. */
        default boolean ceiling() {
            return false;
        }

        /** #477: the seed's biome at a spot (for the snow on restored grass); null: ask the level. */
        default @Nullable Holder<net.minecraft.world.level.biome.Biome> biome(int x, int y, int z) {
            return null;
        }
    }

    /** Where the copies come from: the level's own generator ({@link #of}), or a GameTest's. */
    public interface Source {
        /** False where the seed can't be asked (a void or debug world, another mod's generator). */
        boolean supported();

        /** The copy of chunk (cx, cz); null while it is being made (asking starts it) or when making it failed. */
        @Nullable Copy copy(int cx, int cz);

        /** Making the copy of chunk (cx, cz) failed (another mod's generator that can't be run this way). */
        boolean failed(int cx, int cz);

        /** The seed check of chunk (cx, cz) and the loaded chunks beside it; null while their copies are being made. */
        LaserRestore.@Nullable Verdict verdict(ServerLevel level, int cx, int cz);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "DA Laser Restore seed copies");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** A level's source, with the level it was made for. */
    private record Kept(ServerLevel level, Source source) {}

    private static final Map<ResourceKey<Level>, Kept> SOURCES = new HashMap<>();

    /** The level's source (made on first use): #472 the flat layers on a superflat world, else the seed copies. */
    public static synchronized Source of(ServerLevel level) {
        Kept k = SOURCES.get(level.dimension());
        if (k == null || k.level != level) {
            java.util.List<BlockState> flat = FlatTerrain.layers(level);
            k = new Kept(level, flat != null ? FlatTerrain.of(level, flat) : new LevelSource(level));
            SOURCES.put(level.dimension(), k);
        }
        return k.source;
    }

    /**
     * #438: a source of copies made from another generator (a GameTest's perf check: the overworld's noise on the flat
     * test world), the same way as the level's own: off the server thread, cached, with the same seed check. Not kept.
     */
    public static Source of(ServerLevel level, NoiseBasedChunkGenerator gen, RandomState rs, long seed) {
        return new LevelSource(level, gen, rs, seed);
    }

    /** The server stopped: every copy goes. */
    public static synchronized void clear() {
        SOURCES.clear();
    }

    /** The level's generator, when the seed can be asked. */
    static @Nullable NoiseBasedChunkGenerator generator(ServerLevel level) {
        return level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g ? g : null;
    }

    private static long key(int cx, int cz) {
        return ChunkPos.pack(cx, cz);
    }

    /** The real source: copies of one level's chunks, made off the server thread. */
    static final class LevelSource implements Source {
        final ServerLevel level;
        private final @Nullable NoiseBasedChunkGenerator gen;
        private final Map<Long, CompletableFuture<Copy>> copies = new LinkedHashMap<>(64, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, CompletableFuture<Copy>> eldest) {
                return size() > CACHE;
            }
        };
        private final Map<Long, long[]> verdicts = new HashMap<>();

        /** Another generator's random state and seed (#438's perf check), or null and 0: the level's own. */
        private final @Nullable RandomState rs;
        private final long seed;

        LevelSource(ServerLevel level) {
            this(level, generator(level), null, 0);
        }

        LevelSource(ServerLevel level, @Nullable NoiseBasedChunkGenerator gen, @Nullable RandomState rs, long seed) {
            this.level = level;
            this.gen = gen;
            this.rs = rs;
            this.seed = seed;
        }

        @Override
        public boolean supported() {
            return gen != null;
        }

        @Override
        public @Nullable Copy copy(int cx, int cz) {
            if (gen == null) return null;
            long k = key(cx, cz);
            CompletableFuture<Copy> f = copies.get(k);
            if (f == null) {
                int pending = 0;
                for (CompletableFuture<Copy> c : copies.values()) if (!c.isDone()) pending++;
                if (pending >= PENDING) return null; // asked again next tick
                RandomState rs = this.rs != null ? this.rs : level.getChunkSource().randomState();
                long seed = this.rs != null ? this.seed : level.getSeed();
                RegistryAccess ra = level.registryAccess();
                PalettedContainerFactory palettes = level.palettedContainerFactory();
                LevelHeightAccessor height = LevelHeightAccessor.create(level.getMinY(), level.getHeight());
                NoiseBasedChunkGenerator g = gen;
                boolean ceiling = level.dimensionType().hasCeiling(); // #481: the Nether
                f = CompletableFuture.supplyAsync(() -> make(g, rs, seed, ra, height, palettes, cx, cz, ceiling), WORKER);
                f.exceptionally(e -> {
                    LOG.warn("Laser Restore: could not make the seed copy of chunk {}, {}: {}", cx, cz, e.toString());
                    return null;
                });
                copies.put(k, f);
                return null;
            }
            return f.isDone() && !f.isCompletedExceptionally() ? f.getNow(null) : null;
        }

        @Override
        public boolean failed(int cx, int cz) {
            CompletableFuture<Copy> f = copies.get(key(cx, cz));
            return f != null && f.isCompletedExceptionally();
        }

        @Override
        public LaserRestore.@Nullable Verdict verdict(ServerLevel level, int cx, int cz) {
            long now = level.getGameTime(), k = key(cx, cz);
            long[] had = verdicts.get(k);
            if (had != null && now - had[1] < VERDICT_TICKS && now >= had[1]) return LaserRestore.Verdict.values()[(int) had[0]];
            boolean waiting = false;
            java.util.List<int[]> columns = new java.util.ArrayList<>();
            int[][] around = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : around) {
                int x = cx + d[0], z = cz + d[1];
                if (!level.hasChunk(x, z)) continue;
                Copy c = copy(x, z);
                if (c == null) {
                    if (!failed(x, z)) waiting = true;
                    continue;
                }
                sample(x, z, columns);
            }
            if (waiting) return null;
            LaserRestore.Verdict v = check(level, this::copyAt, columns);
            if (verdicts.size() > CACHE * 4) verdicts.clear();
            verdicts.put(k, new long[]{v.ordinal(), now});
            return v;
        }

        private @Nullable Copy copyAt(int x, int z) {
            CompletableFuture<Copy> f = copies.get(key(x >> 4, z >> 4));
            return f != null && f.isDone() && !f.isCompletedExceptionally() ? f.getNow(null) : null;
        }
    }

    /** The columns of chunk (cx, cz) the seed check looks at: every second one each way (64). */
    static void sample(int cx, int cz, java.util.List<int[]> out) {
        for (int i = 0; i < 16; i += 2)
            for (int j = 0; j < 16; j += 2) out.add(new int[]{(cx << 4) + i, (cz << 4) + j});
    }

    /** A lookup of the ready copy that holds block column (x, z), or null. */
    public interface Lookup {
        @Nullable Copy at(int x, int z);
    }

    /**
     * The seed check over {@code columns} (block x, z): each column's ground now ({@link #ground}) against the copy's
     * top ({@link LaserRestore#compare}), then {@link LaserRestore#verdict}. Columns not loaded or without a copy or
     * ground are left out.
     */
    public static LaserRestore.Verdict check(ServerLevel level, Lookup copies, Iterable<int[]> columns) {
        int agree = 0, higher = 0;
        for (int[] c : columns) {
            Copy copy = copies.at(c[0], c[1]);
            if (copy == null) continue;
            int seedTop = copy.top(c[0], c[1]);
            if (seedTop == Integer.MIN_VALUE) continue;
            int now = ground(level, c[0], c[1], copy.ceiling());
            if (now == Integer.MIN_VALUE) continue;
            int cmp = LaserRestore.compare(now, seedTop);
            if (cmp == 0) agree++;
            else if (cmp > 0) higher++;
        }
        return LaserRestore.verdict(agree, higher);
    }

    /**
     * The ground's top in a loaded column now: from the highest block down, the first one in {@link #GROUND}, looking
     * past trees, plants, water and buildings for at most {@link #SCAN} blocks; {@link Integer#MIN_VALUE} for none.
     */
    public static int ground(ServerLevel level, int x, int z) {
        return ground(level, x, z, false);
    }

    /**
     * #481: as above; with {@code ceiling} (a world with a roof, the Nether) the scan starts at the first solid block
     * under the roof's open space ({@link LaserRestore#ceilingTop}), so the roof is not taken for the ground;
     * {@link Integer#MIN_VALUE} when the column has no open space under its roof.
     */
    public static int ground(ServerLevel level, int x, int z, boolean ceiling) {
        if (!level.hasChunk(x >> 4, z >> 4)) return Integer.MIN_VALUE;
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        net.minecraft.core.BlockPos.MutableBlockPos pos = new net.minecraft.core.BlockPos.MutableBlockPos(x, top, z);
        if (ceiling) {
            top = LaserRestore.ceilingTop(y -> {
                BlockState s = level.getBlockState(pos.setY(y));
                return !s.isAir() && s.getFluidState().isEmpty();
            }, top, level.getMinY());
            if (top == Integer.MIN_VALUE) return Integer.MIN_VALUE;
        }
        for (int y = top; y >= Math.max(level.getMinY(), top - SCAN); y--) {
            pos.setY(y);
            if (isGround(level, pos, level.getBlockState(pos))) return y; // #589: modded stone too
        }
        return Integer.MIN_VALUE;
    }

    // ------------------------------------------------------------------ making a copy

    /** A finished copy: the throwaway chunk's sections and each column's top. */
    record ChunkCopy(int minY, LevelChunkSection[] sections, int[] tops, boolean ceiling) implements Copy {
        private static final BlockState AIR = Blocks.AIR.defaultBlockState();

        @Override
        public BlockState at(int x, int y, int z) {
            int i = (y - minY) >> 4;
            if (y < minY || i >= sections.length) return AIR;
            return sections[i].getBlockState(x & 15, y & 15, z & 15);
        }

        @Override
        public int top(int x, int z) {
            return tops[(z & 15) << 4 | (x & 15)];
        }

        @Override
        public @Nullable Holder<net.minecraft.world.level.biome.Biome> biome(int x, int y, int z) {
            int i = (y - minY) >> 4;
            if (y < minY || i >= sections.length) return null;
            return sections[i].getNoiseBiome((x & 15) >> 2, (y & 15) >> 2, (z & 15) >> 2);
        }
    }

    /**
     * Makes the copy of chunk (cx, cz) as the server first generated it (any thread; a GameTest runs it with its own
     * generator). Biomes, noise, surface and carvers, with no structures (an empty beardifier) and no blending.
     */
    public static Copy make(NoiseBasedChunkGenerator gen, RandomState rs, long seed, RegistryAccess ra, LevelHeightAccessor height,
                            PalettedContainerFactory palettes, int cx, int cz) {
        return make(gen, rs, seed, ra, height, palettes, cx, cz, false);
    }

    /** #481: as above; with {@code ceiling} (the Nether) each column's top is the ground under the roof ({@link LaserRestore#ceilingTop}). */
    public static Copy make(NoiseBasedChunkGenerator gen, RandomState rs, long seed, RegistryAccess ra, LevelHeightAccessor height,
                            PalettedContainerFactory palettes, int cx, int cz, boolean ceiling) {
        ChunkPos pos = new ChunkPos(cx, cz);
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, height, palettes, null);
        NoiseGeneratorSettings ns = gen.generatorSettings().value();
        Aquifer.FluidPicker fluids = fluidPicker(ns);
        // made first, so every step below uses this one (no structures: their spots are guarded instead)
        NoiseChunk noise = chunk.getOrCreateNoiseChunk(c -> NoiseChunk.forChunk(c, rs, Beardifier.EMPTY, ns, fluids, Blender.empty()));
        chunk.fillBiomesFromNoise(gen.getBiomeSource(), rs.sampler());
        gen.fillFromNoise(Blender.empty(), rs, null, chunk).join();
        BiomeManager biomes = new BiomeManager((qx, qy, qz) -> gen.getBiomeSource().getNoiseBiome(qx, qy, qz, rs.sampler()), BiomeManager.obfuscateSeed(seed));
        gen.buildSurface(chunk, new WorldGenerationContext(gen, height), rs, null, biomes, ra.lookupOrThrow(Registries.BIOME), Blender.empty());
        carve(gen, rs, seed, ra, chunk, noise, biomes, ns);
        int[] tops = new int[256];
        net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                if (ceiling) {
                    int bx = pos.getMinBlockX() + x, bz = pos.getMinBlockZ() + z;
                    tops[z << 4 | x] = LaserRestore.ceilingTop(y -> {
                        BlockState s = chunk.getBlockState(p.set(bx, y, bz));
                        return !s.isAir() && s.getFluidState().isEmpty();
                    }, height.getMaxY(), height.getMinY());
                    continue;
                }
                int t = Integer.MIN_VALUE;
                for (int y = height.getMaxY(); y >= height.getMinY(); y--) {
                    BlockState s = chunk.getBlockState(p.set(pos.getMinBlockX() + x, y, pos.getMinBlockZ() + z));
                    if (!s.isAir() && s.getFluidState().isEmpty()) {
                        t = y;
                        break;
                    }
                }
                tops[z << 4 | x] = t;
            }
        return new ChunkCopy(height.getMinY(), chunk.getSections(), tops, ceiling);
    }

    /** The carvers, as {@code NoiseBasedChunkGenerator.applyCarvers} runs them, with the biomes read from the generator. */
    private static void carve(NoiseBasedChunkGenerator gen, RandomState rs, long seed, RegistryAccess ra, ProtoChunk chunk, NoiseChunk noise,
                              BiomeManager biomes, NoiseGeneratorSettings ns) {
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        ChunkPos pos = chunk.getPos();
        Aquifer aquifer = noise.aquifer();
        CarvingContext context = new CarvingContext(gen, ra, chunk.getHeightAccessorForGeneration(), noise, rs, ns.surfaceRule());
        CarvingMask mask = chunk.getOrCreateCarvingMask();
        for (int dx = -8; dx <= 8; dx++)
            for (int dz = -8; dz <= 8; dz++) {
                ChunkPos source = new ChunkPos(pos.x() + dx, pos.z() + dz);
                BiomeGenerationSettings settings = gen.getBiomeGenerationSettings(gen.getBiomeSource().getNoiseBiome(
                        QuartPos.fromBlock(source.getMinBlockX()), 0, QuartPos.fromBlock(source.getMinBlockZ()), rs.sampler()));
                int index = 0;
                for (Holder<ConfiguredWorldCarver<?>> holder : settings.getCarvers()) {
                    ConfiguredWorldCarver<?> carver = holder.value();
                    random.setLargeFeatureSeed(seed + index, source.x(), source.z());
                    if (carver.isStartChunk(random)) carver.carve(context, chunk, biomes::getBiome, random, aquifer, source, mask);
                    index++;
                }
            }
    }

    /** The noise generator's own fluid picker (lava under -54, the sea's fluid below sea level), as it makes it. */
    static Aquifer.FluidPicker fluidPicker(NoiseGeneratorSettings settings) {
        Aquifer.FluidStatus lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
        int sea = settings.seaLevel();
        Aquifer.FluidStatus water = new Aquifer.FluidStatus(sea, settings.defaultFluid());
        return (x, y, z) -> y < Math.min(-54, sea) ? lava : water;
    }
}
