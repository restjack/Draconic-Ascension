package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserRestore;

import java.util.List;

/**
 * #517: the Restore tab's settings for the quarry's restore pass, plain Java (unit tested). They say what the pass puts
 * back and where it takes it from; they never say when it runs, so they work the same with either {@link #timing}.
 * <ul>
 *   <li>{@link #material}: Dirt and stone, or Original (the real blocks, as the Laser Drill's #437 mode; costs more).</li>
 *   <li>{@link #switches}: a bit per {@link #SWITCHES} item group the pass may use.</li>
 *   <li>{@link #source}: what it mined only (the held items and its buffer), mined and storage, or storage only.</li>
 *   <li>{@link #reserve}: stacks of each item never taken from storage.</li>
 *   <li>{@link #timing}: chunk by chunk (each piece filled right after it is mined) or after the job (one pass at the end).</li>
 *   <li>#527 {@link #fill}: what a fill-only job (the Job page's Restore, Restore now, the Setup page's Fill) puts back:
 *       Original (the land's own shape, as #519) or Picked blocks (every gap up to the ground, with the picked items).</li>
 * </ul>
 */
public record QuarryRestoreSettings(int material, int switches, int source, int reserve, int timing, int fill) {
    /** Where the pass takes its blocks from. */
    public static final int MINED = 0, MINED_STORAGE = 1, STORAGE = 2, SOURCES = 3;
    public static final String[] SOURCE_KEYS = {"mined", "mined_storage", "storage"};
    /** When the pass runs. */
    public static final int CHUNK = 0, AFTER = 1, TIMINGS = 2;
    public static final String[] TIMING_KEYS = {"chunk", "after"};
    /** #527: what a fill-only job puts back: the land's own shape, or the picked blocks in every gap. */
    public static final int FILL_ORIGINAL = 0, FILL_PICKED = 1, FILLS = 2;
    public static final String[] FILL_KEYS = {"original", "picked"};
    /** The most stacks the reserve can keep back. */
    public static final int MAX_RESERVE = 64;

    /** One item switch: its lang key and the item ids it covers. {@link #OTHER} covers every id the rest don't. */
    public record Switch(String key, List<String> items) {}

    private static final String MC = "minecraft:";
    public static final int DIRT = 0, STONE = 1, COBBLE = 2, DEEPSLATE = 3, ANDESITE = 4, DIORITE = 5, GRANITE = 6, TUFF = 7, SAND = 8,
            GRAVEL = 9, OTHER = 10;
    public static final List<Switch> SWITCHES = List.of(
            new Switch("dirt", List.of(MC + "dirt", MC + "grass_block")),
            new Switch("stone", List.of(MC + "stone")),
            new Switch("cobblestone", List.of(MC + "cobblestone")),
            new Switch("cobbled_deepslate", List.of(MC + "cobbled_deepslate", MC + "deepslate")),
            new Switch("andesite", List.of(MC + "andesite")),
            new Switch("diorite", List.of(MC + "diorite")),
            new Switch("granite", List.of(MC + "granite")),
            new Switch("tuff", List.of(MC + "tuff")),
            new Switch("sand", List.of(MC + "sand", MC + "red_sand")),
            new Switch("gravel", List.of(MC + "gravel")),
            new Switch("other", List.of()));
    /** On at first: dirt, stone and cobblestone. */
    public static final int DEFAULT_SWITCHES = 1 << DIRT | 1 << STONE | 1 << COBBLE;
    public static final int ALL_SWITCHES = (1 << SWITCHES.size()) - 1;

    /** A new quarry: Dirt and stone, dirt, stone and cobblestone, mined and storage, no reserve, chunk by chunk. */
    public static final QuarryRestoreSettings DEFAULT = new QuarryRestoreSettings(LaserRestore.DIRT_STONE, DEFAULT_SWITCHES, MINED_STORAGE, 0, CHUNK);
    /**
     * A save from before #517 with the Restore module fitted: what the pass did then. Every item it used to take (dirt,
     * stone, cobblestone, the other stones for a stone spot, the biome's surface blocks), mined and storage, one pass
     * after the job.
     */
    public static final QuarryRestoreSettings LEGACY = new QuarryRestoreSettings(LaserRestore.DIRT_STONE, ALL_SWITCHES, MINED_STORAGE, 0, AFTER);

    public QuarryRestoreSettings {
        material = LaserRestore.material(material);
        switches &= ALL_SWITCHES;
        source = source < 0 || source >= SOURCES ? MINED_STORAGE : source;
        reserve = Math.max(0, Math.min(MAX_RESERVE, reserve));
        timing = timing < 0 || timing >= TIMINGS ? CHUNK : timing;
        fill = fill < 0 || fill >= FILLS ? FILL_ORIGINAL : fill;
    }

    /** Before #527: Original fill. */
    public QuarryRestoreSettings(int material, int switches, int source, int reserve, int timing) {
        this(material, switches, source, reserve, timing, FILL_ORIGINAL);
    }

    /** #527: a fill-only job fills every gap with the picked blocks. */
    public boolean picked() {
        return fill == FILL_PICKED;
    }

