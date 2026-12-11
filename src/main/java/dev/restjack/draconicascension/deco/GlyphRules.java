package dev.restjack.draconicascension.deco;

import java.util.ArrayList;
import java.util.List;

/**
 * #356: the Glyph Tile's plain rules (no game classes, so unit tests run them): the runes, how they cycle, the glow
 * level and its client tint. {@link GlyphTileBlock} uses them.
 * <p>
 * #363: the rune squares (docs/plans/glyph-rune-squares.md): a tile's place in a joined square ({@link #part}) and
 * which square a tile joins ({@link #best}).
 */
public final class GlyphRules {
    private GlyphRules() {}

    /** The rune shapes, in cycle order (lang key {@code rune.draconicascension.glyph.<key>}; art in tools/make_deco_glyphs.py). */
    public static final String[] RUNE_KEYS = {"ember", "claw", "wing", "eye", "crown", "star"};

    /** The rune after {@code steps} (1 = next, -1 = back), wrapping round. */
    public static int stepRune(int rune, int steps) {
        return Math.floorMod(rune + steps, RUNE_KEYS.length);
    }

    /** The glow level and block light: the signal it gets, or 15 while someone stands on it. 0 = unlit. */
    public static int glow(int power, boolean pressed) {
        return pressed ? 15 : Math.max(0, Math.min(15, power));
    }

    /**
     * The tint of the glow overlay at a glow level (ARGB, a grey): level 1 at 40 % of the texture's brightness, rising
     * evenly to 100 % at 15. Level 0 has no overlay (the model leaves it out); it returns the level-1 grey.
     */
    public static int glowTint(int level) {
        int l = Math.max(1, Math.min(15, level));
        int g = Math.round(255 * (0.4F + 0.6F * (l - 1) / 14F));
        return 0xFF000000 | g << 16 | g << 8 | g;
    }

    /** The lang key of a rune's name. */
    public static String runeKey(int rune) {
        return "rune.draconicascension.glyph." + RUNE_KEYS[rune];
    }

    // ---------------------------------------------------------------- #363: rune squares

    /** The sizes of a joined square, largest first: a side of 5, 4, 3 or 2 tiles. */
    public static final int[] SIZES = {5, 4, 3, 2};
    /** The largest square. */
    public static final int MAX_SIZE = 5;
    /** The values of the {@code part} property: 0 = a single tile, then each size's n x n places (2 x 2 first). */
    public static final int PARTS = 1 + 4 + 9 + 16 + 25;

    /** The first part of size n (n = 2 to 5). */
    private static int first(int n) {
        int b = 1;
        for (int k = 2; k < n; k++) b += k * k;
        return b;
    }

    /** The part of the place (ox, oz) in a square of side n (ox along x, oz along z, 0 at the lowest corner); 0 for n = 1. */
    public static int part(int n, int ox, int oz) {
        if (n <= 1) return 0;
        if (n > MAX_SIZE || ox < 0 || oz < 0 || ox >= n || oz >= n) throw new IllegalArgumentException(n + " " + ox + " " + oz);
        return first(n) + oz * n + ox;
    }

    /** The side of the square a part belongs to: 1 for a single tile. */
    public static int size(int part) {
        if (part <= 0) return 1;
        int n = 2;
        while (n < MAX_SIZE && part >= first(n + 1)) n++;
        return n;
    }

    /** The place along x in its square. */
    public static int offX(int part) {
        return part <= 0 ? 0 : (part - first(size(part))) % size(part);
    }

    /** The place along z in its square. */
    public static int offZ(int part) {
        return part <= 0 ? 0 : (part - first(size(part))) / size(part);
    }

    /** A square of side n whose lowest corner is (x, z). Side 1 is a single tile. */
    public record Square(int x, int z, int n) {
        public boolean contains(int px, int pz) {
            return px >= x && pz >= z && px < x + n && pz < z + n;
        }

