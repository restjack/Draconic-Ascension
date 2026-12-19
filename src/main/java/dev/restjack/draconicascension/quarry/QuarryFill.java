package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.SeedTerrain;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * #527: the Jobs tab's Restore, a fill-only pass over the job's area (or the Setup area), kept apart from the mining
 * loop. It is the #519 Restore only job ({@link QuarryTile#fillArea}): each piece's ground comes from this quarry's saved
 * ground, else the seed copy when its check agrees, else level ground from the ring just outside the area; the restore
 * pass then fills only air under that ground, so blocks a player placed are never replaced. This class holds the parts
 * that do not need the tile:
 * <ul>
 *   <li>{@link #area}: which area a press fills (the stopped job's, the finished job's, or the Setup's).</li>
 *   <li>{@link Picked}: the shape for Fill with Dirt and stone: solid up to the ground, grass on top.</li>
 *   <li>{@link Estimate} and {@link #column}: the cost shown before it starts (blocks, OP, items missing).</li>
 *   <li>{@link #ASK_TICKS}: the first press shows the cost, a second press within this time starts it.</li>
 *   <li>#527 redesign: {@link #order} and {@link #standIn}, the blocks come from what is fed: dirt only gives dirt,
 *       stone only gives stone, both give dirt on top and stone below; when one runs out the other is used.
 *       Cobblestone and cobbled deepslate count as stone and go down as real stone and deepslate.</li>
 *   <li>{@link #speed}: the fill goes at the speed the quarry digs (Speed modules and Extra Heads count). #593: in a
 *       Restore only job and the pass after a dig, each head fills its own piece at one head's speed; #595: As it digs
 *       and in a Flatten, each head fills the strip it mined of the piece they share, at one head's speed.</li>
 * </ul>
 */
public final class QuarryFill {
    private QuarryFill() {}

    /** A second press within this many ticks of the first (which showed the cost) starts the fill. */
    public static final int ASK_TICKS = 200;
    /** #540: ticks between two cost looks (each reads the whole area), however the presses and the Fill with choice go. */
    public static final int ESTIMATE_GAP = 20;

    /** What a press of Restore does: refuse (a job is running), carry on a stopped fill, or fill an area. */
    public enum Area {
        /** A job is running: Stop it first. */
        RUNNING,
        /** A stopped fill-only job: Restore carries it on, like Resume. */
        RESUME,
        /** A stopped job: its area is filled instead (its saved ground is used). */
        JOB,
        /** The job just finished (still on the Jobs tab): its area. */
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

    /** #540: a cost look at {@code now} comes too soon after the last one at {@code last} ({@link Long#MIN_VALUE}: none yet). */
    public static boolean tooSoon(long last, long now) {
        return last != Long.MIN_VALUE && now >= last && now - last < ESTIMATE_GAP;
    }

    /**
     * The cost before it starts: {@code blocks} to put down, the power for them ({@code op}), the items still {@code missing}
     * after what it has to hand, and the pieces whose chunk is not loaded ({@code unloaded}, left out).
     */
    public record Estimate(long blocks, long op, long missing, int unloaded, int[] from, int filled, int open, long[] need) {
        /**
         * #589: {@code from}: #594 the columns whose ground is saved, from the world seed, level ground, then the pieces
         * whose seed copy is still being checked. #594: {@code filled} columns get at least one block, of the area's
         * {@code open} columns (ground now under the land round the area); {@code need}: the blocks by group.
         */
        public Estimate(long blocks, long op, long missing, int unloaded, int[] from) {
            this(blocks, op, missing, unloaded, from, 0, 0, new long[QuarryRestoreSettings.NEEDS]);
        }

        public Estimate(long blocks, long op, long missing, int unloaded) {
            this(blocks, op, missing, unloaded, new int[4]);
        }

        /** #594: almost nothing would be put back ({@link #little}). */
        public boolean little() {
            return QuarryFill.little(filled, open);
        }
    }

    /** #594: a Restore warns first when it would fill under this share (percent) of the area's open columns. */
    public static final int LITTLE_PERCENT = 5;

    /** #594: {@code filled} columns of {@code open} is almost nothing (under {@link #LITTLE_PERCENT}); no open column: no. */
    public static boolean little(int filled, int open) {
        return open > 0 && (long) filled * 100 < (long) open * LITTLE_PERCENT;
    }

    /**
     * Items short: the need past what it has, all groups together (#527 redesign: one kind fills in for the other when
     * it runs out, so dirt to spare covers a stone spot and the other way round).
     */
    public static long missing(long[] need, long[] have) {
        long n = 0, h = 0;
        for (int i = 0; i < QuarryRestoreSettings.NEEDS; i++) {
            n += i < need.length ? need[i] : 0;
            h += i < have.length ? have[i] : 0;
        }
        return Math.max(0, n - h);
    }

    /** One group's need past what it has of that group (the "short" on the Restore tab), 0 when it has enough. */
    public static long shortOf(long[] need, long[] have, int group) {
        return Math.max(0, (group < need.length ? need[group] : 0) - (group < have.length ? have[group] : 0));
    }

    /**
     * #527 redesign: the items a spot may take, in this order: the ones it asks for (its own ways, best first), then the
     * rest of its kind, then the other kind. A stone spot asks for stone or cobblestone; any other spot (grass, dirt, a
     * biome surface block such as sand) is a dirt kind of spot.
     */
    public static List<String> order(List<String> asked) {
        boolean stone = false;
        for (String id : asked) stone |= QuarryRestoreSettings.STONE_ITEMS.contains(id);
        List<String> out = new ArrayList<>(asked);
        List<String> first = stone ? QuarryRestoreSettings.STONE_ITEMS : QuarryRestoreSettings.DIRT_ITEMS,
                then = stone ? QuarryRestoreSettings.DIRT_ITEMS : QuarryRestoreSettings.STONE_ITEMS;
        for (String id : first) if (!out.contains(id)) out.add(id);
        for (String id : then) if (!out.contains(id)) out.add(id);
        return out;
    }

    /**
     * #527 redesign: the block an item put in for another (one of {@link #order}'s extras) goes down as, for a spot that
     * wanted {@code wanted}: dirt (or a grass block) is grass where grass was wanted, else dirt; stone and cobblestone are
     * stone; deepslate and cobbled deepslate are deepslate. Null for any other item (the spot's own block).
     */
    public static @org.jetbrains.annotations.Nullable String standIn(String item, String wanted) {
        String mc = "minecraft:";
        if (QuarryRestoreSettings.DIRT_ITEMS.contains(item)) return wanted.equals(mc + "grass_block") ? mc + "grass_block" : mc + "dirt";
        if (item.equals(mc + "stone") || item.equals(mc + "cobblestone")) return mc + "stone";
        if (item.equals(mc + "deepslate") || item.equals(mc + "cobbled_deepslate")) return mc + "deepslate";
        return null;
    }

    /**
     * #527 redesign: the fill's speed (a budget a tick, as a head's mining speed): the speed one head digs at ({@code
     * perHead}, Speed modules counted) times the heads at work. #593: the total of the restore pass, where each head
     * fills its own piece at {@code perHead} (#595: As it digs and Flatten, each head its strip of the shared piece).
     */
    public static double speed(double perHead, int heads) {
        return perHead * Math.max(1, heads);
    }

    /**
     * #527 redesign: the beam and the place sound go at most once every this many ticks a head: a sound tied to fast
     * work plays at most once per {@code UiSounds.MACHINE_GAP_TICKS} (the style guide's half a second).
     */
    public static final int FX_GAP = 10;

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
     * Fill with Dirt and stone: the piece's kept ground ({@link QuarryRestore#pack}ed columns) made solid: {@code top}
     * (grass) at the ground, stone under it, air above. The fill's rule puts three dirt under a grass top, stone below.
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
