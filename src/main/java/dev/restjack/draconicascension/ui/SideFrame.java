package dev.restjack.draconicascension.ui;

/**
 * Sides picker (#87): a block's six sides, named two ways. World sides are {@code Direction.get3DDataValue()} numbers
 * (0 down, 1 up, 2 north, 3 south, 4 west, 5 east), as most blocks save them. Relative sides are named as seen standing
 * in front of the block: Front, Back, Left, Right, Top, Bottom. The picker's drawing always shows relative sides (Front,
 * Right and Top in view); {@code facing} says which world side is the Front.
 * <p>
 * Moved here from the Rift Vault's {@code VaultSides} (run 2f), which still saves its sides in relative order.
 * Plain Java (no Minecraft classes).
 */
public final class SideFrame {
    private SideFrame() {}

    public static final int FRONT = 0, BACK = 1, LEFT = 2, RIGHT = 3, TOP = 4, BOTTOM = 5, COUNT = 6;
    /** Relative side names (lang key parts). */
    public static final String[] NAMES = {"front", "back", "left", "right", "top", "bottom"};
    /** World side numbers, as {@code Direction.get3DDataValue()} (also {@code Direction.ordinal()}). */
    public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;
    public static final String[] WORLD_NAMES = {"down", "up", "north", "south", "west", "east"};
    /** World sides in the order a list shows them: Up, Down, then the compass. */
    public static final int[] WORLD_LIST = {UP, DOWN, NORTH, SOUTH, WEST, EAST};

    /** A horizontal facing (2-5), or north for anything else. */
    public static int facing(int f) {
        return f >= NORTH && f <= EAST ? f : NORTH;
    }

    public static int opposite(int d) {
        return switch (d) {
            case DOWN -> UP;
            case UP -> DOWN;
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case WEST -> EAST;
            default -> WEST;
        };
    }

    /** Clockwise seen from above: north, east, south, west. */
    public static int clockwise(int d) {
        return switch (d) {
            case NORTH -> EAST;
            case EAST -> SOUTH;
            case SOUTH -> WEST;
            default -> NORTH;
        };
    }

    public static int counterClockwise(int d) {
        return opposite(clockwise(d));
    }

    /**
     * The world side of relative side {@code rel} for a block whose Front faces {@code facing}. Left and right are the
     * viewer's, standing in front: a block facing north has its left side to the east.
     */
    public static int world(int rel, int facing) {
        int f = facing(facing);
        return switch (rel) {
            case FRONT -> f;
            case BACK -> opposite(f);
            case LEFT -> clockwise(f);
            case RIGHT -> counterClockwise(f);
            case TOP -> UP;
            default -> DOWN;
        };
    }

    /** The relative side of world side {@code world} (0-5) for a block facing {@code facing}. */
    public static int relative(int world, int facing) {
        for (int r = 0; r < COUNT; r++) if (world(r, facing) == world) return r;
        return BOTTOM;
    }

    /**
     * The Front for a block that has no front of its own (the Rift Crystal, a Compact Core, ...): the side that faces
     * the player, from the way the player looks ({@code looking}, a horizontal world side). So the drawing shows the
     * block as the player sees it. Anything else (no player, e.g. the screen export) gives south.
     */
    public static int towardViewer(int looking) {
        return looking >= NORTH && looking <= EAST ? opposite(looking) : SOUTH;
    }

    /** Sides the drawing can't see (it looks at the front, right and top): drawn with dashed arrows. */
    public static boolean hidden(int rel) {
        return rel == BACK || rel == LEFT || rel == BOTTOM;
    }
}
