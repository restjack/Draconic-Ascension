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
 * <p>
 * #221: a quarter joined on both its sides but not across the diagonal is an inside corner ({@link #innerCorners}).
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

    /**
     * #221: one of the twelve quarter pairs: the quarter towards {@code du} and {@code dv} of both faces across
     * {@code axis} ("y": down and up, "z": north and south, "x": west and east). Named like the model files of
     * tools/make_deco_connect.py ({@code <axis>_<du>_<dv>_i}).
     */
    public record Pair(String axis, Side du, Side dv) {
        public String modelName() {
            return axis + "_" + du.key() + "_" + dv.key();
        }
    }

    /** The twelve pairs, in the order of make_deco_connect.pairs(); bit i of {@link #innerCorners} is PAIRS[i]. */
    public static final java.util.List<Pair> PAIRS = pairs();

    private static java.util.List<Pair> pairs() {
        java.util.List<Pair> out = new java.util.ArrayList<>();
        for (Side face : new Side[]{Side.DOWN, Side.NORTH, Side.WEST}) {
            Side[][] ax = axes(face);
            String axis = switch (face) {
                case DOWN -> "y";
                case NORTH -> "z";
                default -> "x";
            };
            for (Side du : ax[0])
                for (Side dv : ax[1]) out.add(new Pair(axis, du, dv));
        }
        return java.util.List.copyOf(out);
    }

    /**
     * #221: the inside corners of a block, one bit per {@link #PAIRS} entry. A quarter is an inside corner when both of
     * its sides are joined but the block across the diagonal (one step towards du, one towards dv: the same plane as
     * the face) is not the same block: the concave corner of an L. That quarter then draws the inside-corner piece
     * instead of the middle, so the trim of the two edges meets. The diagonal is not in the blockstate; the client
     * model looks it up ({@code deco.client.InnerCornerModel}).
     *
     * @param diagonal whether the very same block sits at the diagonal of du and dv
     */
    public static int innerCorners(int mask, java.util.function.BiPredicate<Side, Side> diagonal) {
        int out = 0;
        for (int i = 0; i < PAIRS.size(); i++) {
            Pair p = PAIRS.get(i);
            if (joined(mask, p.du) && joined(mask, p.dv) && !diagonal.test(p.du, p.dv)) out |= 1 << i;
        }
        return out;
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
