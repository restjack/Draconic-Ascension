package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.laserdrill.LaserRestore;

import java.util.List;

/**
 * #527 redesign (owner decision, 2026-12-17): the Restore tab's two settings, plain Java (unit tested). Both need the
 * Restore module fitted and switched on; without it nothing is put back.
 * <ul>
 *   <li>{@link #putBack}: Off (the default) or As it digs: once a chunk is mined, the quarry fills it back before it
 *       moves on to the next.</li>
 *   <li>{@link #fillWith}: Like before (the land's own shape: the saved ground, else the seed copy, else level ground;
 *       caves stay open) or Dirt and stone (every gap up to the old ground made solid, grass on top).</li>
 * </ul>
 * The blocks always come from the storage (where the mined blocks go anyway): dirt and stone, whichever is fed
 * ({@link QuarryFill#order}). Before the redesign the tab had Material, Timing, Take from, Reserve, a buffer and eleven
 * item switches; {@link #legacy} maps an old save.
 */
public record QuarryRestoreSettings(int putBack, int fillWith) {
    /** Put land back. */
    public static final int PUT_OFF = 0, PUT_AS_DIGS = 1, PUTS = 2;
    public static final String[] PUT_KEYS = {"off", "as_digs"};
    /** Fill with. */
    public static final int FILL_LIKE_BEFORE = 0, FILL_DIRT_STONE = 1, FILLS = 2;
    public static final String[] FILL_KEYS = {"like_before", "dirt_stone"};

    /** A new quarry: Off, Like before. */
    public static final QuarryRestoreSettings DEFAULT = new QuarryRestoreSettings(PUT_OFF, FILL_LIKE_BEFORE);

    public QuarryRestoreSettings {
        putBack = putBack < 0 || putBack >= PUTS ? PUT_OFF : putBack;
        fillWith = fillWith < 0 || fillWith >= FILLS ? FILL_LIKE_BEFORE : fillWith;
    }

    /**
     * An old save (any from before the redesign): Restore was on whenever the module was fitted, so As it digs with the
     * module, else Off. The old fill-only choice Picked (1) was the solid fill: Dirt and stone; anything else Like before.
     */
    public static QuarryRestoreSettings legacy(int oldFill, boolean restoreFitted) {
        return new QuarryRestoreSettings(restoreFitted ? PUT_AS_DIGS : PUT_OFF, oldFill == 1 ? FILL_DIRT_STONE : FILL_LIKE_BEFORE);
    }

    /** Put land back: As it digs. */
    public boolean asItDigs() {
        return putBack == PUT_AS_DIGS;
    }

    /** Fill with: Dirt and stone (every gap up to the ground, solid). */
    public boolean solid() {
        return fillWith == FILL_DIRT_STONE;
    }

    public QuarryRestoreSettings withPutBack(int p) {
        return new QuarryRestoreSettings(p, fillWith);
    }

    public QuarryRestoreSettings withFillWith(int f) {
        return new QuarryRestoreSettings(putBack, f);
    }

    // ------------------------------------------------------------------ the estimate

    private static final String MC = "minecraft:";
    /** What the land needs back, by group: dirt (and grass), stone. */
    public static final int NEED_DIRT = 0, NEED_STONE = 1, NEEDS = 2;
    public static final String[] NEED_KEYS = {"dirt", "stone"};
    /** The items that count as dirt and as stone (cobblestone and cobbled deepslate count as stone, #527). */
    public static final List<String> DIRT_ITEMS = List.of(MC + "dirt", MC + "grass_block"),
            STONE_ITEMS = List.of(MC + "stone", MC + "cobblestone", MC + "deepslate", MC + "cobbled_deepslate");

    /**
     * The group a spot needs, from the old ground's top block ({@code topId}) and how far under it the spot is
     * ({@code depth}, 0 = the top). As {@link QuarryRestore.Shape} and the #437 rule fill it: a soil top (grass, dirt...)
     * is dirt with three dirt under it; a stone top is stone; any other top (sand, snow...) counts as dirt (what it takes
     * when its own block is not there); stone below.
     */
    public static int need(String topId, int depth) {
        boolean soil = LaserRestore.soil(topId);
        if (depth <= 0) return LaserRestore.stoneKind(topId) ? NEED_STONE : NEED_DIRT;
        return soil && depth <= LaserRestore.DIRT_DEPTH ? NEED_DIRT : NEED_STONE;
    }

    /** The groups' counts for one column: ground at {@code g}, filled from {@code bottom} up to {@code min(g, top)}. */
    public static void column(long[] out, String topId, int g, int bottom, int top) {
        int hi = Math.min(g, top);
        if (hi < bottom) return;
        // the top few by depth, the rest stone
        for (int y = hi; y >= bottom; y--) {
            int depth = g - y;
            if (depth > LaserRestore.DIRT_DEPTH) {
                out[NEED_STONE] += y - bottom + 1;
                return;
            }
            out[need(topId, depth)]++;
        }
    }

    /** The group an item id counts for in "has" (-1: none): dirt or stone. */
    public static int haveGroup(String id) {
        if (DIRT_ITEMS.contains(id)) return NEED_DIRT;
        if (STONE_ITEMS.contains(id)) return NEED_STONE;
        return -1;
    }
}
