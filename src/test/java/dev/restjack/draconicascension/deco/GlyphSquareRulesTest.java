package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.deco.GlyphRules.Square;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * #363: the Glyph Tile rune squares (GlyphRules): the place of a tile in its square ({@code part}) and which square a
 * tile joins ({@link GlyphRules#placed}, {@link GlyphRules#removed}), on a small floor kept in a map (GlyphTileBlock
 * runs the same rules on the world).
 */
class GlyphSquareRulesTest {
    /** A floor of tiles: per place its tier and part. */
    private static final class Floor {
        final Map<Long, int[]> tiles = new HashMap<>();

        static long key(int x, int z) {
            return (long) x << 32 | (z & 0xFFFFFFFFL);
        }

        int[] at(int x, int z) {
            return tiles.get(key(x, z));
        }

        /** The floor of one tier as GlyphRules sees it. */
        GlyphRules.Floor floor(int tier) {
            return new GlyphRules.Floor() {
                @Override
                public int part(int x, int z) {
                    int[] t = at(x, z);
                    return t != null && t[0] == tier ? t[1] : -1;
                }

                @Override
                public void form(Square sq) {
                    for (int px = sq.x(); px < sq.x() + sq.n(); px++)
                        for (int pz = sq.z(); pz < sq.z() + sq.n(); pz++) at(px, pz)[1] = sq.partAt(px, pz);
                }

                @Override
                public void free(int x, int z) {
                    at(x, z)[1] = 0;
                }
            };
        }

        void place(int x, int z, int tier) {
            tiles.put(key(x, z), new int[]{tier, 0});
            GlyphRules.placed(floor(tier), x, z);
        }

        void remove(int x, int z) {
            int[] t = tiles.remove(key(x, z));
            if (t != null && t[1] != 0) GlyphRules.removed(floor(t[0]), GlyphRules.squareOf(t[1], x, z));
        }

        void fill(int x0, int z0, int n, int tier) {
            for (int z = z0; z < z0 + n; z++)
                for (int x = x0; x < x0 + n; x++) place(x, z, tier);
        }

        Square square(int x, int z) {
            return GlyphRules.squareOf(at(x, z)[1], x, z);
        }

        /** Every tile's square, checked to agree with the parts of all its tiles. */
        Set<Square> squares() {
            Set<Square> out = new HashSet<>();
            for (Map.Entry<Long, int[]> e : tiles.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
                Square sq = GlyphRules.squareOf(e.getValue()[1], x, z);
                for (int px = sq.x(); px < sq.x() + sq.n(); px++)
                    for (int pz = sq.z(); pz < sq.z() + sq.n(); pz++) {
                        int[] o = at(px, pz);
                        assertNotNull(o, "a square over an empty place: " + sq);
                        assertEquals(e.getValue()[0], o[0], "a square of mixed tiers: " + sq);
                        assertEquals(sq.partAt(px, pz), o[1], "a tile out of step with its square " + sq);
                    }
                out.add(sq);
            }
            return out;
        }

        long count(int n) {
            return squares().stream().filter(s -> s.n() == n).count();
        }
    }

    @Test
    void partsRoundTrip() {
        assertEquals(55, GlyphRules.PARTS);
        assertEquals(0, GlyphRules.part(1, 0, 0), "a single tile");
        assertEquals(1, GlyphRules.size(0));
        Set<Integer> seen = new HashSet<>();
        for (int n : GlyphRules.SIZES)
            for (int oz = 0; oz < n; oz++)
                for (int ox = 0; ox < n; ox++) {
                    int p = GlyphRules.part(n, ox, oz);
                    assertTrue(p > 0 && p < GlyphRules.PARTS, "part in range");
                    assertTrue(seen.add(p), "every place its own part");
                    assertEquals(n, GlyphRules.size(p));
                    assertEquals(ox, GlyphRules.offX(p));
                    assertEquals(oz, GlyphRules.offZ(p));
                    assertEquals(new Square(10 - ox, -7 - oz, n), GlyphRules.squareOf(p, 10, -7), "the square from a tile's place");
                }
        assertEquals(GlyphRules.PARTS - 1, seen.size(), "no part left over");
        assertThrows(IllegalArgumentException.class, () -> GlyphRules.part(6, 0, 0), "5 x 5 is the largest");
        assertThrows(IllegalArgumentException.class, () -> GlyphRules.part(3, 3, 0));
    }

    @Test
    void filledSquaresJoinAtEverySize() {
        for (int n = 2; n <= 5; n++) {
            Floor f = new Floor();
            f.fill(-2, 3, n, 1);
            assertEquals(Set.of(new Square(-2, 3, n)), f.squares(), n + " x " + n);
            assertEquals(GlyphRules.part(n, 1, 0), f.at(-1, 3)[1], "offsets: x along, z down");
            assertEquals(GlyphRules.part(n, 0, 1), f.at(-2, 4)[1]);
        }
        Floor one = new Floor();
        one.place(0, 0, 2);
        assertEquals(0, one.at(0, 0)[1], "a single tile stays single");
    }

    @Test
    void squaresGrowAndKeepTheirShape() {
        Floor f = new Floor();
        f.fill(0, 0, 2, 0);
        assertEquals(Set.of(new Square(0, 0, 2)), f.squares());
        for (int z = 0; z < 3; z++) f.place(2, z, 0);
        for (int x = 0; x < 2; x++) f.place(x, 2, 0);
        assertEquals(Set.of(new Square(0, 0, 3)), f.squares(), "a 2 x 2 grows into the 3 x 3 round it");
        // a 4 x 4 laid row by row ends as one 4 x 4, whatever squares formed on the way
        Floor g = new Floor();
        for (int z = 0; z < 4; z++)
            for (int x = 0; x < 4; x++) g.place(x, z, 0);
        assertEquals(Set.of(new Square(0, 0, 4)), g.squares());
    }

    @Test
    void overlapsNeverCutIntoASquare() {
        Floor f = new Floor();
        f.fill(0, 0, 2, 0);
        f.fill(2, 0, 2, 0); // next to it: its own 2 x 2 (a 2 x 2 across both would cut each)
        assertEquals(Set.of(new Square(0, 0, 2), new Square(2, 0, 2)), f.squares());
        // a 3 x 2 strip: the first 2 x 2 by lowest x, the last column stays single
        Floor s = new Floor();
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 2; z++) s.place(x, z, 0);
        assertEquals(new Square(0, 0, 2), s.square(0, 0));
        assertEquals(1, s.square(2, 0).n(), "a tile next to a 2 x 2 stays single (an equal square is never cut)");
        assertEquals(1, s.square(2, 1).n());
        // a bigger square cuts a smaller one that sticks out of it: its other tiles turn single
        Floor b = new Floor();
        b.fill(2, 2, 2, 0);
        b.fill(0, 0, 3, 0);
        assertEquals(Set.of(new Square(0, 0, 3), new Square(3, 2, 1), new Square(2, 3, 1), new Square(3, 3, 1)), b.squares());
    }

    @Test
    void mixedTiersAndHolesDoNotJoin() {
        Floor f = new Floor();
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 3; z++) f.place(x, z, x == 1 && z == 1 ? 2 : 0);
        assertEquals(0, f.count(2) + f.count(3), "a tile of another tier in the middle: nothing joins");
        Floor h = new Floor();
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 3; z++) if (x != 2 || z != 2) h.place(x, z, 0);
        assertEquals(1, h.count(2), "a hole in the corner: only a 2 x 2");
        assertEquals(0, h.count(3) + h.count(4) + h.count(5));
    }

    @Test
    void fiveByFiveIsTheLimit() {
        Floor f = new Floor();
        f.fill(0, 0, 7, 0);
        assertEquals(1, f.count(5), "a 7 x 7 floor holds one 5 x 5");
        assertEquals(new Square(0, 0, 5), f.square(2, 2));
        for (Square s : f.squares()) assertTrue(s.n() <= 5);
        // best() never looks past 5 x 5: a lone tile in a big filled floor
        GlyphRules.Grid all = (x, z) -> 0;
        assertEquals(new Square(-4, -4, 5), GlyphRules.best(all, 0, 0), "largest first, lowest x then lowest z");
    }

    @Test
    void breakingATileSplitsTheSquare() {
        Floor f = new Floor();
        f.fill(0, 0, 3, 0);
        f.remove(1, 1);
        assertEquals(8, f.count(1), "the middle gone: eight single tiles (every 2 x 2 needs it)");
        Floor c = new Floor();
        c.fill(0, 0, 3, 0);
        c.remove(0, 0);
        assertEquals(Set.of(new Square(0, 1, 2), new Square(1, 0, 1), new Square(2, 0, 1), new Square(2, 1, 1), new Square(2, 2, 1)),
                c.squares(), "a corner gone: a 2 x 2 (lowest x first) and four singles");
        c.place(0, 0, 0);
        assertEquals(Set.of(new Square(0, 0, 3)), c.squares(), "put back: one 3 x 3 again");
        Floor big = new Floor();
        big.fill(0, 0, 5, 0);
        big.remove(4, 4);
        assertEquals(new Square(0, 0, 4), big.square(0, 0), "a 5 x 5 without a corner: a 4 x 4");
    }
}
