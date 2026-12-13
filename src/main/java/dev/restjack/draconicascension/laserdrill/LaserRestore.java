package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * #437 part 1 (437a): the Laser Drill's Restore module, the plain-Java rules (unit tested). The game side is
 * {@link LaserDrillRestore}; what the world generator first put at a spot comes from {@link SeedTerrain}.
 * <p>
 * The core rule: a block goes down only where <b>both</b> are true: the spot is empty now (plain air) and the seed says
 * it was solid when the chunk first generated. It never removes or replaces a block, never builds where the seed had air
 * or water (no raising land, no filling caves), and ores never come back (their stone does). When the seed check is not
 * sure, nothing is filled.
 * <p>
 * 437b (part 2) adds the options: flowing water in {@link #fills}, topsoil only ({@link #inTopsoil}) and plants back
 * ({@link #plant}, {@link #sapling}); the hole highlight uses the same rules.
 * <p>
 * 437c (part 3) adds Mine ores ({@link Settings#mine}: ores in the grid are mined and their spot filled), the drill's own
 * filler store ({@link Store}), the tier table ({@link #needs}, {@link #gate}, {@link #radius}) and Original's higher
 * energy ({@link #blockCost}). #438: the area job ({@link LaserRestoreArea}, {@link Area}) runs the same step over a box.
 */
public final class LaserRestore {
    private LaserRestore() {}

    /** The feature switch (recipe only, like every switch but the Nexus): off by default. */
    public static final String FEATURE = "laserRestore";

    // ------------------------------------------------------------------ the Material setting (the strip's Material tile)

    /** Material: dirt and stone (grass on top where the seed had grass), or the seed's own blocks. */
    public static final int DIRT_STONE = 0, ORIGINAL = 1, MATERIALS = 2;
    /** Lang words of the materials, by number. */
    public static final String[] MATERIAL_KEYS = {"dirt_stone", "original"};

    /**
     * The Restore module's settings on the drill ({@code laser_drill_restore}). Each field has its default, so a drill
     * saved before a field came reads the same. 437b: {@code topsoil} (fill only the top {@code layers} of a hole),
     * {@code plants} (grass and flowers back on restored grass), {@code trees} (a sapling now and then, with plants),
     * {@code flowing} (flowing water or lava in a hole may be filled; sources never). 437c: {@code mine} (Mine ores:
     * ores in the grid are mined and their spot filled as it goes; off by default). #438: {@code area} (Area: use marks
     * two corners and the box between them is restored in the background; Chaotic and up; off by default). #479:
     * {@code keep} (Keep fill: dug dirt, stone and surface blocks go into the drill's store first; off by default).
     */
    public record Settings(int material, boolean topsoil, int layers, boolean plants, boolean trees, boolean flowing, boolean mine, boolean area,
                           boolean keep) {
        public static final Settings DEFAULT = new Settings(DIRT_STONE);

        /** Only the material; every 437b and 437c option at its default (off, 4 layers). */
        public Settings(int material) {
            this(material, false, TOPSOIL_LAYERS, false, false, false);
        }

        /** 437b's settings; Mine ores off. */
        public Settings(int material, boolean topsoil, int layers, boolean plants, boolean trees, boolean flowing) {
            this(material, topsoil, layers, plants, trees, flowing, false);
        }

        /** 437c's settings; #438's Area off. */
        public Settings(int material, boolean topsoil, int layers, boolean plants, boolean trees, boolean flowing, boolean mine) {
            this(material, topsoil, layers, plants, trees, flowing, mine, false);
        }

        /** #438's settings; #479's Keep fill off. */
        public Settings(int material, boolean topsoil, int layers, boolean plants, boolean trees, boolean flowing, boolean mine, boolean area) {
            this(material, topsoil, layers, plants, trees, flowing, mine, area, false);
        }

        public Settings clamped() {
            return new Settings(LaserRestore.material(material), topsoil, LaserRestore.layers(layers), plants, trees, flowing, mine, area, keep);
        }

        /** The settings as one number, for the strip's packet: material in bits 0-1, layers 2-5, then the switches. */
        public int pack() {
            Settings c = clamped();
            return c.material | c.layers << 2 | (c.topsoil ? 1 << 6 : 0) | (c.plants ? 1 << 7 : 0) | (c.trees ? 1 << 8 : 0) | (c.flowing ? 1 << 9 : 0)
                    | (c.mine ? 1 << 10 : 0) | (c.area ? 1 << 11 : 0) | (c.keep ? 1 << 12 : 0);
        }

        /** The settings from {@link #pack}; a plain material number (437a's packet) reads as that material. */
        public static Settings unpack(int v) {
            int layers = v >> 2 & 15;
            return new Settings(v & 3, (v & 1 << 6) != 0, layers == 0 ? TOPSOIL_LAYERS : layers, (v & 1 << 7) != 0, (v & 1 << 8) != 0,
                    (v & 1 << 9) != 0, (v & 1 << 10) != 0, (v & 1 << 11) != 0, (v & 1 << 12) != 0).clamped();
        }

        /** #438: these settings with Area set to {@code on}. */
        public Settings withArea(boolean on) {
            return new Settings(material, topsoil, layers, plants, trees, flowing, mine, on, keep);
        }

        /** #479: these settings with Keep fill set to {@code on}. */
        public Settings withKeep(boolean on) {
            return new Settings(material, topsoil, layers, plants, trees, flowing, mine, area, on);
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

    // ------------------------------------------------------------------ 437b: the strip's Restore tab

    /** The Restore options, by number (the strip shows them in {@link LaserStrip#RESTORE_ORDER}). */
    public static final int OPT_MATERIAL = 0, OPT_TOPSOIL = 1, OPT_LAYERS = 2, OPT_PLANTS = 3, OPT_TREES = 4, OPT_FLOWING = 5, OPT_MINE = 6, OPT_AREA = 7,
            OPT_KEEP = 8, OPTIONS = 9;
    /** Lang words of the tab's tiles, by number. */
    public static final String[] OPTION_KEYS = {"material", "topsoil", "layers", "plants", "trees", "flowing", "mine", "area", "keep"};

    /** The settings with one Restore tab tile stepped one way ({@code dir} 1 or -1): the material or layers round, a switch flipped. */
    public static Settings step(Settings s, int option, int dir) {
        Settings c = s.clamped();
        return switch (option) {
            case OPT_MATERIAL -> new Settings(stepMaterial(c.material(), dir), c.topsoil(), c.layers(), c.plants(), c.trees(), c.flowing(), c.mine(), c.area(), c.keep());
            case OPT_TOPSOIL -> new Settings(c.material(), !c.topsoil(), c.layers(), c.plants(), c.trees(), c.flowing(), c.mine(), c.area(), c.keep());
            case OPT_LAYERS -> new Settings(c.material(), c.topsoil(), stepLayers(c.layers(), dir), c.plants(), c.trees(), c.flowing(), c.mine(), c.area(), c.keep());
            case OPT_PLANTS -> new Settings(c.material(), c.topsoil(), c.layers(), !c.plants(), c.trees(), c.flowing(), c.mine(), c.area(), c.keep());
            case OPT_TREES -> new Settings(c.material(), c.topsoil(), c.layers(), c.plants(), !c.trees(), c.flowing(), c.mine(), c.area(), c.keep());
            case OPT_FLOWING -> new Settings(c.material(), c.topsoil(), c.layers(), c.plants(), c.trees(), !c.flowing(), c.mine(), c.area(), c.keep());
            case OPT_MINE -> new Settings(c.material(), c.topsoil(), c.layers(), c.plants(), c.trees(), c.flowing(), !c.mine(), c.area(), c.keep());
            case OPT_AREA -> c.withArea(!c.area());
            case OPT_KEEP -> c.withKeep(!c.keep());
            default -> c;
        };
    }

    /** Does a Restore tab tile do anything now: Layers only with Topsoil on, Trees only with Plants on (drawn dim otherwise). */
    public static boolean used(Settings s, int option) {
        return switch (option) {
            case OPT_LAYERS -> s.topsoil();
            case OPT_TREES -> s.plants();
            default -> true;
        };
    }

    /** Is a Restore tab tile's switch on (Material and Layers: when used). */
    public static boolean on(Settings s, int option) {
        return switch (option) {
            case OPT_TOPSOIL, OPT_LAYERS -> s.topsoil();
            case OPT_PLANTS -> s.plants();
            case OPT_TREES -> s.plants() && s.trees();
            case OPT_FLOWING -> s.flowing();
            case OPT_MINE -> s.mine();
            case OPT_AREA -> s.area();
            case OPT_KEEP -> s.keep();
            default -> true;
        };
    }

    // ------------------------------------------------------------------ 437c: the tier table

    /** Drill tiers (as {@code LaserDrillMath.TIER_NAMES}): the module fits Wyvern drills and up. */
    public static final int WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;

    /**
     * The tier a Restore tab tile needs: Wyvern for Dirt and stone, Topsoil and Mine ores; Draconic for the Original material
     * (the Material tile) and Plants (and Trees); Chaotic for Flowing water and #438's Area. The Creative drill has every one.
     */
    public static int needs(int option) {
        return switch (option) {
            case OPT_MATERIAL, OPT_PLANTS, OPT_TREES -> DRACONIC;
            case OPT_FLOWING, OPT_AREA -> CHAOTIC;
            default -> WYVERN;
        };
    }

    /** May a drill of {@code tier} (or the Creative drill) use a Restore tab tile. */
    public static boolean allowed(int tier, boolean creative, int option) {
        return creative || tier >= needs(option);
    }

    /**
     * The settings a drill of {@code tier} works with: what its tier may not use is off (Original reads as Dirt and
     * stone). What is saved on the drill is kept, so a drill fused up a tier gets its options back.
     */
    public static Settings gate(Settings s, int tier, boolean creative) {
        Settings c = s.clamped();
        return new Settings(allowed(tier, creative, OPT_MATERIAL) ? c.material() : DIRT_STONE, c.topsoil(), c.layers(),
                c.plants() && allowed(tier, creative, OPT_PLANTS), c.trees() && allowed(tier, creative, OPT_TREES),
                c.flowing() && allowed(tier, creative, OPT_FLOWING), c.mine() && allowed(tier, creative, OPT_MINE), c.area() && allowed(tier, creative, OPT_AREA),
                c.keep() && allowed(tier, creative, OPT_KEEP));
    }

    /**
     * A change from the strip ({@code next}) as a drill of {@code tier} may make it: each option its tier may not use
     * keeps the value it had ({@code now}), so a packet can't switch a locked option on.
     */
    public static Settings keepLocked(Settings now, Settings next, int tier, boolean creative) {
        Settings o = now.clamped(), n = next.clamped();
        return new Settings(allowed(tier, creative, OPT_MATERIAL) ? n.material() : o.material(), n.topsoil(), n.layers(),
                allowed(tier, creative, OPT_PLANTS) ? n.plants() : o.plants(), allowed(tier, creative, OPT_TREES) ? n.trees() : o.trees(),
                allowed(tier, creative, OPT_FLOWING) ? n.flowing() : o.flowing(), allowed(tier, creative, OPT_MINE) ? n.mine() : o.mine(),
                allowed(tier, creative, OPT_AREA) ? n.area() : o.area(), allowed(tier, creative, OPT_KEEP) ? n.keep() : o.keep());
    }

    /** A Wyvern drill restores with a small grid: at most this wide (3 = 3x3). Draconic and up use the drill's own grid. */
    public static final int WYVERN_WIDTH = 3;

    /** The grid's radius a restore uses: the drill's, capped to {@link #WYVERN_WIDTH} below Draconic (not the Creative drill). */
    public static int radius(int radius, int tier, boolean creative) {
        int r = Math.max(0, radius);
        return creative || tier >= DRACONIC ? r : Math.min(r, WYVERN_WIDTH / 2);
    }

    /** Original costs more energy than Dirt and stone: this percent of a block's restore energy (config {@code restoreOriginalPercent}). */
    public static final int ORIGINAL_PERCENT = 200, MAX_ORIGINAL_PERCENT = 1000;

    /** The energy one restored block costs: {@code each}, times {@code originalPercent} / 100 with the Original material. */
    public static long blockCost(long each, int material, int originalPercent) {
        if (material(material) != ORIGINAL || each <= 0) return Math.max(0, each);
        int pct = Math.max(100, Math.min(MAX_ORIGINAL_PERCENT, originalPercent));
        return each * pct / 100;
    }

    // ------------------------------------------------------------------ 437c: the filler store

    /**
     * The items the drill's Restore store keeps (item ids): dirt and stone of the plain kinds; #479: also grass blocks
     * and the biome surface blocks Dirt and stone puts back ({@link #surfaceWays}: sand, sandstone, terracotta, gravel,
     * snow block...; #481: the Nether's and the End's ground), so Keep fill keeps what a restore in that biome needs. Anything else the drill mines goes where
     * drops go. Written out here, as this list is made before {@link #surfaceWays}' lists; {@code LaserRestoreTest}
     * checks every surface item is in it.
     */
    public static final List<String> STORE_ITEMS = List.of("minecraft:dirt", "minecraft:cobblestone", "minecraft:stone", "minecraft:cobbled_deepslate",
            "minecraft:deepslate",
            // #479: grass and the biome surface blocks
            "minecraft:grass_block", "minecraft:coarse_dirt", "minecraft:podzol", "minecraft:mycelium", "minecraft:sand", "minecraft:red_sand",
            "minecraft:sandstone", "minecraft:red_sandstone", "minecraft:gravel", "minecraft:clay", "minecraft:mud", "minecraft:calcite",
            "minecraft:snow_block", "minecraft:terracotta", "minecraft:white_terracotta", "minecraft:orange_terracotta", "minecraft:yellow_terracotta",
            "minecraft:brown_terracotta", "minecraft:red_terracotta", "minecraft:light_gray_terracotta",
            // #481: the Nether's and the End's ground
            "minecraft:netherrack", "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:crimson_nylium", "minecraft:warped_nylium", "minecraft:basalt",
            "minecraft:blackstone", "minecraft:end_stone");
    /** How many blocks the store holds by default, all kinds together (config {@code restoreStore}), and the most the config allows. */
    public static final int STORE_CAP = 2048, MAX_STORE_CAP = 1_000_000;

    /** Does the store keep this item. */
    public static boolean storable(String id) {
        return STORE_ITEMS.contains(id);
    }

    /**
     * The drill's Restore store (#437 437c): how many of each {@link #STORE_ITEMS} item it holds, saved on the drill
     * ({@code laser_drill_restore_store}). With Keep fill on (#479), the dirt, stone and surface blocks the drill digs go
     * here first, up to the cap; filling takes from here first, then the inventory. Unknown ids and counts under 1 are dropped when read.
     */
    public record Store(Map<String, Integer> counts) {
        public static final Store EMPTY = new Store(Map.of());

        public Store {
            Map<String, Integer> m = new LinkedHashMap<>();
            for (String id : STORE_ITEMS) {
                Integer n = counts == null ? null : counts.get(id);
                if (n != null && n > 0) m.put(id, n);
            }
            counts = java.util.Collections.unmodifiableMap(m);
        }

        public int count(String id) {
            return counts.getOrDefault(id, 0);
        }

        /** Every block in the store. */
        public int total() {
            long t = 0;
            for (int n : counts.values()) t += n;
            return (int) Math.min(Integer.MAX_VALUE, t);
        }

        /** How many more it takes under {@code cap}. */
        public int room(int cap) {
            return Math.max(0, cap - total());
        }

        /** With {@code n} more of {@code id} (no cap: the caller asks {@link #room} first); unchanged for an item it doesn't keep. */
        public Store plus(String id, int n) {
            if (!storable(id) || n <= 0) return this;
            Map<String, Integer> m = new LinkedHashMap<>(counts);
            m.merge(id, n, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
            return new Store(m);
        }

        /** #479: with up to {@code n} fewer {@code id} (as many as it has). */
        public Store minus(String id, int n) {
            int have = count(id);
            if (have <= 0 || n <= 0) return this;
            Map<String, Integer> m = new LinkedHashMap<>(counts);
            m.put(id, have - Math.min(have, n));
            return new Store(m);
        }

        /** With one {@code id} less; null when there is none. */
        public Store minusOne(String id) {
            int n = count(id);
            if (n <= 0) return null;
            Map<String, Integer> m = new LinkedHashMap<>(counts);
            m.put(id, n - 1);
            return new Store(m);
        }
    }

    // ------------------------------------------------------------------ the core rule

    /** What a spot holds now: air, flowing water or lava (437b; not a source), any other fluid, or a block. */
    public enum Now { AIR, FLUID, BLOCK, FLOWING }

    /** What the seed says was at a spot: not known (no copy, or not sure), open (air or water), or solid. */
    public enum Seed { UNKNOWN, OPEN, SOLID }

    /**
     * Does the drill fill a spot: empty now ({@link Now#AIR}: never a fluid, a block or a block entity), solid in the
     * seed (never where it had air or water; never when unknown), and not guarded (a structure, a geode shell, a claim
     * that said no).
     */
    public static boolean fills(Now now, Seed seed, boolean guarded) {
        return fills(now, seed, guarded, false);
    }

    /** 437b: as above; with {@code flowing} on, a spot of flowing water or lava counts as empty (a source never does). */
    public static boolean fills(Now now, Seed seed, boolean guarded, boolean flowing) {
        return (now == Now.AIR || flowing && now == Now.FLOWING) && seed == Seed.SOLID && !guarded;
    }

    // ------------------------------------------------------------------ 437b: topsoil only

    /** Topsoil only: how many layers a hole gets by default, and the most. */
    public static final int TOPSOIL_LAYERS = 4, MAX_LAYERS = 8;

    /** A stored or sent layer count, inside 1 to {@link #MAX_LAYERS} (else the default). */
    public static int layers(int n) {
        return n < 1 || n > MAX_LAYERS ? TOPSOIL_LAYERS : n;
    }

    /** The next layer count one way round ({@code dir} 1 or -1), wrapping inside 1 to {@link #MAX_LAYERS}. */
    public static int stepLayers(int n, int dir) {
        return Math.floorMod(layers(n) - 1 + dir, MAX_LAYERS) + 1;
    }

    /**
     * Topsoil only: is a spot {@code depth} under the seed's top of its column (0 = the top block) inside the top
     * {@code layers}? With topsoil off every depth is.
     */
    public static boolean inTopsoil(boolean topsoil, int layers, int depth) {
        return !topsoil || depth < layers(layers);
    }

    // ------------------------------------------------------------------ #472: superflat worlds

    /**
     * #472: the flat world's layer at height {@code y}: layer 0 is at {@code minY}, the next one over it, and so on;
     * {@code air} under the bottom layer, over the top one, and for a missing (null) layer.
     */
    public static <T> T flatLayer(List<T> layers, int minY, int y, T air) {
        long i = (long) y - minY;
        if (i < 0 || i >= layers.size()) return air;
        T t = layers.get((int) i);
        return t == null ? air : t;
    }

    /** #472: the height of the highest layer {@code solid} says yes to; {@link Integer#MIN_VALUE} for none. */
    public static <T> int flatTop(List<T> layers, int minY, java.util.function.Predicate<T> solid) {
        for (int i = layers.size() - 1; i >= 0; i--) {
            T t = layers.get(i);
            if (t != null && solid.test(t)) return minY + i;
        }
        return Integer.MIN_VALUE;
    }

    /**
     * #472: can Restore fill anything from these layers: at least one layer {@code fillable} says yes to (solid and not
     * bedrock). The void preset (only air) and an all-bedrock list can't, so they keep the "can't be read" message.
     */
    public static <T> boolean flatFillable(List<T> layers, java.util.function.Predicate<T> fillable) {
        for (T t : layers) if (t != null && fillable.test(t)) return true;
        return false;
    }

    // ------------------------------------------------------------------ what goes down

    /** How many dirt go under the top in Dirt and stone (the top itself is grass or dirt). */
    public static final int DIRT_DEPTH = 3;

    /**
     * What one spot gets: grass, dirt, stone, the seed's own block, the stone an ore sat in, or (#477) the seed's own
     * surface block in Dirt and stone ({@link #surfaceWays}: sand, red sand, terracotta, snow...).
     */
    public enum Put { GRASS, DIRT, STONE, ORIGINAL, ORE_STONE, SURFACE }

    /**
     * What goes in one spot. {@code depth}: how far the spot is under the seed's top in its column (0 = the top block).
     * Dirt and stone: grass on top where the seed's top was grass, then dirt to {@link #DIRT_DEPTH} down, stone below.
     * Original: the seed's block, but an ore (or a raw ore block of an ore vein) becomes its stone.
     */
    public static Put put(int material, boolean seedGrass, boolean seedOre, int depth) {
        return put(material, seedGrass, false, seedOre, depth);
    }

    /**
     * #477: as above, but in Dirt and stone a spot whose seed block is a biome surface block ({@code seedSurface}: one
     * {@link #surfaceWays} knows) gets that block, at any depth: sand and sandstone in a desert, red sand and terracotta
     * in badlands, snow on snowy slopes, mycelium, podzol, gravel... Original is unchanged.
     */
    public static Put put(int material, boolean seedGrass, boolean seedSurface, boolean seedOre, int depth) {
        return put(material, seedGrass, seedSurface, false, seedOre, depth);
    }

    /**
     * #481: as above, and in Dirt and stone a spot of bare stone ({@code bareStone}: {@link #bareStone}, the seed's
     * stone, andesite, tuff... under a top that is not soil, as on a mountain peak) gets stone at any depth, not grass
     * and dirt. Original is unchanged.
     */
    public static Put put(int material, boolean seedGrass, boolean seedSurface, boolean bareStone, boolean seedOre, int depth) {
        if (material(material) == ORIGINAL) return seedOre ? Put.ORE_STONE : Put.ORIGINAL;
        if (seedSurface && !seedOre) return Put.SURFACE;
        if (bareStone && !seedOre) return Put.STONE;
        if (depth <= 0) return seedGrass ? Put.GRASS : Put.DIRT;
        return depth <= DIRT_DEPTH ? Put.DIRT : Put.STONE;
    }

    /** #481: the plain stones Dirt and stone puts back as stone (the stone family). */
    private static final List<String> STONE_KIND = List.of("stone", "andesite", "diorite", "granite", "tuff", "deepslate");
    /** #481: tops that have dirt under them in Dirt and stone (grass and the soils). */
    private static final List<String> SOIL = List.of("grass_block", "dirt", "coarse_dirt", "podzol", "mycelium", "rooted_dirt", "mud");

    /** #481: is the seed's block one of the plain stones (stone, andesite, diorite, granite, tuff, deepslate). */
    public static boolean stoneKind(String seedId) {
        return seedId.startsWith(MC) && STONE_KIND.contains(seedId.substring(MC.length()));
    }

    /** #481: is the seed's top block a soil (grass, dirt, podzol...): only under one does stone become dirt. */
    public static boolean soil(String topId) {
        return topId.startsWith(MC) && SOIL.contains(topId.substring(MC.length()));
    }

    /**
     * #481: is a spot bare stone: the seed has one of the plain stones there and its column's top ({@code topId}) is
     * not soil (a stony peak, stone under gravel or snow, the Nether). Under grass or dirt the old rule stays.
     */
    public static boolean bareStone(String seedId, String topId) {
        return stoneKind(seedId) && !soil(topId);
    }

    /** #481: a seed block never put back, in any material: bedrock (the Nether's roof, the world's floor). */
    public static boolean neverBack(String seedId) {
        return seedId.equals("minecraft:bedrock");
    }

    // ------------------------------------------------------------------ #481: worlds with a roof (the Nether)

    /** #481: how far up {@link #depthUnder} looks: past it a spot counts as deep (more than Topsoil's and the dirt's layers). */
    public static final int DEPTH_CAP = 16;

    /**
     * #481: in a world with a roof, how far a solid spot at {@code y} is under the top of its own solid run (0 = it is
     * the top: open over it), looking up at most {@code cap} blocks ({@code solid} says what the seed had at a height).
     * The column's top there is the roof, so the dirt depth and Topsoil count from the floor's own top instead.
     */
    public static int depthUnder(java.util.function.IntPredicate solid, int y, int cap) {
        int d = 0;
        while (d < cap && solid.test(y + d + 1)) d++;
        return d;
    }

    /**
     * #481: the ground's top in a column of a world with a roof: from {@code maxY} down, past the open sky over the roof,
     * the roof's solid run and the open space under it, the first solid block (the floor, a ledge); the seed check
     * compares this, not the roof. {@link Integer#MIN_VALUE} when the column has no open space under its roof.
     */
    public static int ceilingTop(java.util.function.IntPredicate solid, int maxY, int minY) {
        int y = maxY;
        while (y >= minY && !solid.test(y)) y--;
        while (y >= minY && solid.test(y)) y--;
        if (y < minY) return Integer.MIN_VALUE;
        while (y >= minY && !solid.test(y)) y--;
        return y < minY ? Integer.MIN_VALUE : y;
    }

    // ------------------------------------------------------------------ #477: the biome's surface in Dirt and stone

    /** One way to fill a surface spot: this item (id) puts down this block (id). */
    public record Way(String item, String block) {}

    private static final String MC = "minecraft:";
    /** The colours of terracotta the badlands bands use. */
    private static final List<String> BAND_COLOURS = List.of("white", "orange", "yellow", "brown", "red", "light_gray");
    /** Surface blocks that are only made from their own item. */
    private static final List<String> OWN_ONLY = List.of("sand", "red_sand", "sandstone", "red_sandstone", "terracotta", "gravel", "snow_block",
            "clay", "mud", "calcite");
    /** Surface blocks dirt also makes (as grass is made from dirt). */
    private static final List<String> FROM_DIRT = List.of("mycelium", "podzol", "coarse_dirt");
    /** #481: the Nether's and the End's ground, only from its own item. */
    private static final List<String> OWN_ONLY_DEEP = List.of("netherrack", "soul_sand", "soul_soil", "basalt", "blackstone", "end_stone");
    /** #481: nylium, from its own item or netherrack (as grass is made from dirt). */
    private static final List<String> FROM_NETHERRACK = List.of("crimson_nylium", "warped_nylium");
    /** #481: Nether blocks that come back as netherrack (light and heat are not cheap filler). */
    private static final List<String> AS_NETHERRACK = List.of("glowstone", "magma_block");
    /** #481: ice on frozen peaks comes back as a snow block (no ice is made). */
    private static final List<String> AS_SNOW = List.of("ice", "packed_ice", "blue_ice");

    /**
     * #477: the cheap biome surface blocks Dirt and stone puts back where the seed had them, and the ways to make each,
     * best first (empty: not one of them; the old dirt and stone rule then). Sand, red sand, sandstone, red sandstone,
     * terracotta, gravel, a snow block, clay, mud and calcite from their own item; a band of coloured terracotta from its
     * own colour, else plain terracotta; mycelium, podzol and coarse dirt from their own item, else dirt (as grass is
     * made from dirt); powder snow becomes a snow block (no trap). Nothing rare (no ice, no ores); with no item for any
     * way the spot is "missing" as before.
     * <p>
     * #481: the Nether and the End: netherrack, soul sand, soul soil, basalt, blackstone and end stone from their own
     * item; crimson and warped nylium from their own item, else netherrack (as grass from dirt); glowstone and magma as
     * netherrack. Ice, packed ice and blue ice (frozen peaks) as a snow block.
     */
    public static List<Way> surfaceWays(String seedId) {
        if (!seedId.startsWith(MC)) return List.of();
        String b = seedId.substring(MC.length());
        if (OWN_ONLY.contains(b) || OWN_ONLY_DEEP.contains(b)) return List.of(new Way(seedId, seedId));
        if (FROM_NETHERRACK.contains(b)) return List.of(new Way(seedId, seedId), new Way(MC + "netherrack", seedId));
        if (AS_NETHERRACK.contains(b)) return List.of(new Way(MC + "netherrack", MC + "netherrack"));
        if (AS_SNOW.contains(b)) return List.of(new Way(MC + "snow_block", MC + "snow_block"));
        if (b.equals("powder_snow")) return List.of(new Way(MC + "snow_block", MC + "snow_block"));
        if (FROM_DIRT.contains(b)) return List.of(new Way(seedId, seedId), new Way(MC + "dirt", seedId));
        if (b.endsWith("_terracotta") && BAND_COLOURS.contains(b.substring(0, b.length() - "_terracotta".length())))
            return List.of(new Way(seedId, seedId), new Way(MC + "terracotta", MC + "terracotta"));
        return List.of();
    }

    /** Is the seed's block one {@link #surfaceWays} puts back. */
    public static boolean surface(String seedId) {
        return !surfaceWays(seedId).isEmpty();
    }

    /**
     * #477: does a restored grass top get a snow layer on it (energy only, no item, like short grass): Dirt and stone,
     * a grass top, in a biome cold enough to snow there; plants are left out there (the snow is the cover).
     */
    public static boolean snowCap(int material, boolean grassTop, boolean coldEnough) {
        return material(material) == DIRT_STONE && grassTop && coldEnough;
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

    // ------------------------------------------------------------------ 437b: plants back

    /** What a restored grass top gets on it: nothing, short grass, a flower of its biome, or a sapling. */
    public enum Plant { NONE, GRASS, FLOWER, TREE }

    /** In 100: how many restored grass tops get a flower, and (with them) short grass. */
    public static final int FLOWER_IN_100 = 6, GRASS_IN_100 = 40;
    /** Saplings only on columns on this grid (x and z multiples of it), and then one in {@link #TREE_ONE_IN}. */
    public static final int TREE_GRID = 6, TREE_ONE_IN = 2;

    /** A fixed number from a column, so sweeping the same ground again picks the same plant. */
    public static int hash(int x, int z) {
        long h = x * 3129871L ^ z * 116129781L;
        h = h * h * 42317861L + h * 11L;
        return (int) (h >>> 16 & 0x7FFFFFFF);
    }

    /**
     * What goes on a restored grass top at column (x, z): with plants on, a sapling on a few spaced columns when
     * {@code trees} is on and the biome grows trees, else short grass or a flower now and then (the same each time).
     */
    public static Plant plant(boolean plants, boolean trees, boolean treeBiome, int x, int z) {
        if (!plants) return Plant.NONE;
        int h = hash(x, z);
        if (trees && treeBiome && Math.floorMod(x, TREE_GRID) == 0 && Math.floorMod(z, TREE_GRID) == 0 && h % TREE_ONE_IN == 0) return Plant.TREE;
        int r = (h >>> 4) % 100;
        if (r < FLOWER_IN_100) return Plant.FLOWER;
        return r < FLOWER_IN_100 + GRASS_IN_100 ? Plant.GRASS : Plant.NONE;
    }

    /**
     * The sapling of a biome, by its id's path (so other mods' biomes named the same way follow): spruce in taiga,
     * snowy and grove biomes, jungle, acacia in savanna, birch, cherry, a mangrove propagule; oak in forests, plains,
     * meadows, windswept hills and river banks. Null where the biome grows no tree from one sapling (deserts, oceans,
     * dark forests and pale gardens, whose trees need four).
     */
    public static String sapling(String biomePath) {
        String b = biomePath;
        if (b.contains("dark_forest") || b.contains("pale_garden") || b.contains("desert") || b.contains("badlands") || b.contains("ocean")
                || b.contains("beach") || b.contains("mushroom") || b.contains("peaks") || b.contains("swamp") && !b.contains("mangrove")) return null;
        if (b.contains("mangrove")) return "minecraft:mangrove_propagule";
        if (b.contains("cherry")) return "minecraft:cherry_sapling";
        if (b.contains("jungle") || b.contains("bamboo")) return "minecraft:jungle_sapling";
        if (b.contains("savanna")) return "minecraft:acacia_sapling";
        if (b.contains("birch")) return "minecraft:birch_sapling";
        if (b.contains("taiga") || b.contains("snowy") || b.contains("grove")) return "minecraft:spruce_sapling";
        if (b.contains("forest") || b.contains("plains") || b.contains("meadow") || b.contains("windswept") || b.contains("river")) return "minecraft:oak_sapling";
        return null;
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

    // ------------------------------------------------------------------ #438: area restore

    /**
     * #438 area restore, the limits: the widest box side in columns ({@code areaMaxSide}), columns and blocks one tick
     * may work on ({@code areaColumnsPerTick}, {@code areaBlocksPerTick}) and the most blocks one job's Undo keeps
     * ({@code areaUndoBlocks}; past it the job goes on, but the rest can't be undone). Defaults, then the most the
     * config allows.
     */
    public static final int AREA_SIDE = 64, MAX_AREA_SIDE = 256, AREA_COLUMNS = 16, MAX_AREA_COLUMNS = 1024, AREA_BLOCKS = 64, MAX_AREA_BLOCKS = 4096,
            AREA_UNDO = 65_536, MAX_AREA_UNDO = 1_000_000;
    /** Ticks between two tries while a job is stopped (no blocks, no energy, chunks not loaded), and between two saves of its progress. */
    public static final int AREA_RETRY = 20, AREA_SAVE = 20;
    /** Undo takes an area job back this many times faster than it was filled (blocks a tick). */
    public static final int AREA_TAKE_BACK = 4;
    /** A live job that has not ticked for this long (its drill put away) lets another drill of the player run its own. */
    public static final int AREA_STALE = 40;

    /** #438: the area limits in force (the config's, or a GameTest's own). */
    public record Limits(int maxSide, int columns, int blocks, int undo) {
        public static final Limits DEFAULT = new Limits(AREA_SIDE, AREA_COLUMNS, AREA_BLOCKS, AREA_UNDO);

        public Limits clamped() {
            return new Limits(Math.max(1, Math.min(MAX_AREA_SIDE, maxSide)), Math.max(1, Math.min(MAX_AREA_COLUMNS, columns)),
                    Math.max(1, Math.min(MAX_AREA_BLOCKS, blocks)), Math.max(0, Math.min(MAX_AREA_UNDO, undo)));
        }
    }

    /** What an area job is doing now (saved by number; shown on the drill's tooltip and the strip). */
    public enum AreaStatus { RUNNING, WAIT_SEED, NO_ITEMS, NO_POWER, WAIT_CHUNKS, OTHER_DIMENSION, MODULE_OFF }

    /** Lang words of {@link AreaStatus}, by number. */
    public static final String[] AREA_STATUS_KEYS = {"running", "wait_seed", "no_items", "no_power", "wait_chunks", "other_dimension", "module_off"};

    /** A block corner of an area. */
    public record Corner(int x, int y, int z) {}

    /**
     * #438: an area restore on the drill ({@code laser_drill_restore_area}): the first corner {@code a}, and once the
     * second {@code b} is marked the job that runs: {@code id}, columns {@code done}, the chunks still {@code todo}
     * (block x, z of chunk keys from {@link #chunkKey}; the first is being worked on, from its column {@code col}),
     * blocks {@code placed}, spots {@code skipped} (guarded, not matching the seed, protected), its {@link AreaStatus}
     * and the item it ran out of ({@code missing}, an item id or "").
     */
    public record Area(String dim, Corner a, Corner b, long id, int done, List<Long> todo, int col, int placed, int skipped, int status, String missing) {
        public Area {
            todo = todo == null ? List.of() : List.copyOf(todo);
            missing = missing == null ? "" : missing;
            status = status < 0 || status >= AreaStatus.values().length ? 0 : status;
        }

        /** Only the first corner marked. */
        public static Area marked(String dim, Corner a) {
            return new Area(dim, a, null, 0, 0, List.of(), 0, 0, 0, 0, "");
        }

        /** The job between {@code a} and {@code b}, from its start: every chunk of the box to do. */
        public static Area start(String dim, Corner a, Corner b, long id) {
            Area box = new Area(dim, a, b, id, 0, List.of(), 0, 0, 0, 0, "");
            return new Area(dim, a, b, id, 0, chunks(box.minX(), box.minZ(), box.maxX(), box.maxZ()), 0, 0, 0, 0, "");
        }

        /** The second corner is marked: the job runs (until it is done or cancelled). */
        public boolean running() {
            return b != null;
        }

        public int minX() {
            return b == null ? a.x() : Math.min(a.x(), b.x());
        }

        public int maxX() {
            return b == null ? a.x() : Math.max(a.x(), b.x());
        }

        public int minY() {
            return b == null ? a.y() : Math.min(a.y(), b.y());
        }

        public int maxY() {
            return b == null ? a.y() : Math.max(a.y(), b.y());
        }

        public int minZ() {
            return b == null ? a.z() : Math.min(a.z(), b.z());
        }

        public int maxZ() {
            return b == null ? a.z() : Math.max(a.z(), b.z());
        }

        /** Columns of the whole box. */
        public int total() {
            return (maxX() - minX() + 1) * (maxZ() - minZ() + 1);
        }

        public AreaStatus state() {
            return AreaStatus.values()[status];
        }

        /** How far it is, 0 to 100 (100 only when every column is done). */
        public int percent() {
            return LaserRestore.percent(done, total());
        }

        /** With another status (and the item it ran out of, for {@link AreaStatus#NO_ITEMS}). */
        public Area with(AreaStatus st, String missingItem) {
            return new Area(dim, a, b, id, done, todo, col, placed, skipped, st.ordinal(), st == AreaStatus.NO_ITEMS ? missingItem : "");
        }

        /** With {@code n} more blocks placed. */
        public Area plus(int n) {
            return n == 0 ? this : new Area(dim, a, b, id, done, todo, col, placed + n, skipped, status, missing);
        }

        /**
         * The first chunk's columns from {@link #col} worked through: {@code n} more columns done, {@code skip} more
         * spots skipped; past the chunk's last column the next chunk is first.
         */
        public Area advance(int n, int skip) {
            long k = todo.getFirst();
            int c = col + n;
            List<Long> left = todo;
            if (c >= chunkColumns(k, this)) {
                left = todo.subList(1, todo.size());
                c = 0;
            }
            return new Area(dim, a, b, id, done + n, left, c, placed, skipped + skip, AreaStatus.RUNNING.ordinal(), "");
        }

        /**
         * The first chunk goes to the back of the list (not loaded now: the others first); its columns start over, so
         * the ones already done there are taken off {@link #done} (they are looked at again; nothing is placed twice).
         */
        public Area rotate() {
            if (todo.size() < 2) return col == 0 ? this : new Area(dim, a, b, id, done - col, todo, 0, placed, skipped, status, missing);
            List<Long> l = new ArrayList<>(todo.subList(1, todo.size()));
            l.add(todo.getFirst());
            return new Area(dim, a, b, id, done - col, l, 0, placed, skipped, status, missing);
        }

        /** Every column done. */
        public boolean finished() {
            return running() && todo.isEmpty();
        }
    }

    /** The widest side of the box between two corners, in columns (x or z). */
    public static int side(Corner a, Corner b) {
        return Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z())) + 1;
    }

    /** May a box between {@code a} and {@code b} be restored: neither side wider than {@code maxSide}. */
    public static boolean fits(Corner a, Corner b, int maxSide) {
        return side(a, b) <= Math.max(1, maxSide);
    }

    /** A chunk's key (as the game packs a chunk position): x in the low 32 bits, z in the high. */
    public static long chunkKey(int cx, int cz) {
        return (long) cz << 32 | cx & 0xFFFFFFFFL;
    }

    public static int chunkX(long key) {
        return (int) key;
    }

    public static int chunkZ(long key) {
        return (int) (key >>> 32);
    }

    /** The chunks a box of block columns touches, row by row (z, then x): the order a job works in. */
    public static List<Long> chunks(int minX, int minZ, int maxX, int maxZ) {
        List<Long> out = new ArrayList<>();
        for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++)
            for (int cx = minX >> 4; cx <= maxX >> 4; cx++) out.add(chunkKey(cx, cz));
        return out;
    }

    /** Columns of chunk {@code key} inside the box. */
    public static int chunkColumns(long key, Area box) {
        int[] r = range(key, box);
        return Math.max(0, r[2] - r[0] + 1) * Math.max(0, r[3] - r[1] + 1);
    }

    /** The box's columns in chunk {@code key}: {minX, minZ, maxX, maxZ}. */
    private static int[] range(long key, Area box) {
        int x0 = chunkX(key) << 4, z0 = chunkZ(key) << 4;
        return new int[]{Math.max(box.minX(), x0), Math.max(box.minZ(), z0), Math.min(box.maxX(), x0 + 15), Math.min(box.maxZ(), z0 + 15)};
    }

    /** Column {@code from} to {@code from + n - 1} of chunk {@code key} inside the box (x, z; row by row), fewer at the chunk's end. */
    public static List<int[]> chunkColumns(long key, Area box, int from, int n) {
        int[] r = range(key, box);
        int w = r[2] - r[0] + 1, total = chunkColumns(key, box);
        List<int[]> out = new ArrayList<>(Math.max(0, Math.min(n, total - from)));
        for (int i = Math.max(0, from); i < total && i < from + n; i++) out.add(new int[]{r[0] + i % w, r[1] + i / w});
        return out;
    }

    /** {@code done} of {@code total} in percent, rounded down (so 100 only when all is done; 0 of 0 is 100). */
    public static int percent(long done, long total) {
        if (total <= 0 || done >= total) return 100;
        return (int) Math.max(0, done * 100 / total);
    }
}
