package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.SeedTerrain;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.IntPredicate;

/**
 * #527: the Job page's Restore, a fill-only pass over the job's area (or the Setup area), kept apart from the mining
 * loop. It is the #519 Restore only job ({@link QuarryTile#fillArea}): each piece's ground comes from this quarry's saved
 * ground, else the seed copy when its check agrees, else level ground from the ring just outside the area; the restore
 * pass then fills only air under that ground, so blocks a player placed are never replaced. This class holds the parts
 * that do not need the tile:
 * <ul>
 *   <li>{@link #area}: which area a press fills (the stopped job's, the finished job's, or the Setup's).</li>
 *   <li>{@link Picked}: the shape for Picked blocks: solid up to the ground, the picked top block on top.</li>
 *   <li>{@link Estimate} and {@link #column}: the cost shown before it starts (blocks, OP, items missing).</li>
 *   <li>{@link #ASK_TICKS}: the first press shows the cost, a second press within this time starts it.</li>
 * </ul>
 */
public final class QuarryFill {
    private QuarryFill() {}

    /** A second press within this many ticks of the first (which showed the cost) starts the fill. */
    public static final int ASK_TICKS = 200;

    /** What a press of Restore does: refuse (a job is running), carry on a stopped fill, or fill an area. */
    public enum Area {
        /** A job is running: Stop it first. */
        RUNNING,
        /** A stopped fill-only job: Restore carries it on, like Resume. */
        RESUME,
        /** A stopped job: its area is filled instead (its saved ground is used). */
        JOB,
        /** The job just finished (still on the Job page): its area. */
        DONE,
        /** No job: the area set on the Setup page. */
        SETUP
    }

    public static Area area(boolean running, boolean jobOn, boolean fillJob, boolean finishedWithArea) {
        if (running) return Area.RUNNING;
        if (jobOn) return fillJob ? Area.RESUME : Area.JOB;
        return finishedWithArea ? Area.DONE : Area.SETUP;
    }

    /** Is a press at {@code now} the second one, within {@link #ASK_TICKS} of the ask at {@code asked} for the same {@code key}. */
    public static boolean confirmed(long asked, long now, int askedKey, int key) {
        return askedKey == key && asked != Long.MIN_VALUE && now >= asked && now - asked <= ASK_TICKS;
    }

    /**
     * The cost before it starts: {@code blocks} to put down, the power for them ({@code op}), the items still {@code missing}
     * after what it has to hand, and the pieces whose chunk is not loaded ({@code unloaded}, left out).
     */
    public record Estimate(long blocks, long op, long missing, int unloaded) {}

    /** Items short: each group's need past what it has (a group it has more of does not cover another). */
    public static long missing(long[] need, long[] have) {
        long m = 0;
        for (int i = 0; i < need.length && i < QuarryRestoreSettings.NEEDS; i++) m += Math.max(0, need[i] - (i < have.length ? have[i] : 0));
        return m;
    }

    /**
     * One column's open spots under its ground {@code g} (top block {@code topId}), from {@code bottom} to
     * {@code min(g, top)}: each spot {@code open} says is empty adds one to its group in {@code need}
     * ({@link QuarryRestoreSettings#need}). Returns the spots counted.
     */
    public static long column(long[] need, String topId, int g, int bottom, int top, IntPredicate open) {
        long n = 0;
        for (int y = bottom, hi = Math.min(g, top); y <= hi; y++) {
            if (!open.test(y)) continue;
            need[QuarryRestoreSettings.need(topId, g - y)]++;
            n++;
        }
        return n;
    }

    /**
     * Picked blocks: the piece's kept ground ({@link QuarryRestore#pack}ed columns) made solid: {@code top} at the ground,
     * stone under it, air above. Under Dirt and stone a grass top gets dirt under it; any other top gets stone.
     */
    public record Picked(int[] cols, int minY, BlockState top) implements SeedTerrain.Copy {
        @Override
        public BlockState at(int x, int y, int z) {
            int g = QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY);
            if (g == Integer.MIN_VALUE || y > g) return Blocks.AIR.defaultBlockState();
            return y == g ? top : Blocks.STONE.defaultBlockState();
        }

        @Override
        public int top(int x, int z) {
            return QuarryRestore.y(cols[QuarryRestore.index(x, z)], minY);
        }
    }
}
