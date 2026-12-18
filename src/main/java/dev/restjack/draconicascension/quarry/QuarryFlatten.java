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
