package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.deco.DecoJoin.Side;

/**
 * Energy trim joins (#295), in plain Java so tests can run them without the game. A trim sits on one face of a block
 * ({@code facing} points away from that block); each of the four sides in its plane joins one way:
 * <ul>
 * <li>{@link Kind#FLAT}: the trim next to it on that side lies on the same face (the old join), or it is the wall half
 * of an inside corner whose bend sits in that next block (its facing points back at this trim). The blockstate's side
 * property draws the plain arm.</li>
 * <li>{@link Kind#INNER}: an inside corner, floor to wall, wall to ceiling or wall to wall. The trim in front of this one
 * ({@code pos + facing}) lies on the wall at that side (its facing is the opposite of the side). This trim draws the
 * arm and a bend that climbs the wall to the top of its block, where the wall trim's arm carries on.</li>
 * <li>{@link Kind#OUTER} (#312): an outside corner, over a block edge or round a pillar. The trim on the next face of
 * the same block ({@code pos + side - facing}) faces that side. Both draw their arm to the edge; one of the two (see
 * {@link #cap}) also draws the small cap over the edge, so the line wraps round with no notch.</li>
 * </ul>
 * Only the very same block (same tier) joins. The corners are not stored: the client model looks them up while it
 * builds the chunk mesh ({@code deco.client.TrimCornerModel}), so the blockstate and old saves stay as they were.
 */
public final class TrimJoin {
    private TrimJoin() {}

    /** How one side of a trim joins. */
    public enum Kind { NONE, FLAT, INNER, OUTER }

    /** The trims around one trim. */
    @FunctionalInterface
    public interface Around {
        /** The facing of the same-tier trim at this offset from the trim, or null when there is none. */
        Side facingAt(int dx, int dy, int dz);
    }

    /** The unit step towards a side: x west to east, y down to up, z north to south. */
    public static int[] step(Side s) {
        return switch (s) {
            case DOWN -> new int[]{0, -1, 0};
            case UP -> new int[]{0, 1, 0};
            case NORTH -> new int[]{0, 0, -1};
            case SOUTH -> new int[]{0, 0, 1};
            case WEST -> new int[]{-1, 0, 0};
            case EAST -> new int[]{1, 0, 0};
        };
    }

    /** The axis of a side: 'x', 'y' or 'z'. */
    public static char axis(Side s) {
        return switch (s) {
            case DOWN, UP -> 'y';
            case NORTH, SOUTH -> 'z';
            case WEST, EAST -> 'x';
        };
    }

    /** True for the four sides that lie in the plane of a trim with this facing. */
    public static boolean inPlane(Side facing, Side side) {
        return axis(facing) != axis(side);
    }

    /** True when a trim with facing {@code other} at {@code side} draws a plain joined arm towards it (the blockstate side). */
    public static boolean flat(Side facing, Side side, Side other) {
        return inPlane(facing, side) && other != null && (other == facing || other == side.opposite());
    }

    /** How the {@code side} of a trim with this facing joins. */
    public static Kind kind(Side facing, Side side, Around around) {
        if (!inPlane(facing, side)) return Kind.NONE;
        int[] d = step(side), f = step(facing);
        if (flat(facing, side, around.facingAt(d[0], d[1], d[2]))) return Kind.FLAT;
        if (around.facingAt(f[0], f[1], f[2]) == side.opposite()) return Kind.INNER;
        if (around.facingAt(d[0] - f[0], d[1] - f[1], d[2] - f[2]) == side) return Kind.OUTER;
        return Kind.NONE;
    }

    /**
     * #312: which of the two trims of an outside corner draws the cap over the edge: the one on the top or bottom of the
     * block, and round a pillar the one facing east or west. The other trim of the corner (facing {@code side}, its
     * side {@code facing}) never does, so the caps never overlap.
     */
    public static boolean cap(Side facing, Side side) {
        return axis(facing) == 'y' || (axis(side) != 'y' && axis(facing) == 'x');
    }

    /**
     * The side of the floor model (made facing up, arms north / south / west / east) that the blockstate's rotation for
     * {@code facing} turns onto the world side {@code world}. Same rotations as make_deco_blocks.FACING_ROT.
     */
    public static Side local(Side facing, Side world) {
        for (Side l : new Side[]{Side.NORTH, Side.SOUTH, Side.WEST, Side.EAST})
            if (turn(facing, l) == world) return l;
        throw new IllegalArgumentException(world + " is not in the plane of a trim facing " + facing);
    }

    /** The blockstate rotation (x then y, in quarter turns) that turns the floor model onto {@code facing}. */
    public static int[] rotation(Side facing) {
        return switch (facing) {
            case UP -> new int[]{0, 0};
            case DOWN -> new int[]{2, 0};
            case NORTH -> new int[]{1, 0};
            case SOUTH -> new int[]{1, 2};
            case EAST -> new int[]{1, 1};
            case WEST -> new int[]{1, 3};
        };
    }

    /** Where the floor model's side {@code local} ends up for a trim with this facing (make_deco_blocks.rotate). */
    public static Side turn(Side facing, Side local) {
        int[] v = step(local).clone(), r = rotation(facing);
        for (int i = 0; i < r[0]; i++) {
            int y = v[2], z = -v[1];
            v[1] = y;
            v[2] = z;
        }
        for (int i = 0; i < r[1]; i++) {
            int x = -v[2], z = v[0];
            v[0] = x;
            v[2] = z;
        }
        for (Side s : Side.values())
            if (java.util.Arrays.equals(step(s), v)) return s;
        throw new IllegalStateException();
    }
}
