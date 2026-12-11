package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Crystal Laser Drill maths (#375 part 1), plain Java so {@code LaserDrillMathTest} can check it: the numbers per tier,
 * the mining area in front of the hit face, the break time of one block, the crack stage and the size cap.
 * <p>
 * Tier index: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (as everywhere in DA).
 */
public final class LaserDrillMath {
    private LaserDrillMath() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, CHAOTIC = 3;
    /** Module grid size per tier (square): Drake 2x2 to Chaotic 5x5. */
    public static final int[] GRID = {2, 3, 4, 5};
    /** The longest range the config allows, in blocks. */
    public static final int MAX_RANGE = 64;
    /** The widest area the config allows (an odd number). */
    public static final int MAX_SIZE = 15;
    /** No block breaks faster than this, in ticks. */
    public static final int MIN_TICKS = 2;

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param maxSize          widest area per tier (3 = 3x3); DE's AOE module sets the size up to this
     * @param range            beam length per tier, in blocks
     * @param speed            mining speed per tier (Drake 1)
     * @param energyPerBlock   OP one broken block costs, per tier
     * @param capacity         OP the drill holds without Energy modules, per tier
     * @param receive          OP a tick it takes from a charger, per tier
     * @param ticksPerHardness ticks a block of hardness 1 takes at speed 1
     * @param mineTileEntities blocks with a block entity (chests, machines) may be mined
     * @param veinLimit        most blocks one vein takes in Vein mode, per tier (part 2)
     */
    public record Tuning(int[] maxSize, int[] range, double[] speed, long[] energyPerBlock, long[] capacity, long[] receive,
                         double ticksPerHardness, boolean mineTileEntities, int[] veinLimit) {
        public static final Tuning DEFAULT = new Tuning(new int[]{3, 5, 7, 9}, new int[]{12, 16, 24, 32},
                new double[]{1.0, 1.6, 2.5, 4.0}, new long[]{600, 900, 1_400, 2_000},
                new long[]{1_000_000, 4_000_000, 16_000_000, 64_000_000}, new long[]{10_000, 40_000, 160_000, 640_000},
                6.0, false, new int[]{16, 32, 64, 128});
    }

    static int tier(int tier) {
        return Math.max(0, Math.min(CHAOTIC, tier));
    }

    /** Beam length, 1 to {@link #MAX_RANGE} blocks. */
    public static int range(Tuning u, int tier) {
        return Math.max(1, Math.min(MAX_RANGE, u.range()[tier(tier)]));
    }

    /** The tier's widest area as a radius: 3x3 is 1, 9x9 is 4 (an even width rounds down). */
    public static int maxRadius(Tuning u, int tier) {
        int w = Math.max(1, Math.min(MAX_SIZE, u.maxSize()[tier(tier)]));
        return (w - 1) / 2;
    }

    /**
     * The radius the drill mines with: DE's AOE module ({@code aoeModule}, 0 without one) capped by the tier, then the
     * grid's "Mining AOE" setting ({@code setting}, below 0 for "not set": the cap) capped by that.
     */
    public static int radius(Tuning u, int tier, int aoeModule, int setting) {
        int cap = Math.max(0, Math.min(aoeModule, maxRadius(u, tier)));
        return setting < 0 ? cap : Math.min(setting, cap);
    }

    public static double speed(Tuning u, int tier) {
        return Math.max(0.01, u.speed()[tier(tier)]);
    }

    /** OP one block costs (0 for a player in creative mode). */
    public static long cost(Tuning u, int tier, boolean creative) {
        return creative ? 0 : Math.max(0, u.energyPerBlock()[tier(tier)]);
    }

    public static long capacity(Tuning u, int tier) {
        return Math.max(1, u.capacity()[tier(tier)]);
    }

    public static long receive(Tuning u, int tier) {
        return Math.max(1, u.receive()[tier(tier)]);
    }

    /**
     * Ticks one block takes: {@code ticksPerHardness x hardness / (tier speed x (1 + DE speed modules))}, at least
     * {@link #MIN_TICKS}. {@code speedModules} is DE's summed speed bonus (a Wyvern Speed module adds 0.25).
     */
    public static int breakTicks(Tuning u, int tier, float hardness, double speedModules) {
        double t = Math.max(0, u.ticksPerHardness()) * Math.max(0, hardness) / (speed(u, tier) * (1 + Math.max(0, speedModules)));
        return (int) Math.max(MIN_TICKS, Math.min(Integer.MAX_VALUE / 2, Math.ceil(t - 1e-9)));
    }

    /** Vanilla crack stage 0 to 9 for {@code done} of {@code needed} ticks. */
    public static int stage(double done, int needed) {
        if (needed <= 0) return 9;
        return (int) Math.max(0, Math.min(9, Math.floor(done * 10 / needed)));
    }

    /** A block position, without Minecraft classes. */
    public record P(int x, int y, int z) {}

    /**
     * The blocks the beam works on: a square of side {@code 2 radius + 1} centred on the hit block, in the plane of the
     * hit face, {@code depth} layers deep going into the surface (away from the face). The hit block comes first.
     *
     * @param axis     the hit face's axis: 0 x, 1 y, 2 z
     * @param positive the hit face points the positive way along {@code axis} (the top of a block: y, positive)
     */
    public static List<P> area(P hit, int axis, boolean positive, int radius, int depth) {
        int r = Math.max(0, radius), d = Math.max(1, depth);
        int into = positive ? -1 : 1;
        List<P> out = new ArrayList<>((2 * r + 1) * (2 * r + 1) * d);
        out.add(hit);
        for (int k = 0; k < d; k++)
            for (int a = -r; a <= r; a++)
                for (int b = -r; b <= r; b++) {
                    if (k == 0 && a == 0 && b == 0) continue;
                    int dk = k * into;
                    out.add(switch (axis) {
                        case 0 -> new P(hit.x() + dk, hit.y() + a, hit.z() + b);
                        case 1 -> new P(hit.x() + a, hit.y() + dk, hit.z() + b);
                        default -> new P(hit.x() + a, hit.y() + b, hit.z() + dk);
                    });
                }
        return out;
    }

    // ------------------------------------------------------------------ part 2: modes and settings

    /** Modes (the wheel's Mode slice and inner ring), saved by number. */
    public static final int AREA = 0, ORE = 1, VEIN = 2, TUNNEL = 3, MODES = 4;
    public static final String[] MODE_NAMES = {"area", "ore", "vein", "tunnel"};
    /** Area and Ore only: layers deep. */
    public static final int MIN_DEPTH = 1, MAX_DEPTH = 3;
    /** Tunnel length in blocks, in steps of {@link #LENGTH_STEP}. */
    public static final int MIN_LENGTH = 8, MAX_LENGTH = 64, LENGTH_STEP = 8;
    /** The range setting moves in steps of this many blocks. */
    public static final int RANGE_STEP = 4;
    /** Volume in percent, in steps of {@link #VOLUME_STEP}. */
    public static final int MAX_VOLUME = 100, VOLUME_STEP = 10;
    /** The most a config vein limit can be. */
    public static final int MAX_VEIN = 1024;
    /** The low-energy warning shows below this share of a full drill. */
    public static final int LOW_PERCENT = 10;

    /** The wheel's settings, by number: the 8 slices clockwise from the top, then the centre (volume). */
    public static final int K_MODE = 0, K_SIZE = 1, K_DEPTH = 2, K_RANGE = 3, K_FILTER = 4, K_MAGNET = 5, K_CHEST = 6, K_FLOOR = 7,
            K_VOLUME = 8, KEYS = 9;
    public static final String[] KEY_NAMES = {"mode", "size", "depth", "range", "filter", "magnet", "chest", "floor", "volume"};

    /**
     * The drill's own settings, set on the wheel and kept on the item. The size is not here: it is Draconic's
     * "Mining AOE" grid setting, so the grid and the wheel show the same.
     *
     * @param mode      {@link #AREA}, {@link #ORE}, {@link #VEIN} or {@link #TUNNEL}
     * @param depth     layers deep in Area and Ore only, 1 to 3
     * @param length    tunnel length, 8 to 64
     * @param range     beam length in blocks; 0 = the tier's full range
     * @param keepFloor never break the block under the player's feet
     * @param volume    the drill's sounds, 0 to 100 percent
     * @param magnet    part 3: with a Magnet module, drops go into the inventory (on by default)
     * @param chest     part 3: with a Rift Link module linked to a container, drops go there (on by default)
     */
    public record Settings(int mode, int depth, int length, int range, boolean keepFloor, int volume, boolean magnet, boolean chest) {
        public static final Settings DEFAULT = new Settings(AREA, 1, 16, 0, true, MAX_VOLUME, true, true);

        /** Part 2's six settings; part 3's Magnet and Chest on. */
        public Settings(int mode, int depth, int length, int range, boolean keepFloor, int volume) {
            this(mode, depth, length, range, keepFloor, volume, true, true);
        }

        /** Every value inside its range (a stored or sent value can be anything). */
        public Settings clamped() {
            int m = mode < 0 || mode >= MODES ? AREA : mode;
            int len = Math.max(MIN_LENGTH, Math.min(MAX_LENGTH, length));
            len = Math.round(len / (float) LENGTH_STEP) * LENGTH_STEP;
            return new Settings(m, Math.max(MIN_DEPTH, Math.min(MAX_DEPTH, depth)), len, Math.max(0, Math.min(MAX_RANGE, range)), keepFloor,
                    Math.max(0, Math.min(MAX_VOLUME, volume)), magnet, chest);
        }

        /** A copy with one setting changed ({@code K_*}; booleans: 0 off, else on), clamped. Unknown keys change nothing. */
        public Settings with(int key, int value) {
            return switch (key) {
                case K_MODE -> new Settings(value, depth, length, range, keepFloor, volume, magnet, chest).clamped();
                case K_DEPTH -> new Settings(mode, value, length, range, keepFloor, volume, magnet, chest).clamped();
                case K_RANGE -> new Settings(mode, depth, length, value, keepFloor, volume, magnet, chest).clamped();
                case K_FLOOR -> new Settings(mode, depth, length, range, value != 0, volume, magnet, chest).clamped();
                case K_VOLUME -> new Settings(mode, depth, length, range, keepFloor, value, magnet, chest).clamped();
                case K_MAGNET -> new Settings(mode, depth, length, range, keepFloor, volume, value != 0, chest).clamped();
                case K_CHEST -> new Settings(mode, depth, length, range, keepFloor, volume, magnet, value != 0).clamped();
                default -> clamped();
            };
        }

        /** The Depth slice's value: tunnel length in Tunnel mode, layers deep otherwise (saved apart, so each mode keeps its own). */
        public Settings withDepthSlice(int value) {
            return mode == TUNNEL ? new Settings(mode, depth, value, range, keepFloor, volume, magnet, chest).clamped() : with(K_DEPTH, value);
        }
    }

    /** Next mode one way round ({@code dir} 1 or -1), wrapping. */
    public static int nextMode(int mode, int dir) {
        return Math.floorMod(mode + dir, MODES);
    }

    /** The beam length with the range setting (0 = full): never past the tier's range, at least 1. */
    public static int range(Tuning u, int tier, int setting) {
        return range(u, tier, setting, 0);
    }

    /** Part 3: the longest beam with Range modules ({@code bonus} blocks), never past {@link #MAX_RANGE}. */
    public static int maxRange(Tuning u, int tier, int bonus) {
        return Math.max(1, Math.min(MAX_RANGE, range(u, tier) + Math.max(0, bonus)));
    }

    /** The beam length with the range setting (0 = full) and Range modules ({@code bonus} blocks). */
    public static int range(Tuning u, int tier, int setting, int bonus) {
        int max = maxRange(u, tier, bonus);
        return setting <= 0 ? max : Math.max(1, Math.min(max, setting));
    }

    /**
     * The range setting one step from {@code current} (an effective range): {@link #RANGE_STEP} blocks a step, from
     * one step to the tier's range. Reaching the full range stores 0 ("full"), so a later Range module adds to it.
     */
    public static int stepRange(Tuning u, int tier, int current, int dir) {
        return stepRange(u, tier, 0, current, dir);
    }

    /** {@link #stepRange(Tuning, int, int, int)} up to the range with Range modules ({@code bonus} blocks). */
    public static int stepRange(Tuning u, int tier, int bonus, int current, int dir) {
        int max = maxRange(u, tier, bonus), low = Math.min(RANGE_STEP, max);
        int next = dir > 0 ? (current / RANGE_STEP + 1) * RANGE_STEP : ((current + RANGE_STEP - 1) / RANGE_STEP - 1) * RANGE_STEP;
        next = Math.max(low, Math.min(max, next));
        return next >= max ? 0 : next;
    }

    /** The tunnel length one step on ({@link #LENGTH_STEP}), 8 to 64. */
    public static int stepLength(int length, int dir) {
        return Math.max(MIN_LENGTH, Math.min(MAX_LENGTH, length + dir * LENGTH_STEP));
    }

    public static int stepVolume(int volume, int dir) {
        return Math.max(0, Math.min(MAX_VOLUME, volume + dir * VOLUME_STEP));
    }

    /** Most blocks one vein takes (Drake 16 to Chaotic 128 by default). */
    public static int veinLimit(Tuning u, int tier) {
        return Math.max(1, Math.min(MAX_VEIN, u.veinLimit()[tier(tier)]));
    }

    /** Does a block go in this mode's area: Ore only keeps ores ({@code c:ores}); the other modes keep every block. */
    public static boolean keeps(int mode, boolean ore) {
        return mode != ORE || ore;
    }

    /** Below the low-energy line ({@link #LOW_PERCENT} of a full drill). */
    public static boolean low(long stored, long max) {
        return max > 0 && stored * 100 < max * LOW_PERCENT;
    }

    /**
     * A vein: the blocks joined to {@code start} (by a face, an edge or a corner) for which {@code same} is true, nearest
     * first, at most {@code limit}. {@code start} is first when {@code same} takes it; otherwise the list is empty.
     */
    public static List<P> vein(P start, Predicate<P> same, int limit) {
        List<P> out = new ArrayList<>();
        if (limit <= 0 || !same.test(start)) return out;
        Set<P> seen = new HashSet<>();
        ArrayDeque<P> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && out.size() < limit) {
            P q = queue.poll();
            out.add(q);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        P n = new P(q.x() + dx, q.y() + dy, q.z() + dz);
                        if (seen.add(n) && same.test(n)) queue.add(n);
                    }
        }
        return out;
    }

    /**
     * Layer {@code k} (0 = the face hit when the tunnel started) of a tunnel going into the surface from {@code start}:
     * a square of side {@code 2 radius + 1} across the tunnel, centred on its line.
     */
    public static List<P> tunnelLayer(P start, int axis, boolean positive, int radius, int k) {
        int into = positive ? -1 : 1, d = k * into;
        P c = switch (axis) {
            case 0 -> new P(start.x() + d, start.y(), start.z());
            case 1 -> new P(start.x(), start.y() + d, start.z());
            default -> new P(start.x(), start.y(), start.z() + d);
        };
        return area(c, axis, positive, radius, 1);
    }

    /**
     * Which layer of a tunnel a block is in (0 to {@code length - 1}), or -1 when it is outside the tunnel (beside it,
     * before its start or past its end).
     */
    public static int tunnelIndex(P start, int axis, boolean positive, int radius, int length, P q) {
        int into = positive ? -1 : 1;
        int along, a, b;
        switch (axis) {
            case 0 -> { along = (q.x() - start.x()) * into; a = q.y() - start.y(); b = q.z() - start.z(); }
            case 1 -> { along = (q.y() - start.y()) * into; a = q.x() - start.x(); b = q.z() - start.z(); }
            default -> { along = (q.z() - start.z()) * into; a = q.x() - start.x(); b = q.y() - start.y(); }
        }
        if (along < 0 || along >= length || Math.abs(a) > radius || Math.abs(b) > radius) return -1;
        return along;
    }

    // ------------------------------------------------------------------ part 3: DA modules and links

    /** Blocks one step of Range module adds (Wyvern 1 step, Draconic 2, Chaotic 3). */
    public static final int RANGE_PER_STEP = 4;
    /** Percent of a block's energy one step of Efficiency module saves, and the most steps that count (-45%). */
    public static final int EFFICIENCY_PERCENT = 15, MAX_EFFICIENCY = 3;
    /** Highest Fortune a module gives (Chaotic). */
    public static final int MAX_FORTUNE = 3;

    /** Blocks a Range module of {@code step} (1 Wyvern to 3 Chaotic) adds. */
    public static int rangeBonus(int step) {
        return RANGE_PER_STEP * Math.max(0, step);
    }

    /** OP one block costs with {@code efficiency} steps of Efficiency modules (capped at {@link #MAX_EFFICIENCY}). */
    public static long cost(Tuning u, int tier, boolean creative, int efficiency) {
        long base = cost(u, tier, creative);
        int steps = Math.max(0, Math.min(MAX_EFFICIENCY, efficiency));
        return base * (100 - EFFICIENCY_PERCENT * steps) / 100;
    }

    /**
     * Part 3 config numbers ([laserDrill] of the server config).
     *
     * @param linkRange         Rift Link reach per drill tier, in blocks; 0 = the whole dimension, below 0 = any dimension
     * @param crossDimensionFee OP per item a Rift Link takes to send drops to another dimension
     * @param hurtsMobs         the beam hurts the first mob in its way
     */
    public record Extras(int[] linkRange, long crossDimensionFee, boolean hurtsMobs) {
        public static final Extras DEFAULT = new Extras(new int[]{64, 256, 0, -1}, 50, false);
    }

    /** Where a Rift Link's container is, seen from the player: in reach, too far, or in another dimension it can't reach. */
    public enum Reach { OK, TOO_FAR, OTHER_DIMENSION }

    /**
     * Can a drill of {@code tier} send drops to its linked container? {@code vault}: a Rift Vault, which a Wyvern drill or
     * better reaches anywhere. Otherwise the tier's link range: blocks in the same dimension, 0 the whole dimension,
     * below 0 any dimension.
     */
    public static Reach reach(Extras x, int tier, boolean vault, boolean sameDimension, double distanceSq) {
        if (vault && tier(tier) >= 1) return Reach.OK;
        int r = x.linkRange()[tier(tier)];
        if (r < 0) return Reach.OK;
        if (!sameDimension) return Reach.OTHER_DIMENSION;
        if (r == 0) return Reach.OK;
        return distanceSq <= (double) r * r ? Reach.OK : Reach.TOO_FAR;
    }

    /** OP a Rift Link takes to send {@code items} items: the fee per item only to another dimension, never to a Rift Vault. */
    public static long linkFee(Extras x, boolean vault, boolean sameDimension, int items) {
        if (vault || sameDimension || items <= 0) return 0;
        return Math.max(0, x.crossDimensionFee()) * items;
    }

    /**
     * Smelting XP for {@code count} items at {@code perItem} each: the whole points, plus one more with the chance of the
     * part left ({@code roll} in 0 to 1), as a furnace pays.
     */
    public static int smeltXp(float perItem, int count, double roll) {
        double total = Math.max(0, perItem) * Math.max(0, count);
        int whole = (int) Math.floor(total);
        return whole + (roll < total - whole ? 1 : 0);
    }
}
