package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.SeedTerrain;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.IntPredicate;

/**
 * #586: the Flatten shape ({@link QuarryMath#FLAT}), a build site levelled at one Y. Each chunk piece is mined from the
 * sky down to just above the level (as a Box), then each of its columns is filled up to the level before the head moves
 * on, the same per-piece timing as Put land back As it digs. The fill is built in (no Restore module needed) and uses the
 * Restore's Dirt and stone path: the blocks from the held items and the storage, a stand-in when one kind runs out, a
 * wait ("Waiting for blocks") when there are none. What this class adds:
 * <ul>
 *   <li><b>The fill floor</b> ({@link #floor}): a column is filled only from its present surface (the highest block at or
 *       under the level) up, so caves and the space under overhangs stay as they are.</li>
 *   <li><b>The cap</b> ({@link #CAP}): a column more than this deep under the level is not filled at all; the job counts
 *       it and says so at the end (a ravine stays a pit, the player is told).</li>
 *   <li><b>The top</b> ({@link #top}): the biome's surface, read from the column's own top before mining (grass, sand, red
 *       sand, snow, podzol...); a lake or river bed (gravel, clay, mud) or bare stone gets grass. The fill's own rules put
 *       dirt under grass and stone deeper, and snow on grass in a cold biome.</li>
 * </ul>
 * Hard edges only for now. A later blended edge (a slope or steps band) only needs another per-column level in
 * {@link Level}, worked out from the land just outside the area; the saved setup and the kept columns stay as they are.
 */
public final class QuarryFlatten {
    private QuarryFlatten() {}

    /** The deepest a column is filled under the level, in blocks; a deeper hole is left and reported. */
    public static final int CAP = 32;
    /** {@link #floor}: no surface within the cap (a hole too deep to fill). */
    public static final int DEEP = Integer.MIN_VALUE;

    /**
     * The fill floor of a column: the highest y from {@code level} down to {@code level - cap} where {@code ground} is true
     * (a block that is not air: the surface, or water standing on it); {@link #DEEP} when none is that close. The column is
     * then filled from the floor + 1 up to the level ({@code level - floor} blocks, 0 when the floor is the level).
     */
    public static int floor(int level, int cap, IntPredicate ground) {
        for (int y = level; y >= level - Math.max(0, cap); y--) if (ground.test(y)) return y;
        return DEEP;
    }

    /**
     * Blocks a column has to cut: the blocks from just above {@code level} up to its {@code top} (the heightmap's highest
     * block) that {@code solid} says the quarry mines (not what it steps over: air, liquid, unbreakable). 0 when the top
     * is at or under the level.
     */
    public static long cut(int level, int top, IntPredicate solid) {
        long n = 0;
        for (int y = level + 1; y <= top; y++) if (solid.test(y)) n++;
        return n;
    }

    /** Blocks a column with fill floor {@code floor} ({@link #floor}) takes up to {@code level}; a {@link #DEEP} one none. */
    public static int fill(int level, int floor) {
        return floor == DEEP ? 0 : Math.max(0, level - floor);
    }

    /**
     * The Setup page's Flatten estimate, from the ground (not the sky box): blocks to {@code cut} above the level and
     * their power before modules ({@code cutOp}), blocks to {@code fill} below it and their power ({@code fillOp}: the
     * Restore's per-block cost), the columns too deep to fill ({@code deep}), and the pieces whose chunk was not loaded
     * ({@code unloaded}: counted solid to the sky, the most they can be). Worked out on the server and sent to the
     * screen ({@link #save}, {@link #load}).
     */
    public record Estimate(long cut, long fill, long cutOp, long fillOp, long deep, long unloaded) {
        public long blocks() {
            return cut + fill;
        }

        /** Seconds for it at {@code speed} blocks a second: a cut and a placed block each take one block of budget. */
        public long seconds(double speed) {
            return speed <= 0 ? 0 : (long) Math.ceil(blocks() / speed);
        }

        public long[] save() {
            return new long[]{cut, fill, cutOp, fillOp, deep, unloaded};
        }

        public static @org.jetbrains.annotations.Nullable Estimate load(long[] a) {
            return a == null || a.length < 6 ? null : new Estimate(a[0], a[1], a[2], a[3], a[4], a[5]);
        }
    }

    /** Adds up an {@link Estimate}: column by column for a loaded piece, the sky box for a piece not loaded. */
    public static final class Tally {
        private long cut, fill, cutOp, fillOp, deep, unloaded;

        /** One column: {@code cut} blocks at {@code cost} OP each, filled from {@code floor} to {@code level} at {@code fillCost} each. */
        public void column(long cut, int floor, int level, long cost, long fillCost) {
            this.cut += cut;
            cutOp += cut * cost;
            int f = QuarryFlatten.fill(level, floor);
            fill += f;
            fillOp += f * fillCost;
            if (floor == DEEP) deep++;
        }

        /** A piece not loaded: {@code cells} columns solid from above {@code level} to {@code maxY}, nothing to fill. */
        public void unloaded(long cells, int level, int maxY, long cost) {
            long n = cells * Math.max(0, maxY - level);
            cut += n;
            cutOp += n * cost;
            unloaded++;
        }

        public Estimate done() {
            return new Estimate(cut, fill, cutOp, fillOp, deep, unloaded);
        }
    }

    /** Beds of lakes and rivers: a flat site gets grass there, not the bed. */
    private static final List<String> BEDS = List.of("minecraft:gravel", "minecraft:clay", "minecraft:mud");

    /**
     * The top block (an id) a filled column gets, from its top before mining ({@code before}): grass stays grass, the
     * biome's own surface blocks ({@link LaserRestore#surface}: sand, red sand, snow, podzol, mycelium, netherrack...)
     * stay, a lake or river bed and anything else (stone, dirt, a block someone put there) give grass.
     */
    public static String top(String before) {
        if (before.equals("minecraft:grass_block")) return before;
        if (BEDS.contains(before) || !LaserRestore.surface(before)) return "minecraft:grass_block";
        return before;
    }

    /**
     * The shape a piece is filled to ({@link SeedTerrain.Copy}, as the Restore's fill reads it): in each column, solid from
     * its floor + 1 up to the level, {@code tops} (by column index, {@link QuarryRestore#index}) at the level, air
     * elsewhere; a column whose floor is {@link #DEEP} is all air. {@link #lowest}: the lowest floor of any column
     * that is filled ({@code level} when none), so the fill starts just above it.
     */
    public record Level(int level, int[] floors, BlockState[] tops, int lowest) implements SeedTerrain.Copy {
        public static Level of(int level, int[] floors, BlockState[] tops) {
            int low = level;
            for (int f : floors) if (f != DEEP && f < low) low = f;
            return new Level(level, floors, tops, low);
        }

        @Override
        public BlockState at(int x, int y, int z) {
            int i = QuarryRestore.index(x, z), f = floors[i];
            if (f == DEEP || y <= f || y > level) return Blocks.AIR.defaultBlockState();
            if (y == level) return tops[i] == null ? Blocks.GRASS_BLOCK.defaultBlockState() : tops[i];
            return Blocks.STONE.defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return level;
        }

        /** Columns too deep to fill (their floor is {@link #DEEP}) among {@code cols} of them. */
        public int deep(int cols) {
            int n = 0;
            for (int i = 0; i < cols && i < floors.length; i++) if (floors[i] == DEEP) n++;
            return n;
        }
    }
}