    /**
     * #527, Picked blocks: the top block of every filled column, from the picked items: grass (dirt, with dirt under it)
     * when Dirt is on, else sand, else gravel, else stone. Below it the fill puts stone (any picked stone).
     */
    public String pickedTop() {
        if (on(DIRT)) return MC + "grass_block";
        if (on(SAND)) return MC + "sand";
        if (on(GRAVEL)) return MC + "gravel";
        return MC + "stone";
    }

    public QuarryRestoreSettings withFill(int f) {
        return new QuarryRestoreSettings(material, switches, source, reserve, timing, f);
    }

    public boolean original() {
        return material == LaserRestore.ORIGINAL;
    }

    public boolean on(int sw) {
        return (switches & 1 << sw) != 0;
    }

    public QuarryRestoreSettings withMaterial(int m) {
        return new QuarryRestoreSettings(m, switches, source, reserve, timing, fill);
    }

    public QuarryRestoreSettings withSwitch(int sw, boolean on) {
        return new QuarryRestoreSettings(material, on ? switches | 1 << sw : switches & ~(1 << sw), source, reserve, timing, fill);
    }

    public QuarryRestoreSettings withSource(int s) {
        return new QuarryRestoreSettings(material, switches, s, reserve, timing, fill);
    }

    public QuarryRestoreSettings withReserve(int r) {
        return new QuarryRestoreSettings(material, switches, source, r, timing, fill);
    }

    public QuarryRestoreSettings withTiming(int t) {
        return new QuarryRestoreSettings(material, switches, source, reserve, t, fill);
    }

    /** Takes from what it mined (the held items and the buffer). */
    public boolean usesMined() {
        return source != STORAGE;
    }

    /** Takes from the storage set to Input or Both. */
    public boolean usesStorage() {
        return source != MINED;
    }

    /** The switch an item id comes under ({@link #OTHER} for every id no other switch names). */
    public static int switchOf(String id) {
        for (int i = 0; i < OTHER; i++) if (SWITCHES.get(i).items().contains(id)) return i;
        return OTHER;
    }

    /** May the pass use this item. */
    public boolean allowed(String id) {
        return on(switchOf(id));
    }

    /**
     * Does the quarry keep this mined item in its buffer for the pass: a filler item (dirt, the stones, the biome's surface
     * blocks the Laser Drill's store knows) whose switch is on. Anything else goes to Output as before.
     */
    public boolean keeps(String id) {
        int sw = switchOf(id);
        if (!on(sw)) return false;
        return sw != OTHER || LaserRestore.storable(id);
    }

    // ------------------------------------------------------------------ the estimate

    /** What a spot of the plain shape needs, by group: dirt, stone (any stone the switches allow), sand, gravel, other. */
    public static final int NEED_DIRT = 0, NEED_STONE = 1, NEED_SAND = 2, NEED_GRAVEL = 3, NEED_OTHER = 4, NEEDS = 5;
    public static final String[] NEED_KEYS = {"dirt", "stone", "sand", "gravel", "other"};

    /**
     * The group a spot needs, from the old ground's top block ({@code topId}) and how far under it the spot is
     * ({@code depth}, 0 = the top). As {@link QuarryRestore.Shape} and the #437 rule fill it: a soil top (grass, dirt...)
     * is dirt with three dirt under it; a sand or gravel top is itself; another surface top is "other"; stone below.
     */
    public static int need(String topId, int depth) {
        boolean soil = LaserRestore.soil(topId);
        if (depth <= 0) {
            if (soil) return NEED_DIRT;
            if (topId.equals(MC + "sand") || topId.equals(MC + "red_sand")) return NEED_SAND;
            if (topId.equals(MC + "gravel")) return NEED_GRAVEL;
            if (LaserRestore.stoneKind(topId)) return NEED_STONE;
            return LaserRestore.surface(topId) ? NEED_OTHER : NEED_DIRT;
        }
        return soil && depth <= LaserRestore.DIRT_DEPTH ? NEED_DIRT : NEED_STONE;
    }

    /** The groups' counts for one column: ground at {@code g}, filled from {@code bottom} up to {@code min(g, top)}. */
    public static void column(long[] out, String topId, int g, int bottom, int top) {
        int hi = Math.min(g, top);
        if (hi < bottom) return;
        // the top few by depth, the rest stone (or dirt when the shape's dirt reaches further)
        for (int y = hi; y >= bottom; y--) {
            int depth = g - y;
            if (depth > LaserRestore.DIRT_DEPTH) {
                out[NEED_STONE] += y - bottom + 1;
                return;
            }
            out[need(topId, depth)]++;
        }
    }

    /** The group an item id counts for in "have" (-1: none): dirt, the stones, sand, gravel, the other surface blocks. */
    public static int haveGroup(String id) {
        int sw = switchOf(id);
        return switch (sw) {
            case DIRT -> NEED_DIRT;
            case STONE, COBBLE, DEEPSLATE, ANDESITE, DIORITE, GRANITE, TUFF -> NEED_STONE;
            case SAND -> NEED_SAND;
            case GRAVEL -> NEED_GRAVEL;
            default -> LaserRestore.storable(id) ? NEED_OTHER : -1;
        };
    }

    /** Stacks of {@code reserve} as items for a stack of {@code maxStack}. */
    public long keepBack(int maxStack) {
        return (long) reserve * Math.max(1, maxStack);
    }
}
