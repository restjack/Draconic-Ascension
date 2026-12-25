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

    /**
     * #396: whether the mining bar shows "N blocks left": only while a dig is running (blocks are being worked, a vein
     * or a tunnel has blocks to go). Aimed at nothing it would say "0 blocks left", which reads like a used-up drill.
     */
    public static boolean showLeft(int left) {
        return left > 0;
    }

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, CHAOTIC = 3;
    /**
     * Module grid size per tier (square). #400: Drake 4x4, Wyvern 5x5, Draconic 7x7, Chaotic 8x8 (was 2x2 to 5x5).
     * Draconic does not save the size on the item, only each module's cell, so an older drill loads at the new size with
     * every module where it was (grids only grow).
     */
    public static final int[] GRID = {4, 5, 7, 8};
    /** The longest range the config allows, in blocks. */
    public static final int MAX_RANGE = 64;
    /** The widest area the config allows (an odd number). */
    public static final int MAX_SIZE = 15;
    /**
     * #412: the Creative Laser Drill's widest area (15 = 15x15), its own cap instead of Chaotic's {@code maxSize}. Its
     * built-in AOE module reaches it, though Draconic's best AOE module alone gives 11x11.
     */
    public static final int CREATIVE_SIZE = MAX_SIZE;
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
        return maxRadius(u, tier, false);
    }

    /** #412: the drill's widest area as a radius; the Creative drill ({@code creative}) has {@link #CREATIVE_SIZE}. */
    public static int maxRadius(Tuning u, int tier, boolean creative) {
        int w = Math.max(1, Math.min(MAX_SIZE, creative ? CREATIVE_SIZE : u.maxSize()[tier(tier)]));
        return (w - 1) / 2;
    }

    /** #412: the drill's widest area as a width (9 = 9x9): what the guide and the strip show as "up to". */
    public static int maxWidth(Tuning u, int tier, boolean creative) {
        return 2 * maxRadius(u, tier, creative) + 1;
    }

    /**
     * The radius the drill mines with: DE's AOE module ({@code aoeModule}, 0 without one) capped by the tier, then the
     * grid's "Mining AOE" setting ({@code setting}, below 0 for "not set": the cap) capped by that.
     */
    public static int radius(Tuning u, int tier, int aoeModule, int setting) {
        return radius(u, tier, false, aoeModule, setting);
    }

    /**
     * {@link #radius(Tuning, int, int, int)} for any drill. #412: on the Creative drill ({@code creative}) its built-in
     * AOE module, when on, reaches the Creative cap ({@link #CREATIVE_SIZE}), whatever Draconic's module gives.
     */
    public static int radius(Tuning u, int tier, boolean creative, int aoeModule, int setting) {
        int max = maxRadius(u, tier, creative);
        int module = creative && aoeModule > 0 ? max : aoeModule;
        int cap = Math.max(0, Math.min(module, max));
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

    /** Modes (the strip's Mode tile), saved by number. */
    public static final int AREA = 0, ORE = 1, VEIN = 2, TUNNEL = 3, MODES = 4;
    public static final String[] MODE_NAMES = {"area", "ore", "vein", "tunnel"};
    /** Area and Ore only: layers deep. #473: always one layer a swing (hold use to keep going); a saved 2 or 3 loads as 1. */
    public static final int DEPTH = 1;
    /** Tunnel length in blocks, in steps of {@link #LENGTH_STEP}. */
    public static final int MIN_LENGTH = 8, MAX_LENGTH = 64, LENGTH_STEP = 8;
    /** Volume in percent, in steps of {@link #VOLUME_STEP}. */
    public static final int MAX_VOLUME = 100, VOLUME_STEP = 10;
    /** The most a config vein limit can be. */
    public static final int MAX_VEIN = 1024;
    /** The low-energy warning shows below this share of a full drill. */
    public static final int LOW_PERCENT = 10;

    /**
     * The drill's settings, by number (sent in {@code LaserDrillNet.Set}): Mode, Size, the tunnel Length, Filter,
     * Magnet, Chest, Floor, the break sounds volume, Light, Fill, Tank, Modules; #403 the laser hum and mute; #418 Undo
     * (an action, not a setting: it puts the last dig back); #437 Restore. #473: 2 was Depth (Length in Tunnel mode) and
     * is the tunnel length alone now; 3 was Range, retired (the beam always has its full reach) and refused by the server.
     */
    public static final int K_MODE = 0, K_SIZE = 1, K_LENGTH = 2, K_RANGE = 3, K_FILTER = 4, K_MAGNET = 5, K_CHEST = 6, K_FLOOR = 7,
            K_VOLUME = 8, K_LIGHT = 9, K_FILL = 10, K_TANK = 11, K_MODULES = 12, K_HUM = 13, K_MUTE = 14, K_UNDO = 15, K_RESTORE = 16, KEYS = 17;
    public static final String[] KEY_NAMES = {"mode", "size", "length", "range", "filter", "magnet", "chest", "floor", "volume", "light", "fill", "tank",
            "modules", "hum", "mute", "undo", "restore"};
    /**
     * #404: the module kind ({@link #SWITCHABLE} type name) a setting needs, or null for one that needs none. #473: the
     * strip's tile of a setting whose kind is switched off is drawn dimmer, and a click switches the kind back on.
     */
    public static String sliceModule(int key) {
        return switch (key) {
            case K_SIZE -> "aoe";
            case K_FILTER -> "laser_filter";
            case K_MAGNET -> "laser_magnet";
            case K_CHEST -> "laser_rift_link";
            case K_LIGHT -> "laser_light";
            case K_FILL -> "laser_fill";
            case K_TANK -> "laser_tank_link";
            case K_RESTORE -> "laser_restore";
            default -> null;
        };
    }

    /** Part 3b, Fill holes: the blocks the Fill tile steps through (1 = the first); 0 = off. Item ids. */
    public static final String[] FILL_BLOCKS = {"minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:stone", "minecraft:deepslate",
            "minecraft:netherrack", "minecraft:dirt", "minecraft:glass"};
    /** Part 3b, the Tank tile: off, lava and water only, or lava, water and XP. */
    public static final int TANK_OFF = 0, TANK_FLUIDS = 1, TANK_XP = 2, TANK_MODES = 3;

    /**
     * The drill's own settings, set on the strip and kept on the item. The size is not here: it is Draconic's
     * "Mining AOE" grid setting, so the grid and the strip show the same.
     *
     * @param mode      {@link #AREA}, {@link #ORE}, {@link #VEIN} or {@link #TUNNEL}
     * @param depth     layers deep in Area and Ore only: #473 always {@link #DEPTH} (a saved 2 or 3 loads as 1); the field
     *                  stays so the saved form does not change
     * @param length    tunnel length, 8 to 64
     * @param range     beam length in blocks, 0 = full: #473 always 0 (the beam always has its full reach; a saved range
     *                  loads as 0); the field stays so the saved form does not change
     * @param keepFloor never break the block under the player's feet
     * @param volume    the break sounds, 0 to 100 percent (saved as "volume": before #403 it was every drill sound)
     * @param magnet    part 3: with a Magnet module, drops go into the inventory (on by default)
     * @param chest     part 3: with a Rift Link module linked to a container, drops go there (on by default)
     * @param light     part 3b: with a Light Placer module, torches go down in the dark (on by default)
     * @param fill      part 3b: with a Fill Holes module, the block that fills gaps in tunnel walls (1 to
     *                  {@link #FILL_BLOCKS} length, default 1 cobblestone; 0 off)
     * @param tank      part 3b: with a Tank Link module, {@link #TANK_OFF}, {@link #TANK_FLUIDS} (default) or {@link #TANK_XP}
     * @param hum       #403: the laser hum, the out-of-energy fizzle, the low-energy and Ore Locate pings, 0 to 100 percent
     *                  (a drill saved before #403 takes its old volume, see {@link #hum(Integer, int)})
     * @param muted     #403: every drill sound off (a click on the Volume tile); the two levels are kept for unmute
     */
    public record Settings(int mode, int depth, int length, int range, boolean keepFloor, int volume, boolean magnet, boolean chest,
                           boolean light, int fill, int tank, int hum, boolean muted) {
        public static final Settings DEFAULT = new Settings(AREA, 1, 16, 0, true, MAX_VOLUME, true, true, true, 1, TANK_FLUIDS, MAX_VOLUME, false);

        /** Part 3b's eleven settings; #403's hum takes the old single volume, not muted. */
        public Settings(int mode, int depth, int length, int range, boolean keepFloor, int volume, boolean magnet, boolean chest,
                        boolean light, int fill, int tank) {
            this(mode, depth, length, range, keepFloor, volume, magnet, chest, light, fill, tank, volume, false);
        }

        /** #403: the break sounds as played: 0 when muted. */
        public int breakLevel() {
            return muted ? 0 : volume;
        }

        /** #403: the hum (and fizzle and pings) as played: 0 when muted. */
        public int humLevel() {
            return muted ? 0 : hum;
        }

        /** Part 2's six settings; part 3's Magnet and Chest on, part 3b's at their defaults. */
        public Settings(int mode, int depth, int length, int range, boolean keepFloor, int volume) {
            this(mode, depth, length, range, keepFloor, volume, true, true);
        }

        /** Part 3a's eight settings; part 3b's at their defaults. */
        public Settings(int mode, int depth, int length, int range, boolean keepFloor, int volume, boolean magnet, boolean chest) {
            this(mode, depth, length, range, keepFloor, volume, magnet, chest, true, 1, TANK_FLUIDS);
        }

        /**
         * Every value inside its range (a stored or sent value can be anything). #473 (load migration of the drill's
         * saved settings, which every load and change goes through): Depth and Range left the settings, so a drill saved
         * with depth 2 or 3 or a shorter range loads with depth 1 and the full range; every other setting is kept.
         */
        public Settings clamped() {
            int m = mode < 0 || mode >= MODES ? AREA : mode;
            int len = Math.max(MIN_LENGTH, Math.min(MAX_LENGTH, length));
            len = Math.round(len / (float) LENGTH_STEP) * LENGTH_STEP;
            return new Settings(m, DEPTH, len, 0, keepFloor,
                    Math.max(0, Math.min(MAX_VOLUME, volume)), magnet, chest, light, Math.max(0, Math.min(FILL_BLOCKS.length, fill)),
                    tank < 0 || tank >= TANK_MODES ? TANK_FLUIDS : tank, Math.max(0, Math.min(MAX_VOLUME, hum)), muted);
        }

        /**
         * A copy with one setting changed ({@code K_*}; booleans: 0 off, else on), clamped. Unknown keys change nothing.
         * #403: setting the break sounds or the hum level also unmutes, so the change is heard.
         */
        public Settings with(int key, int value) {
            int mo = mode, le = length, vo = volume, fi = fill, ta = tank, hu = hum;
            boolean fl = keepFloor, mg = magnet, ch = chest, li = light, mu = muted;
            switch (key) {
                case K_MODE -> mo = value;
                case K_LENGTH -> le = value;
                case K_FLOOR -> fl = value != 0;
                case K_VOLUME -> { vo = value; mu = false; }
                case K_MAGNET -> mg = value != 0;
                case K_CHEST -> ch = value != 0;
                case K_LIGHT -> li = value != 0;
                case K_FILL -> fi = value;
                case K_TANK -> ta = value;
                case K_HUM -> { hu = value; mu = false; }
                case K_MUTE -> mu = value != 0;
                default -> {}
            }
            return new Settings(mo, depth, le, range, fl, vo, mg, ch, li, fi, ta, hu, mu).clamped();
        }
    }

    /**
     * #403, reading a saved drill: the hum level saved, or (a drill saved before #403, one volume for every sound) its
     * old volume, so both new settings start where the one was.
     */
    public static int hum(Integer saved, int volume) {
        return saved != null ? saved : volume;
    }

    /**
     * #403: the block whose break sound a dig plays once: the aimed block if it broke, else the one that broke most
     * often (the first of those on a tie); null when nothing broke.
     */
    public static <T> T digSound(List<T> broken, T aimed) {
        if (broken.isEmpty()) return null;
        if (aimed != null && broken.contains(aimed)) return aimed;
        java.util.Map<T, Integer> count = new java.util.LinkedHashMap<>();
        for (T b : broken) count.merge(b, 1, Integer::sum);
        T best = null;
        int most = 0;
        for (var e : count.entrySet())
            if (e.getValue() > most) {
                best = e.getKey();
                most = e.getValue();
            }
        return best;
    }

    /**
     * #403: how much louder the one break sound of a dig is than one block's: 1 for one block, a tenth more per extra
     * block, at most {@link #DIG_LOUDER_MAX} (5 blocks or more).
     */
    public static float digLoudness(int blocks) {
        return blocks <= 1 ? 1F : Math.min(DIG_LOUDER_MAX, 1F + 0.1F * (blocks - 1));
    }

    /** #403: the most a dig's one break sound is raised. */
    public static final float DIG_LOUDER_MAX = 1.4F;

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

    /** #400: blocks a Range module adds, by the module's tier (Drake +2, Wyvern +4, Draconic +8, Chaotic +12). */
    public static final int[] RANGE_BLOCKS = {2, 4, 8, 12};
    /** #400: percent less energy a block an Efficiency module gives, by its tier (Drake 8 to Chaotic 45). */
    public static final int[] EFFICIENCY_PERCENTS = {8, 15, 30, 45};
    /** Efficiency modules add up to at most this many percent. */
    public static final int MAX_EFFICIENCY = 45;
    /** Highest Fortune a module gives (Chaotic). */
    public static final int MAX_FORTUNE = 3;

    /** Blocks a Range module of module tier {@code tier} (0 Drake to 3 Chaotic) adds. */
    public static int rangeBlocks(int tier) {
        return RANGE_BLOCKS[tier(tier)];
    }

    /** Percent an Efficiency module of module tier {@code tier} (0 Drake to 3 Chaotic) saves. */
    public static int efficiencyPercent(int tier) {
        return EFFICIENCY_PERCENTS[tier(tier)];
    }

    /** OP one block costs with {@code efficiency} percent of Efficiency modules (capped at {@link #MAX_EFFICIENCY}). */
    public static long cost(Tuning u, int tier, boolean creative, int efficiency) {
        return perBlock(cost(u, tier, creative), 0, efficiency);
    }

    // ------------------------------------------------------------------ #400: power for active modules

    /**
     * #400: the energy a block with modules: {@code base} x (100 + {@code extra}) % x (100 - {@code efficiency}) %, the
     * Efficiency last and capped at {@link #MAX_EFFICIENCY}, rounded to the nearest OP.
     */
    public static long perBlock(long base, int extra, int efficiency) {
        long b = Math.max(0, base);
        int e = Math.max(0, Math.min(MAX_EFFICIENCY, efficiency));
        long x = Math.max(0, extra);
        return (b * (100 + x) * (100 - e) + 5_000) / 10_000;
    }

    /** #400: OP for work done by the work-only modules: {@code percent} of the base block, then Efficiency, rounded. */
    public static long workCost(long base, int percent, int efficiency) {
        if (percent <= 0) return 0;
        int e = Math.max(0, Math.min(MAX_EFFICIENCY, efficiency));
        return (Math.max(0, base) * percent * (100 - e) + 5_000) / 10_000;
    }

    /**
     * #400 config numbers ([laserDrill.moduleCost]): percent of the drill's base energy a block that each active module
     * adds. Per module tier (0 Drake to 3 Chaotic) for Range and Fortune (Fortune has no Drake module); work-only modules
     * pay per thing they do (a bucket moved, a block frozen, a block placed, a torch, #417 a lava or water block cleared).
     * #608 round 2: Rift Link per drill tier (0 Drake to 3 Chaotic), the same in every dimension.
     */
    public record ModuleCosts(int[] range, int[] fortune, int silk, int smelt, int magnet, int xp, int[] riftLink,
                              int filter, int speed, int tankLink, int freeze, int fill, int light, int shears, int liquidVoid, int restore) {
        /**
         * #608 round 2: Rift Link power by drill: Drake high (+20%, the old other-dimension price), Wyvern medium (+10%,
         * the old same-dimension price), Draconic low (+5%), Chaotic none.
         */
        public static final int[] RIFT_LINK = {20, 10, 5, 0};
        public static final ModuleCosts DEFAULT = new ModuleCosts(new int[]{2, 5, 10, 15}, new int[]{0, 10, 20, 30}, 10, 25, 5, 5, RIFT_LINK.clone(),
                5, 10, 10, 10, 5, 5, 5, 5, 10);

        /** Before #437: Restore at its default (+10% a block put back). */
        public ModuleCosts(int[] range, int[] fortune, int silk, int smelt, int magnet, int xp, int[] riftLink,
                           int filter, int speed, int tankLink, int freeze, int fill, int light, int shears, int liquidVoid) {
            this(range, fortune, silk, smelt, magnet, xp, riftLink, filter, speed, tankLink, freeze, fill, light, shears, liquidVoid, 10);
        }
    }

    /**
     * #400: the active modules that cost a share of every block. A module that is switched off (or, for Rift Link, not
     * sending) is not here.
     *
     * @param range    active Range modules per module tier (0 Drake to 3 Chaotic)
     * @param fortune  Fortune level 0 to 3 (1 Wyvern to 3 Chaotic)
     * @param riftLink 0 not sending (#642: also while the container is out of the tier's reach); #608 round 2: 1 to 4
     *                 sending, from a Drake (1) to a Chaotic (4) drill, in any dimension or to a Rift Vault
     * @param speed    active Draconic Speed modules
     * @param shears   #416: the Shears module is on
     */
    public record Load(int[] range, int fortune, boolean silk, boolean smelt, boolean magnet, boolean xp, int riftLink, boolean filter, int speed,
                       boolean shears) {
        public static final Load NONE = new Load(new int[4], 0, false, false, false, false, 0, false, 0, false);
    }

    /** #400: the extra percent of the base a block costs with {@code load}. */
    public static int extraPercent(ModuleCosts c, Load load) {
        int x = 0;
        for (int t = 0; t < Math.min(4, load.range().length); t++) x += Math.max(0, load.range()[t]) * at(c.range(), t);
        if (load.fortune() > 0) x += at(c.fortune(), Math.min(MAX_FORTUNE, load.fortune()));
        if (load.silk()) x += c.silk();
        if (load.smelt()) x += c.smelt();
        if (load.magnet()) x += c.magnet();
        if (load.xp()) x += c.xp();
        if (load.riftLink() > 0) x += at(c.riftLink(), Math.min(CHAOTIC, load.riftLink() - 1));
        if (load.filter()) x += c.filter();
        if (load.shears()) x += c.shears();
        x += Math.max(0, load.speed()) * c.speed();
        return Math.max(0, x);
    }

    /** #400: the percent of the base one tick's work cost (buckets moved, blocks frozen and placed, torches, #417 blocks voided). */
    public static int workPercent(ModuleCosts c, int pulled, int frozen, int filled, int torches, int voided) {
        return Math.max(0, pulled) * c.tankLink() + Math.max(0, frozen) * c.freeze() + Math.max(0, filled) * c.fill() + Math.max(0, torches) * c.light()
                + Math.max(0, voided) * c.liquidVoid();
    }

    private static int at(int[] a, int i) {
        return i >= 0 && i < a.length ? Math.max(0, a[i]) : 0;
    }

    /**
     * #400: the module kinds (Draconic module type names) a drill can switch off. DA reads every one of these in its own
     * code, or (Energy Link) Draconic's own enabled setting. Energy storage and modules DA does not read stay on.
     */
    public static final List<String> SWITCHABLE = List.of("laser_range", "laser_efficiency", "laser_fortune", "laser_silk", "laser_magnet",
            "laser_smelt", "laser_xp", "laser_rift_link", "laser_light", "laser_freeze", "laser_fill", "laser_ping", "laser_tank_link", "laser_filter",
            "laser_shears", "laser_muffler", "laser_liquid_void", "laser_restore", "aoe", "speed", "junk_filter", "ender_collection", "energy_link", "soulbound");

    // ------------------------------------------------------------------ #419: the Muffler module

    /** #419: the Muffler's default: the drill's sounds play at 20% for everyone ({@code [laserDrill] mufflerPercent}). */
    public static final int MUFFLER_PERCENT = 20;

    /**
     * #419: a drill sound's level (0 to 100 percent) as played. {@code level} is the holder's own setting as played (the
     * Volume tile for break sounds, the hum for the hum and fizzle; 0 when muted). Without a Muffler (or with it
     * switched off) that is it; with one the two percents multiply: Volume 60% and a 20% Muffler play at 12%. Rounded,
     * but never down to 0 while both are above 0, so a muffled drill is quiet, not silent.
     */
    public static int muffled(int level, boolean muffler, int percent) {
        int l = Math.max(0, Math.min(MAX_VOLUME, level));
        if (!muffler) return l;
        int p = Math.max(0, Math.min(MAX_VOLUME, percent));
        if (l == 0 || p == 0) return 0;
        return Math.max(1, (l * p + MAX_VOLUME / 2) / MAX_VOLUME);
    }

    // ------------------------------------------------------------------ #420: the client sound setting

    /**
     * #420: "Laser Drill sounds" in the client config ({@code [laserDrill] sounds}): how loud this computer plays every
     * Laser Drill sound it hears, the player's own drill and other players' drills. FULL as sent, QUIET at
     * {@code quietPercent} ({@link #QUIET_PERCENT} by default), OFF silent.
     */
    public enum HeardSounds { FULL, QUIET, OFF }

    /** #420: the default of {@code quietPercent}: QUIET plays drill sounds at 30% (a bit louder than the Muffler's 20%). */
    public static final int QUIET_PERCENT = 30;

    /** #420: the client setting as a percent: 100, {@code quietPercent} (clamped to 0 to 100) or 0. */
    public static int clientPercent(HeardSounds sounds, int quietPercent) {
        if (sounds == null) return MAX_VOLUME;
        return switch (sounds) {
            case FULL -> MAX_VOLUME;
            case QUIET -> Math.max(0, Math.min(MAX_VOLUME, quietPercent));
            case OFF -> 0;
        };
    }

    /**
     * #420: a drill sound's level (0 to 100 percent) as this computer plays it: the holder's own level (Volume tile or
     * hum, #403), times the Muffler's percent when it is fitted and on (#419), times this player's client percent
     * ({@link #clientPercent}). Volume 60%, a 20% Muffler and QUIET at 30% play at 4% (60 x 20 = 12, x 30 = 3.6). Each step
     * is rounded but never down to 0 while both sides are above 0, so only mute, Volume 0, a 0% Muffler or OFF are silent.
     */
    public static int heard(int level, boolean muffler, int mufflerPercent, int clientPercent) {
        return muffled(muffled(level, muffler, mufflerPercent), true, clientPercent);
    }

    /**
     * #420: a sound volume the server sent (it already holds the holder's level and the Muffler) as this computer plays
     * it: times the client percent. 0 when OFF.
     */
    public static float heardVolume(float sent, int clientPercent) {
        int p = Math.max(0, Math.min(MAX_VOLUME, clientPercent));
        return Math.max(0F, sent) * p / MAX_VOLUME;
    }

    /** Can a module of this type be switched off on a drill. */
    public static boolean switchable(String type) {
        return SWITCHABLE.contains(type);
    }

    /** The order kinds show on the strip's Modules tab: switchable ones in {@link #SWITCHABLE} order, then the rest by name. */
    public static int pageOrder(String type) {
        int i = SWITCHABLE.indexOf(type);
        return i >= 0 ? i : SWITCHABLE.size();
    }

    // ------------------------------------------------------------------ #416: the Shears module

    /**
     * #416: does the Shears module count a block as shear-able. {@code shearsSpeed}: what vanilla shears' own tool rules
     * give the block (1 when no rule names it; cobweb 15, leaves 15, wool 5, vines and glow lichen 2); {@code tagged}: it
     * is in the {@code draconicascension:laser_shearable} block tag (vanilla's blocks whose loot asks for shears that the
     * tool rules leave out, and whatever packs add).
     */
    public static boolean shearable(float shearsSpeed, boolean tagged) {
        return tagged || shearsSpeed > 1F;
    }

    /** #423: the shape the drill's look stops on ({@link LaserDrillAim} turns it into the game's clip shape). */
    public enum AimShape { COLLIDER, OUTLINE }

    /**
     * #423: by outline while the Shears module is on (cobwebs, vines, grass and flowers stop the beam, so one can be cut on
     * purpose), else by collision box as before (grass in front of stone is passed through to the stone).
     */
    public static AimShape aimShape(boolean shears) {
        return shears ? AimShape.OUTLINE : AimShape.COLLIDER;
    }

    /** #423: the drill's look never stops on water or lava, Shears or not. */
    public static final boolean AIM_HITS_FLUIDS = false;

    // ------------------------------------------------------------------ #417: the Liquid Void module

    /** #417: what can take a lava or water block the drill meets, in the order they try. */
    public enum LiquidStep { TANK, FREEZE, VOID }

    /**
     * #417: does Liquid Void clear a block. Only plain fluid blocks ({@code liquidBlock}: source or flowing, not a
     * waterlogged block, whose water stays until the beam mines the block) of water or lava (the fluid tags, so a pack's
     * fluid tagged as water or lava counts, as for Freeze). Other fluids (a modded oil, say) are left alone.
     */
    public static boolean voidable(boolean liquidBlock, boolean water, boolean lava) {
        return liquidBlock && (water || lava);
    }

    /**
     * #417: who gets one lava or water block, in the order they try; the first that takes it wins. A linked Rift Tank
     * first ({@code tank}: Tank Link on, the Tank tile on and a channel linked; it takes sources only, while it can reach
     * and hold them), then Freeze ({@code freeze}: it turns the block solid), then Liquid Void ({@code liquidVoid}), but
     * Void only for a block inside the dig area ({@code inArea}): the tank and Freeze also take fluid right beside a broken
     * block, Void never clears outside the area.
     */
    public static List<LiquidStep> liquidSteps(boolean tank, boolean freeze, boolean liquidVoid, boolean inArea) {
        List<LiquidStep> out = new ArrayList<>(3);
        if (tank) out.add(LiquidStep.TANK);
        if (freeze) out.add(LiquidStep.FREEZE);
        if (liquidVoid && inArea) out.add(LiquidStep.VOID);
        return out;
    }

    /** #681: what Freeze does to one fluid block. */
    public enum FreezeAction { NONE, SOLID, CLEAR }

    /**
     * #681 (the owner's pick): Freeze turns only a source block solid (lava to stone, water to packed ice); a flowing
     * water or lava block is cleared without leaving a block, so one source over a floor can't make endless packed ice.
     * Plain fluid blocks only ({@code liquidBlock}), of water or lava (the fluid tags); other fluids are left alone.
     */
    public static FreezeAction freezeAction(boolean liquidBlock, boolean source, boolean water, boolean lava) {
        if (!liquidBlock || !(water || lava)) return FreezeAction.NONE;
        return source ? FreezeAction.SOLID : FreezeAction.CLEAR;
    }

    // ------------------------------------------------------------------ #401: the Creative Laser Drill

    /** #401: Speed modules built into the Creative drill: as many as Draconic lets one item take (full speed). */
    public static final int CREATIVE_SPEED_MODULES = 8;

    /**
     * #401: Chaotic Range modules built into the Creative drill: enough to take the Chaotic beam to {@link #MAX_RANGE}
     * (3 at the default 32 blocks), at least one.
     */
    public static int creativeRangeModules(Tuning u) {
        int need = MAX_RANGE - range(u, CHAOTIC);
        return Math.max(1, (need + rangeBlocks(CHAOTIC) - 1) / rangeBlocks(CHAOTIC));
    }

    /** #401: the Creative drill's grid (square): the Chaotic size; its built-in modules fill most of it. */
    public static final int CREATIVE_GRID = 8;

    /**
     * #401: where modules of these sizes ({@code {width, height}}, placed in this order) go in a square {@code grid}: the
     * first free spot reading along each row from the top. An entry is null when a module has no room.
     */
    public static int[][] pack(int grid, List<int[]> sizes) {
        return pack(new boolean[grid][grid], sizes);
    }

    /**
     * #416: {@link #pack} into a grid that already has cells taken ({@code used[y][x]}, square; filled in as modules
     * go in), so a Creative drill saved before a new kind gets it in a free spot.
     */
    public static int[][] pack(boolean[][] used, List<int[]> sizes) {
        int grid = used.length;
        int[][] out = new int[sizes.size()][];
        for (int i = 0; i < sizes.size(); i++) {
            int w = sizes.get(i)[0], h = sizes.get(i)[1];
            search:
            for (int y = 0; y + h <= grid; y++)
                for (int x = 0; x + w <= grid; x++) {
                    if (!free(used, x, y, w, h)) continue;
                    for (int dy = 0; dy < h; dy++) for (int dx = 0; dx < w; dx++) used[y + dy][x + dx] = true;
                    out[i] = new int[]{x, y};
                    break search;
                }
        }
        return out;
    }

    private static boolean free(boolean[][] used, int x, int y, int w, int h) {
        for (int dy = 0; dy < h; dy++) for (int dx = 0; dx < w; dx++) if (used[y + dy][x + dx]) return false;
        return true;
    }

    /**
     * #401: does Silk Touch work. Fortune and Silk Touch never work together: with both fitted (only the Creative drill
     * has both) and both switched on, Fortune counts and Silk Touch reads off.
     */
    public static boolean silkWorks(boolean silkSwitchedOn, boolean fortuneFitted, boolean fortuneSwitchedOn) {
        return silkSwitchedOn && !(fortuneFitted && fortuneSwitchedOn);
    }

    /**
     * #400 / #401: the off list after switching {@code type} on or off. With {@code both} (Fortune and Silk Touch both
     * fitted), switching one of them on switches the other off, so only one is ever on.
     */
    public static java.util.SortedSet<String> switched(java.util.Collection<String> off, String type, boolean on, boolean both) {
        java.util.TreeSet<String> next = new java.util.TreeSet<>(off);
        if (on) next.remove(type);
        else next.add(type);
        if (on && both && "laser_fortune".equals(type)) next.add("laser_silk");
        if (on && both && "laser_silk".equals(type)) next.add("laser_fortune");
        return next;
    }

    /**
     * #608 round 2: which dimensions a drill tier's Rift Link reaches a plain container in (config
     * {@code [laserDrill.<tier>] linkDimensions}). SAME: its own dimension only; ANY_WITH_FEE: any dimension, paying
     * {@code crossDimensionFee} OP an item when crossing; ANY: any dimension, no fee.
     */
    public enum LinkDimensions { SAME, ANY_WITH_FEE, ANY }

    /**
     * Part 3 config numbers ([laserDrill] of the server config).
     *
     * @param linkRange         Rift Link distance limit per drill tier, in blocks, counted in the same dimension only;
     *                          0 (the default since #608 round 2) or below = no limit
     * @param crossDimensionFee OP per item a Rift Link takes to send drops to another dimension, on a tier whose
     *                          {@code linkDimensions} is {@link LinkDimensions#ANY_WITH_FEE}
     * @param hurtsMobs         the beam hurts the first mob in its way
     * @param pingRange         part 3b: Ore Ping reach per drill tier, in blocks
     * @param pingCost          part 3b: OP one Ore Ping takes
     * @param vaultAnywhere     #608: per drill tier, a linked Rift Vault is reached from anywhere (any dimension, no fee)
     *                          instead of by the chest rules; on for every tier by default (Drake too since #608)
     * @param linkDimensions    #608 round 2: per drill tier, the dimensions a plain container is reached in
     */
    public record Extras(int[] linkRange, long crossDimensionFee, boolean hurtsMobs, int[] pingRange, long pingCost, boolean[] vaultAnywhere,
                         LinkDimensions[] linkDimensions) {
        /** #608: every tier reaches a linked Rift Vault from anywhere (Drake was limited to its 64 blocks before). */
        public static final boolean[] VAULT_ANYWHERE = {true, true, true, true};
        /** #608 round 2: no distance limit on any tier. */
        public static final int[] LINK_RANGE = {0, 0, 0, 0};
        /** #608 round 2: the {@code linkRange} defaults before round 2 (a saved file with these moves to {@link #LINK_RANGE}). */
        public static final int[] OLD_LINK_RANGE = {64, 256, 0, -1};
        /** #608 round 2: Drake and Wyvern their own dimension, Draconic any (with the fee), Chaotic any (no fee). */
        public static final LinkDimensions[] LINK_DIMENSIONS = {LinkDimensions.SAME, LinkDimensions.SAME, LinkDimensions.ANY_WITH_FEE, LinkDimensions.ANY};
        public static final Extras DEFAULT = new Extras(LINK_RANGE.clone(), 50, false, new int[]{8, 16, 24, 32}, 10_000);

        /** Every tier's dimensions at their defaults ({@link #LINK_DIMENSIONS}). */
        public Extras(int[] linkRange, long crossDimensionFee, boolean hurtsMobs, int[] pingRange, long pingCost, boolean[] vaultAnywhere) {
            this(linkRange, crossDimensionFee, hurtsMobs, pingRange, pingCost, vaultAnywhere, LINK_DIMENSIONS.clone());
        }

        /** Every tier reaches a Rift Vault from anywhere ({@link #VAULT_ANYWHERE}); dimensions at their defaults. */
        public Extras(int[] linkRange, long crossDimensionFee, boolean hurtsMobs, int[] pingRange, long pingCost) {
            this(linkRange, crossDimensionFee, hurtsMobs, pingRange, pingCost, VAULT_ANYWHERE.clone());
        }

        /** Part 3a's numbers; the Ore Ping's at their defaults. */
        public Extras(int[] linkRange, long crossDimensionFee, boolean hurtsMobs) {
            this(linkRange, crossDimensionFee, hurtsMobs, new int[]{8, 16, 24, 32}, 10_000);
        }

        /** This copy with {@code dims} as the tiers' dimensions (tests). */
        public Extras withDimensions(LinkDimensions... dims) {
            return new Extras(linkRange, crossDimensionFee, hurtsMobs, pingRange, pingCost, vaultAnywhere, dims);
        }
    }

    /** Where a Rift Link's container is, seen from the player: in reach, too far, or in another dimension it can't reach. */
    public enum Reach { OK, TOO_FAR, OTHER_DIMENSION }

    /**
     * Can a drill of {@code tier} send drops to its linked container? {@code vault}: a Rift Vault, which a drill reaches
     * anywhere when its tier's {@code vaultAnywhere} is on (#608: every tier by default). Otherwise (#608 round 2): in
     * another dimension only when the tier's {@code linkDimensions} reach it; in the same dimension anywhere, unless the
     * server set a {@code linkRange} above 0 blocks. Whether the container's area is loaded is checked elsewhere.
     */
    public static Reach reach(Extras x, int tier, boolean vault, boolean sameDimension, double distanceSq) {
        if (vault && vaultAnywhere(x, tier)) return Reach.OK;
        if (!sameDimension) return dimensions(x, tier) == LinkDimensions.SAME ? Reach.OTHER_DIMENSION : Reach.OK;
        int r = limit(x, tier);
        return r == 0 || distanceSq <= (double) r * r ? Reach.OK : Reach.TOO_FAR;
    }

    /** #608 round 2: the tier's distance limit in blocks, 0 = none (a saved -1 from before round 2 is none too). */
    public static int limit(Extras x, int tier) {
        int[] r = x.linkRange();
        int t = tier(tier);
        return r == null || t >= r.length ? 0 : Math.max(0, r[t]);
    }

    /** #608 round 2: the dimensions a drill of {@code tier} reaches a plain container in (the default when unset). */
    public static LinkDimensions dimensions(Extras x, int tier) {
        LinkDimensions[] d = x.linkDimensions();
        int t = tier(tier);
        LinkDimensions v = d == null || t >= d.length ? null : d[t];
        return v != null ? v : Extras.LINK_DIMENSIONS[t];
    }

    /** #608: does a drill of {@code tier} reach a linked Rift Vault from anywhere (config {@code linkVaultAnywhere})? */
    public static boolean vaultAnywhere(Extras x, int tier) {
        boolean[] v = x.vaultAnywhere();
        int t = tier(tier);
        return v == null || t >= v.length || v[t];
    }

    /**
     * OP a Rift Link of a drill of {@code tier} takes to send {@code items} items: the fee per item only to another
     * dimension on a tier whose {@code linkDimensions} is {@link LinkDimensions#ANY_WITH_FEE} (#608 round 2: Draconic by
     * default; Chaotic pays none), never to a Rift Vault.
     */
    public static long linkFee(Extras x, int tier, boolean vault, boolean sameDimension, int items) {
        if (vault || sameDimension || items <= 0 || dimensions(x, tier) != LinkDimensions.ANY_WITH_FEE) return 0;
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

    // ------------------------------------------------------------------ part 3b: world modules, Tank Link, Ore Ping

    /** Light Placer: a torch goes where the light is below this (raw light: block or sky, whichever is higher). */
    public static final int LIGHT_BELOW = 8;
    /** Light Placer: no torch closer than this many blocks to one it placed lately (a torch's light spreads about 7). */
    public static final int LIGHT_SPACING = 6;
    /** Light Placer: how many of its own torches it remembers for the spacing. */
    public static final int LIGHT_MEMORY = 16;

    /**
     * The light at a block that was just broken. The light engine catches up a moment later, so the block itself may
     * still read as dark: its lit neighbours count too, one less each (as light spreads).
     */
    public static int lightAt(int here, int[] neighbours) {
        int best = Math.max(0, here);
        for (int n : neighbours) best = Math.max(best, n - 1);
        return Math.min(15, best);
    }

    /** Does a spot this dark want a torch? */
    public static boolean dark(int light) {
        return light < LIGHT_BELOW;
    }

    /** Is {@code q} at least {@link #LIGHT_SPACING} blocks (straight line) from every one of {@code torches}? */
    public static boolean spaced(List<P> torches, P q) {
        for (P t : torches) {
            long dx = t.x() - q.x(), dy = t.y() - q.y(), dz = t.z() - q.z();
            if (dx * dx + dy * dy + dz * dz < (long) LIGHT_SPACING * LIGHT_SPACING) return false;
        }
        return true;
    }

    /**
     * Fill holes: the ring of blocks around layer {@code k} of a tunnel, in the layer's plane: the walls left and right,
     * the roof and the floor, one block outside the square (not the corners, which no gap behind them opens).
     */
    public static List<P> tunnelRing(P start, int axis, boolean positive, int radius, int k) {
        int d = k * (positive ? -1 : 1);
        P c = switch (axis) { // the square's middle, as in tunnelLayer
            case 0 -> new P(start.x() + d, start.y(), start.z());
            case 1 -> new P(start.x(), start.y() + d, start.z());
            default -> new P(start.x(), start.y(), start.z() + d);
        };
        List<P> out = new ArrayList<>();
        int r = radius + 1;
        for (int a = -radius; a <= radius; a++) {
            for (int[] ab : new int[][]{{a, -r}, {a, r}, {-r, a}, {r, a}}) {
                out.add(switch (axis) {
                    case 0 -> new P(c.x(), c.y() + ab[0], c.z() + ab[1]);
                    case 1 -> new P(c.x() + ab[0], c.y(), c.z() + ab[1]);
                    default -> new P(c.x() + ab[0], c.y() + ab[1], c.z());
                });
            }
        }
        return out;
    }

    /** The Fill tile one step on ({@code dir} 1 or -1): off, then each of {@link #FILL_BLOCKS}, wrapping. */
    public static int stepFill(int fill, int dir) {
        return Math.floorMod(fill + dir, FILL_BLOCKS.length + 1);
    }

    /** The Tank tile one step on: off, fluids, fluids and XP, wrapping. */
    public static int stepTank(int tank, int dir) {
        return Math.floorMod(tank + dir, TANK_MODES);
    }

    /** The fill block's item id, or null when Fill is off. */
    public static String fillBlock(int fill) {
        return fill < 1 || fill > FILL_BLOCKS.length ? null : FILL_BLOCKS[fill - 1];
    }

    /**
     * XP into a linked Rift Tank: of {@code points}, how many the channel takes (it holds {@code stored} of {@code cap});
     * the rest goes to the player.
     */
    public static long xpToTank(long points, long stored, long cap) {
        return Math.max(0, Math.min(points, cap - Math.max(0, stored)));
    }

    /** Most ores one Ore Ping shows (the nearest). */
    public static final int PING_MAX = 256;
    /** How long the ping's outlines stay, in ticks (5 s), and the wait before the next ping (2 s). */
    public static final int PING_TICKS = 100, PING_COOLDOWN = 40;

    /** Ore Ping reach of a drill tier, in blocks (at most 48). */
    public static int pingRange(Extras x, int tier) {
        return Math.max(1, Math.min(48, x.pingRange()[tier(tier)]));
    }

    /** The {@code max} of {@code found} nearest {@code centre}, nearest first. */
    public static List<P> nearest(List<P> found, P centre, int max) {
        List<P> out = new ArrayList<>(found);
        out.sort(java.util.Comparator.comparingLong(q -> {
            long dx = q.x() - centre.x(), dy = q.y() - centre.y(), dz = q.z() - centre.z();
            return dx * dx + dy * dy + dz * dz;
        }));
        return out.size() > max ? new ArrayList<>(out.subList(0, max)) : out;
    }
}