        /** True when this square lies wholly inside {@code o}. */
        public boolean inside(Square o) {
            return x >= o.x && z >= o.z && x + n <= o.x + o.n && z + n <= o.z + o.n;
        }

        /** The part of the tile at (px, pz) in this square. */
        public int partAt(int px, int pz) {
            return part(n, px - x, pz - z);
        }
    }

    /** The square a tile at (x, z) with this part belongs to (side 1: the tile alone). */
    public static Square squareOf(int part, int x, int z) {
        return new Square(x - offX(part), z - offZ(part), size(part));
    }

    /** What lies at a place of the floor: the part of a tile of the same block there, or -1 for anything else. */
    @FunctionalInterface
    public interface Grid {
        int part(int x, int z);
    }

    /**
     * The square a tile at (x, z) joins, or null when none fits. Squares of side 5, then 4, 3 and 2 that contain the
     * tile are tried, corners by lowest x, then lowest z; the first that fits wins. A square fits when every place in it
     * is a tile of the same block that is single, in a square lying wholly inside it, or in a smaller square (which the
     * new square cuts: its other tiles join again). So squares grow, and a bigger square wins over smaller ones. At most
     * 54 candidates of at most 25 places.
     */
    public static Square best(Grid grid, int x, int z) {
        for (int n : SIZES)
            for (int cx = x - n + 1; cx <= x; cx++)
                for (int cz = z - n + 1; cz <= z; cz++) {
                    Square c = new Square(cx, cz, n);
                    if (fits(grid, c)) return c;
                }
        return null;
    }

    static boolean fits(Grid grid, Square c) {
        for (int pz = c.z; pz < c.z + c.n; pz++)
            for (int px = c.x; px < c.x + c.n; px++) {
                int p = grid.part(px, pz);
                if (p < 0) return false;
                if (p > 0 && size(p) >= c.n && !squareOf(p, px, pz).inside(c)) return false;
            }
        return true;
    }

    /** How deep tiles freed by a cut square join again (each step only makes bigger squares; this only bounds the work). */
    static final int MAX_DEPTH = 8;

    /** A floor that changes: {@link GlyphTileBlock} writes the tiles, the tests keep a map. */
    public interface Floor extends Grid {
        /** Every tile of the square gets its place (and the square's rune, glow and pressed). */
        void form(Square sq);

        /** The tile at (x, z) becomes single (with its own glow and pressed). */
        void free(int x, int z);
    }

    /** A tile came in at (x, z) as a single tile: it joins the best square, if any. */
    public static void placed(Floor floor, int x, int z) {
        join(floor, x, z, 0);
    }

    /** A tile of the square {@code old} went: the rest turn single and join again, lowest x first, then lowest z. */
    public static void removed(Floor floor, Square old) {
        split(floor, old, 0);
    }

    private static void join(Floor floor, int x, int z, int depth) {
        Square sq = best(floor, x, z);
        if (sq == null) return;
        List<Square> cut = new ArrayList<>();
        for (int px = sq.x; px < sq.x + sq.n; px++)
            for (int pz = sq.z; pz < sq.z + sq.n; pz++) {
                int p = floor.part(px, pz);
                if (p <= 0) continue;
                Square o = squareOf(p, px, pz);
                if (!o.inside(sq) && !cut.contains(o)) cut.add(o);
            }
        floor.form(sq);
        for (Square o : cut) split(floor, o, depth + 1);
    }

    private static void split(Floor floor, Square old, int depth) {
        List<int[]> freed = new ArrayList<>();
        for (int px = old.x; px < old.x + old.n; px++)
            for (int pz = old.z; pz < old.z + old.n; pz++) {
                int p = floor.part(px, pz);
                if (p <= 0 || !squareOf(p, px, pz).equals(old)) continue;
                floor.free(px, pz);
                freed.add(new int[]{px, pz});
            }
        if (depth > MAX_DEPTH) return;
        for (int[] f : freed)
            if (floor.part(f[0], f[1]) == 0) join(floor, f[0], f[1], depth);
    }
}
