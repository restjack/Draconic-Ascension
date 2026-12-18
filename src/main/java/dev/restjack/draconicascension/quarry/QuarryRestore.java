package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.SeedTerrain;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * #511 follow-up: the quarry's Restore module, a restore pass after the job that puts the land back. It reuses the Laser
 * Drill's restore (#437, {@link dev.restjack.draconicascension.laserdrill.LaserDrillRestore#fill}): the same fill rule
 * (only air now, only where the first terrain was solid), the same Dirt and stone material (grass, dirt, stone, the
 * biome's surface block), guards, claims and items. What the quarry adds:
 * <ul>
 *   <li><b>The ground before mining</b> ({@link Records}): when a head starts a piece, each column's ground height
 *       ({@link SeedTerrain#ground}) and its top block are kept, packed in one int a column (256 a chunk, about 1 KB).
 *       Only air under that height is ever filled, so blocks placed since the mining, and anything above the old ground,
 *       are never touched.</li>
 *   <li><b>The shape</b>: the seed copy of the chunk when its top agrees with the kept ground ({@link #verdict}, the
 *       #437 rule), so caves stay open and ores come back as stone; otherwise (another generator, old or changed
 *       terrain, a flat world that does not match) a plain shape from the kept ground ({@link Shape}): solid up to the
 *       old ground, with the old top block (grass, sand...) on top.</li>
 *   <li><b>Water</b> (#577): each column's water over its ground when the piece was started ({@link Records#water}),
 *       put back as sources after the ground is filled ({@link #waterAt}), free; lava is never put back.</li>
 * </ul>
 */
public final class QuarryRestore {
    private QuarryRestore() {}

    /** A column with no ground kept (nothing to fill). */
    public static final int NONE = 0;
    /** Palette index 0 is always grass (also what a full palette falls back to). */
    static final int PALETTE_MAX = 255;
    /** Layers one tick may work through (each a single y across the piece's columns). */
    public static final int LAYERS_PER_TICK = 8;

    /** One column packed: its ground y (offset from the world's bottom, plus one) and its top block's palette index. */
    public static int pack(int y, int minY, int palette) {
        int off = y - minY + 1;
        if (off <= 0 || off > 0xFFFFFF) return NONE;
        return off << 8 | (palette & 0xFF);
    }

    /** A packed column's ground y, or {@link Integer#MIN_VALUE} for {@link #NONE}. */
    public static int y(int packed, int minY) {
        return packed == NONE ? Integer.MIN_VALUE : (packed >>> 8) + minY - 1;
    }

    public static int palette(int packed) {
        return packed & 0xFF;
    }

    /** A column's index in a piece's array: its place in the chunk. */
    public static int index(int x, int z) {
        return (x & 15) | (z & 15) << 4;
    }

    /**
     * The #437 seed check against the ground kept before mining (better than today's ground, which the quarry dug away):
     * each kept column's height against the seed copy's top ({@link LaserRestore#compare}), then
     * {@link LaserRestore#verdict}. {@code seedTops} lines up with {@code kept}; {@link Integer#MIN_VALUE} is left out.
     */
    public static LaserRestore.Verdict verdict(int[] kept, int[] seedTops) {
        int agree = 0, higher = 0;
        for (int i = 0; i < kept.length && i < seedTops.length; i++) {
            if (kept[i] == Integer.MIN_VALUE || seedTops[i] == Integer.MIN_VALUE) continue;
            int cmp = LaserRestore.compare(kept[i], seedTops[i]);
            if (cmp == 0) agree++;
            else if (cmp > 0) higher++;
        }
        return LaserRestore.verdict(agree, higher);
    }

    /** #517: a column's ground y now, as {@link Records#record} keeps it (the estimate of a piece not mined yet). */
    public static int groundNow(ServerLevel sl, int x, int z) {
        return Records.ground(sl, x, z, sl.dimensionType().hasCeiling());
    }

    /**
     * #577: was there water at {@code y} in a column whose ground ({@code ground}) and water top ({@code water}) were kept
     * packed (as {@link #pack}): above the ground, up to the water's top. {@link #NONE} for either: no.
     */
    public static boolean waterAt(int ground, int water, int y, int minY) {
        if (ground == NONE || water == NONE) return false;
        return y > QuarryRestore.y(ground, minY) && y <= QuarryRestore.y(water, minY);
    }

    /** #589: the seed check of a dug area looks at the ring of columns just outside it in at most this many chunks. */
    public static final int RING_CHUNKS = 8;

    /**
     * #589: the columns (block x, z) the seed check of an area from ({@code x0}, {@code z0}) to ({@code x1}, {@code z1})
     * looks at, where the quarry did not dig: every second column of the ring just outside it, in at most
     * {@code maxChunks} of the chunks the ring crosses, spread evenly round it (a seed copy is made per chunk).
     */
    public static List<int[]> ringColumns(int x0, int z0, int x1, int z1, int maxChunks) {
        List<int[]> ring = new ArrayList<>();
        for (int x = x0 - 1; x <= x1 + 1; x += 2) {
            ring.add(new int[]{x, z0 - 1});
            ring.add(new int[]{x, z1 + 1});
        }
        for (int z = z0 + 1; z <= z1; z += 2) {
            ring.add(new int[]{x0 - 1, z});
            ring.add(new int[]{x1 + 1, z});
        }
        java.util.LinkedHashSet<Long> chunks = new java.util.LinkedHashSet<>();
        for (int[] c : ring) chunks.add(chunk(c[0] >> 4, c[1] >> 4));
        if (chunks.size() > maxChunks && maxChunks > 0) {
            List<Long> all = new ArrayList<>(chunks);
            chunks.clear();
            for (int i = 0; i < maxChunks; i++) chunks.add(all.get((int) ((long) i * all.size() / maxChunks)));
        }
        List<int[]> out = new ArrayList<>();
        for (int[] c : ring) if (chunks.contains(chunk(c[0] >> 4, c[1] >> 4))) out.add(c);
        return out;
    }

    private static long chunk(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }

    /** #577: the most water blocks over the ground a column keeps (deeper water is kept only this deep from its bed). */
    public static final int WATER_MAX = 64;

    /** The power one block put back costs: {@code percent} of a block's cost (0 stays 0: Creative is free). */
    public static long blockCost(long blockCost, int percent) {
        if (blockCost <= 0 || percent <= 0) return 0;
        return Math.max(1, Math.round(blockCost * percent / 100.0));
    }

    /** The ground kept before mining, by piece index, with the top blocks' palette. Saved with the job. */
    public static final class Records {
        private final Int2ObjectOpenHashMap<int[]> pieces = new Int2ObjectOpenHashMap<>();
        /** #577: per piece, each column's water top over its ground (packed as {@link #pack}, palette 0), only pieces with water. */
        private final Int2ObjectOpenHashMap<int[]> water = new Int2ObjectOpenHashMap<>();
        private final List<String> palette = new ArrayList<>(List.of("minecraft:grass_block"));

        public boolean isEmpty() {
            return pieces.isEmpty();
        }

        public boolean has(int piece) {
            return pieces.containsKey(piece);
        }

        public int @Nullable [] get(int piece) {
            return pieces.get(piece);
        }

        /** #517: a piece filled back (chunk by chunk): its ground is no longer kept. */
        public void remove(int piece) {
            pieces.remove(piece);
            water.remove(piece);
        }

        /** #577: a piece's water tops (see {@link #waterAt}), or null when it had none. */
        public int @Nullable [] water(int piece) {
            return water.get(piece);
        }

        /** #577: sets a piece's water tops (GameTests and the save). */
        public void putWater(int index, int[] cols) {
            water.put(index, cols.length == 256 ? cols : java.util.Arrays.copyOf(cols, 256));
        }

        public void clear() {
            pieces.clear();
            water.clear();
            palette.subList(1, palette.size()).clear();
        }

        /** The palette index of a block id (a new one is added; past {@link #PALETTE_MAX}, grass). */
        int paletteOf(String id) {
            int i = palette.indexOf(id);
            if (i >= 0) return i;
            if (palette.size() > PALETTE_MAX) return 0;
            palette.add(id);
            return palette.size() - 1;
        }

        /** #519: the block id of a palette index (grass when unknown). */
        public String id(int i) {
            return i >= 0 && i < palette.size() ? palette.get(i) : palette.getFirst();
        }

        /** The top block of a palette index (grass when unknown). */
        public BlockState block(int i) {
            String id = i >= 0 && i < palette.size() ? palette.get(i) : palette.getFirst();
            Identifier key = Identifier.tryParse(id);
            Block b = key == null ? Blocks.GRASS_BLOCK : BuiltInRegistries.BLOCK.getValue(key);
            return b == Blocks.AIR ? Blocks.GRASS_BLOCK.defaultBlockState() : b.defaultBlockState();
        }

        /** Keeps the ground of {@code part} (its columns' heights and top blocks) as piece {@code index}. */
        public void record(ServerLevel sl, QuarryMath.Part part, int index) {
            int[] cols = new int[256], wet = new int[256];
            boolean anyWater = false;
            int minY = sl.getMinY();
            boolean roof = sl.dimensionType().hasCeiling(); // the Nether: the ground under the roof, not the roof
            for (int x = part.x0(); x <= part.x1(); x++)
                for (int z = part.z0(); z <= part.z1(); z++) {
                    int g = ground(sl, x, z, roof);
                    if (g == Integer.MIN_VALUE) continue;
                    BlockState top = sl.getBlockState(new net.minecraft.core.BlockPos(x, g, z));
                    cols[index(x, z)] = pack(g, minY, paletteOf(BuiltInRegistries.BLOCK.getKey(top.getBlock()).toString()));
                    int w = g; // #577: the water sources standing on the ground
                    while (w - g < WATER_MAX && w < sl.getMaxY() && waterSource(sl.getBlockState(new net.minecraft.core.BlockPos(x, w + 1, z)))) w++;
                    if (w > g) {
                        wet[index(x, z)] = pack(w, minY, 0);
                        anyWater = true;
                    }
                }
            pieces.put(index, cols);
            if (anyWater) water.put(index, wet);
            else water.remove(index);
        }

        /** A column's ground y now: the #437 ground scan, stepped up over grass and the other soils on top. */
        static int ground(ServerLevel sl, int x, int z, boolean roof) {
            int g = SeedTerrain.ground(sl, x, z, roof);
            if (g == Integer.MIN_VALUE) return g;
            // the #437 ground scan looks past grass and the other soils on top (its seed check allows for that);
            // the shape needs the real top, so it steps up over them
            for (int up = 0; up < 4 && g < sl.getMaxY() && soil(sl.getBlockState(new net.minecraft.core.BlockPos(x, g + 1, z))); up++) g++;
            return g;
        }

        /** #577: a plain water source block (not a waterlogged block, not flowing water). */
        static boolean waterSource(BlockState s) {
            return s.is(Blocks.WATER) && s.getFluidState().isSource();
        }

        /** A soil top the ground scan looks past: grass, podzol, mycelium... ({@link LaserRestore#soil}). */
        private static boolean soil(BlockState s) {
            return !s.isAir() && LaserRestore.soil(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
        }

        /** Sets a piece's columns as given (GameTests and the save). */
        public void put(int index, int[] cols) {
            pieces.put(index, cols.length == 256 ? cols : java.util.Arrays.copyOf(cols, 256));
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            ListTag pal = new ListTag();
            for (String s : palette) pal.add(StringTag.valueOf(s));
            t.put("pal", pal);
            CompoundTag ps = new CompoundTag();
            for (var e : pieces.int2ObjectEntrySet()) ps.putIntArray(Integer.toString(e.getIntKey()), e.getValue());
            t.put("p", ps);
            if (!water.isEmpty()) { // #577
                CompoundTag ws = new CompoundTag();
                for (var e : water.int2ObjectEntrySet()) ws.putIntArray(Integer.toString(e.getIntKey()), e.getValue());
                t.put("w", ws);
            }
            return t;
        }

        public void load(CompoundTag t) {
            clear();
            List<Tag> pal = t.getList("pal").orElseGet(ListTag::new);
            for (int i = 1; i < pal.size(); i++) palette.add(pal.get(i).asString().orElse("minecraft:grass_block"));
            CompoundTag ps = t.getCompound("p").orElseGet(CompoundTag::new);
            for (String k : ps.keySet()) {
                try {
                    put(Integer.parseInt(k), ps.getIntArray(k).orElse(new int[256]));
                } catch (NumberFormatException ignored) {
                    // not a piece
                }
            }
            CompoundTag ws = t.getCompound("w").orElseGet(CompoundTag::new); // #577: older saves have none
            for (String k : ws.keySet()) {
                try {
                    putWater(Integer.parseInt(k), ws.getIntArray(k).orElse(new int[256]));
                } catch (NumberFormatException ignored) {
                    // not a piece
                }
            }
        }
    }

    /**
     * The plain shape from the kept ground, where the seed can't be used: solid (stone) up to the old ground, the old top
     * block on top, air above. Under Dirt and stone that fills grass (or the old top: sand, snow...), three dirt, stone.
     */
    public record Shape(int[] cols, Records records, int minY) implements SeedTerrain.Copy {
        @Override
        public BlockState at(int x, int y, int z) {
            int g = QuarryRestore.y(cols[index(x, z)], minY);
            if (g == Integer.MIN_VALUE || y > g) return Blocks.AIR.defaultBlockState();
            return y == g ? records.block(palette(cols[index(x, z)])) : Blocks.STONE.defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return QuarryRestore.y(cols[index(x, z)], minY);
        }
    }

    /** One chunk's copy with the verdict already taken (the fill asks the source for both). */
    public record Fixed(SeedTerrain.Copy copy) implements SeedTerrain.Source {
        @Override
        public boolean supported() {
            return true;
        }

        @Override
        public SeedTerrain.Copy copy(int cx, int cz) {
            return copy;
        }

        @Override
        public boolean failed(int cx, int cz) {
            return false;
        }

        @Override
        public LaserRestore.Verdict verdict(ServerLevel level, int cx, int cz) {
            return LaserRestore.Verdict.OK;
        }
    }

    /** A source that can't ask the seed: every piece gets the plain {@link Shape} (GameTests). */
    public static final SeedTerrain.Source NO_SEED = new SeedTerrain.Source() {
        @Override
        public boolean supported() {
            return false;
        }

        @Override
        public SeedTerrain.@Nullable Copy copy(int cx, int cz) {
            return null;
        }

        @Override
        public boolean failed(int cx, int cz) {
            return false;
        }

        @Override
        public LaserRestore.@Nullable Verdict verdict(ServerLevel level, int cx, int cz) {
            return null;
        }
    };
}
