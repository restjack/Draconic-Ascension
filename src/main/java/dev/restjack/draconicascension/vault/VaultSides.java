package dev.restjack.draconicascension.vault;

import java.util.Arrays;

/**
 * A vault's six sides named as seen standing at its latch (run 2f): Front, Back, Left, Right, Top, Bottom. The vault
 * saves its side modes in this order, so picking it up and placing it facing another way keeps its layout. No Minecraft
 * types: world sides are {@code Direction.get3DDataValue()} numbers (0 down, 1 up, 2 north, 3 south, 4 west, 5 east)
 * and the facing is the latch side's number.
 */
public final class VaultSides {
    private VaultSides() {}

    public static final int FRONT = 0, BACK = 1, LEFT = 2, RIGHT = 3, TOP = 4, BOTTOM = 5, COUNT = 6;
    public static final String[] NAMES = {"front", "back", "left", "right", "top", "bottom"};
    /** World side numbers, as {@code Direction.get3DDataValue()}. */
    public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;
    public static final String[] WORLD_NAMES = {"down", "up", "north", "south", "west", "east"};

    /** A horizontal facing (2-5), or north for anything else. */
    public static int facing(int f) {
        return f >= NORTH && f <= EAST ? f : NORTH;
    }

    static int opposite(int d) {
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
    static int clockwise(int d) {
        return switch (d) {
            case NORTH -> EAST;
            case EAST -> SOUTH;
            case SOUTH -> WEST;
            default -> NORTH;
        };
    }

    static int counterClockwise(int d) {
        return opposite(clockwise(d));
    }

    /**
     * The world side of relative side {@code rel} for a vault whose latch faces {@code facing}. Left and right are the
     * viewer's, standing in front of the latch: a vault facing north has its left side to the east.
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

    /** The relative side of world side {@code world} (0-5) for a vault facing {@code facing}. */
    public static int relative(int world, int facing) {
        for (int r = 0; r < COUNT; r++) if (world(r, facing) == world) return r;
        return BOTTOM;
    }

    /** Every side on the scope's default mode (Both for Public, In for Team and Personal). */
    public static int[] defaults(VaultKey.Scope scope) {
        int[] s = new int[COUNT];
        Arrays.fill(s, VaultLogic.defaultMode(scope));
        return s;
    }

    /**
     * Sides saved before run 2f: by world side, with the export switch. To relative sides for a vault facing
     * {@code facing}, with export off turning Both into In and Out into Off ({@link VaultLogic#migrateMode}). A missing
     * entry counts as the old default (Both) before export is applied.
     */
    public static int[] migrate(int[] worldModes, boolean exportOn, int facing) {
        int[] out = new int[COUNT];
        for (int r = 0; r < COUNT; r++) {
            int w = world(r, facing);
            int old = worldModes != null && w < worldModes.length ? VaultLogic.mode(worldModes[w]) : VaultLogic.BOTH;
            out[r] = VaultLogic.migrateMode(old, exportOn);
        }
        return out;
    }

    /** Relative modes read back from a save: six entries, each a valid mode (Off for a bad one). */
    public static int[] clean(int[] saved) {
        int[] out = new int[COUNT];
        for (int r = 0; r < COUNT; r++) out[r] = saved != null && r < saved.length ? VaultLogic.mode(saved[r]) : VaultLogic.OFF;
        return out;
    }

    /** Sides the isometric drawing can't see (it looks at the front, right and top): drawn with dashed arrows. */
    public static boolean hidden(int rel) {
        return rel == BACK || rel == LEFT || rel == BOTTOM;
    }
}
