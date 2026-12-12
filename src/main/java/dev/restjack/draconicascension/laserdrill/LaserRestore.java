package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.List;

/**
 * #437 part 1 (437a): the Laser Drill's Restore module, the plain-Java rules (unit tested). The game side is
 * {@link LaserDrillRestore}; what the world generator first put at a spot comes from {@link SeedTerrain}.
 * <p>
 * The core rule: a block goes down only where <b>both</b> are true: the spot is empty now (plain air) and the seed says
 * it was solid when the chunk first generated. It never removes or replaces a block, never builds where the seed had air
 * or water (no raising land, no filling caves), and ores never come back (their stone does). When the seed check is not
 * sure, nothing is filled.
 * <p>
 * Hooks for the later parts (they plug in here and in {@link LaserDrillRestore}): 437b adds options to
 * {@link #fills} (flowing water) and to {@link #put} (topsoil only, plants on top); 437c the filler store
 * ({@code LaserDrillRestore.Filler}) and tiers; #438 the area job, which calls the same per-spot step.
 */
public final class LaserRestore {
    private LaserRestore() {}

    /** The feature switch (recipe only, like every switch but the Nexus): off by default. */
    public static final String FEATURE = "laserRestore";

    // ------------------------------------------------------------------ the Material setting (the wheel's Restore slice)

    /** Material: dirt and stone (grass on top where the seed had grass), or the seed's own blocks. */
    public static final int DIRT_STONE = 0, ORIGINAL = 1, MATERIALS = 2;
    /** Lang words of the materials, by number. */
    public static final String[] MATERIAL_KEYS = {"dirt_stone", "original"};

    /**
     * The Restore module's settings on the drill ({@code laser_drill_restore}). 437b adds topsoil, plants and flowing
     * water, 437c mine-and-restore, each a new field with its default, so a drill saved now reads the same.
     */
    public record Settings(int material) {
        public static final Settings DEFAULT = new Settings(DIRT_STONE);

        public Settings clamped() {
            return new Settings(LaserRestore.material(material));
        }
    }

    /** A stored or sent material, inside its range. */
    public static int material(int m) {
        return m < 0 || m >= MATERIALS ? DIRT_STONE : m;
    }

    /** The next material one way round ({@code dir} 1 or -1), wrapping. */
    public static int stepMaterial(int m, int dir) {
        return Math.floorMod(material(m) + dir, MATERIALS);
    }

    // ------------------------------------------------------------------ the core rule

    /** What a spot holds now. */
    public enum Now { AIR, FLUID, BLOCK }

    /** What the seed says was at a spot: not known (no copy, or not sure), open (air or water), or solid. */
    public enum Seed { UNKNOWN, OPEN, SOLID }

    /**
     * Does the drill fill a spot: empty now ({@link Now#AIR}: never a fluid, a block or a block entity), solid in the
     * seed (never where it had air or water; never when unknown), and not guarded (a structure, a geode shell, a claim
     * that said no).
     */
    public static boolean fills(Now now, Seed seed, boolean guarded) {
        return now == Now.AIR && seed == Seed.SOLID && !guarded;
    }

    // ------------------------------------------------------------------ what goes down

    /** How many dirt go under the top in Dirt and stone (the top itself is grass or dirt). */
    public static final int DIRT_DEPTH = 3;

    /** What one spot gets: grass, dirt, stone, the seed's own block, or the stone an ore sat in. */
    public enum Put { GRASS, DIRT, STONE, ORIGINAL, ORE_STONE }

    /**
     * What goes in one spot. {@code depth}: how far the spot is under the seed's top in its column (0 = the top block).
     * Dirt and stone: grass on top where the seed's top was grass, then dirt to {@link #DIRT_DEPTH} down, stone below.
     * Original: the seed's block, but an ore (or a raw ore block of an ore vein) becomes its stone.
     */
    public static Put put(int material, boolean seedGrass, boolean seedOre, int depth) {
        if (material(material) == ORIGINAL) return seedOre ? Put.ORE_STONE : Put.ORIGINAL;
        if (depth <= 0) return seedGrass ? Put.GRASS : Put.DIRT;
        return depth <= DIRT_DEPTH ? Put.DIRT : Put.STONE;
    }

    /**
     * The stone an ore's spot gets: deepslate for a deepslate ore, netherrack for a Nether ore, else stone. By id path,
     * so other mods' ores named the same way follow.
     */
    public static String oreStone(String oreIdPath) {
        if (oreIdPath.startsWith("deepslate_")) return "minecraft:deepslate";
        if (oreIdPath.startsWith("nether_")) return "minecraft:netherrack";
        return "minecraft:stone";
    }

    // ------------------------------------------------------------------ the seed check

    /** The seed check of an area: the seed matches the ground there, it does not, or there is too little to tell. */
    public enum Verdict { OK, MISMATCH, UNSURE }

    /** A column's ground may be this many blocks off the seed's top and still agree (snow, paths, farmland). */
    public static final int SLACK = 2;
    /** At least this many columns must agree before the seed is trusted. */
    public static final int MIN_AGREE = 12;

    /** One column: the ground now against the seed's top: -1 lower (dug, or another seed), 0 agrees, 1 higher. */
    public static int compare(int groundNow, int seedTop) {
        int d = groundNow - seedTop;
        return d > SLACK ? 1 : d < -SLACK ? -1 : 0;
    }

    /**
     * The verdict from the columns compared ({@link #compare}): {@code agree} columns whose ground is where the seed
     * says, {@code higher} columns whose ground is above it (land where the seed had none: another seed, older or modded
     * world generation). Lower columns tell nothing (they may be the holes being restored). More than one higher column
     * in five is a mismatch; fewer than {@link #MIN_AGREE} agreeing columns is not sure.
     */
    public static Verdict verdict(int agree, int higher) {
        if (higher * 4 > agree) return Verdict.MISMATCH;
        return agree >= MIN_AGREE ? Verdict.OK : Verdict.UNSURE;
    }

    // ------------------------------------------------------------------ where and how fast

    /** Above and below the aimed spot, how far a column is filled (below: the size plus this). */
    public static final int UP = 24, DOWN = 4;

    /** Blocks one tick may place: the grid's side (1 for a 1x1 drill, 9 for 9x9). */
    public static int perTick(int radius) {
        return 2 * Math.max(0, radius) + 1;
    }

    /** The lowest and highest y filled around an aimed spot at {@code y} with a grid of {@code radius}, inside the world. */
    public static int[] window(int y, int radius, int minY, int maxY) {
        return new int[]{Math.max(minY, y - Math.max(0, radius) - DOWN), Math.min(maxY, y + UP)};
    }

    /** The columns (x, z) of the square of {@code radius} around {@code (cx, cz)}, nearest first. */
    public static List<int[]> columns(int cx, int cz, int radius) {
        int r = Math.max(0, radius);
        List<int[]> out = new ArrayList<>((2 * r + 1) * (2 * r + 1));
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) out.add(new int[]{cx + dx, cz + dz});
        out.sort(java.util.Comparator.comparingInt(c -> Math.abs(c[0] - cx) + Math.abs(c[1] - cz)));
        return out;
    }

    /**
     * The column the aim is about: looking down or up at a face, the hit block's own column; looking at a side, the
     * column in front of it (the hole). Returns {x, y, z} of the spot in front of the hit face.
     */
    public static int[] centre(int hx, int hy, int hz, int faceX, int faceY, int faceZ) {
        return new int[]{hx + faceX, hy + faceY, hz + faceZ};
    }
}
