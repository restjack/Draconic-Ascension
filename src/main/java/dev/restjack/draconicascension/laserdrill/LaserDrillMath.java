package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.List;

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
     */
    public record Tuning(int[] maxSize, int[] range, double[] speed, long[] energyPerBlock, long[] capacity, long[] receive,
                         double ticksPerHardness, boolean mineTileEntities) {
        public static final Tuning DEFAULT = new Tuning(new int[]{3, 5, 7, 9}, new int[]{12, 16, 24, 32},
                new double[]{1.0, 1.6, 2.5, 4.0}, new long[]{600, 900, 1_400, 2_000},
                new long[]{1_000_000, 4_000_000, 16_000_000, 64_000_000}, new long[]{10_000, 40_000, 160_000, 640_000},
                6.0, false);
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
}
