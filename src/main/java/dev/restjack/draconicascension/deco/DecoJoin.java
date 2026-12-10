package dev.restjack.draconicascension.deco;

/**
 * Decorative blocks that connect (#71): the rules, in plain Java so tests can run them without the game. The same rule
 * builds the models in tools/make_deco_connect.py; DecoJoinFilesTest checks every blockstate against this class.
 * <p>
 * A joining block (Rift lamp, Rift rune stone, polished stone) has one boolean per side: true when the very same block
 * (same tier) sits there. Each face is cut in four quarters. A quarter looks at the two sides of its face that it
 * touches: neither joined is a corner, one joined an edge ({@link Piece#U} or {@link Piece#V}, by the texture axis),
 * both joined the middle. So a group of any size reads as one piece: corners at its corners, edges along its edges.
 * <p>
 * Crystal lanterns join straight up and down into a pillar ({@link #stack}).
 */
public final class DecoJoin {
    private DecoJoin() {}

    /** The six sides, named like the blockstate properties. */
    public enum Side {
        DOWN, UP, NORTH, SOUTH, WEST, EAST;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public Side opposite() {
            return values()[ordinal() ^ 1];
        }

        /** The bit of this side in a mask. */
        public int bit() {
            return 1 << ordinal();
        }
    }

    /** What one face quarter shows. */
    public enum Piece {
        /** The block's old look (all its faces single). */
        OLD,
        /** A corner of a group. Same as {@link #OLD} for blocks with a frame of their own (lamp, polished stone). */
        CORNER,
        /** An edge piece: joined along the texture's u (left / right on a wall). */
        U,
        /** An edge piece: joined along the texture's v (up / down on a wall). */
        V,
        /** The middle of a group: joined on both sides. */
        MIDDLE
    }

    /**
     * The two texture axes of a face, as vanilla maps a full face: {u-, u+} and {v-, v+}. Floors and ceilings: u runs
     * west to east, v north to south; north and south faces: u along x, v up and down; west and east faces: u along z.
     */
    public static Side[][] axes(Side face) {
        return switch (face) {
            case DOWN, UP -> new Side[][]{{Side.WEST, Side.EAST}, {Side.NORTH, Side.SOUTH}};
            case NORTH, SOUTH -> new Side[][]{{Side.WEST, Side.EAST}, {Side.DOWN, Side.UP}};
            case WEST, EAST -> new Side[][]{{Side.NORTH, Side.SOUTH}, {Side.DOWN, Side.UP}};
        };
    }

    public static boolean joined(int mask, Side side) {
        return (mask & side.bit()) != 0;
    }

    /**
     * The piece of the quarter of {@code face} towards {@code du} (a u side of that face) and {@code dv} (a v side).
     * {@code mask}: the joined sides. With {@code ownFrame} false (rune stone) a face with no joined side keeps the old
     * look, and a face in a group gets the group's frame in its free corners.
     */
    public static Piece piece(int mask, Side face, Side du, Side dv, boolean ownFrame) {
        Side[][] ax = axes(face);
        if ((du != ax[0][0] && du != ax[0][1]) || (dv != ax[1][0] && dv != ax[1][1]))
            throw new IllegalArgumentException(du + ", " + dv + " are not the u and v sides of " + face);
        boolean ju = joined(mask, du), jv = joined(mask, dv);
        if (ju && jv) return Piece.MIDDLE;
        if (ju) return Piece.U;
        if (jv) return Piece.V;
        if (ownFrame) return Piece.CORNER;
        return joined(mask, du.opposite()) || joined(mask, dv.opposite()) ? Piece.CORNER : Piece.OLD;
    }

    /** A crystal lantern in a pillar: single (the old look), the bottom, a middle or the top one. */
    public enum Stack { SINGLE, BOTTOM, MIDDLE, TOP }

    /** Which pillar piece a standing lantern is, by whether the same lantern stands below / above it. */
    public static Stack stack(boolean below, boolean above) {
        if (below && above) return Stack.MIDDLE;
        if (above) return Stack.BOTTOM;
        if (below) return Stack.TOP;
        return Stack.SINGLE;
    }
}
