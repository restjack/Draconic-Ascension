package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.SideFrame;

import java.util.Arrays;

/**
 * A vault's six sides named as seen standing at its latch (run 2f): Front, Back, Left, Right, Top, Bottom. The vault
 * saves its side modes in this order, so picking it up and placing it facing another way keeps its layout. No Minecraft
 * types: world sides are {@code Direction.get3DDataValue()} numbers (0 down, 1 up, 2 north, 3 south, 4 west, 5 east)
 * and the facing is the latch side's number. The side logic itself is the shared {@link SideFrame} (#87).
 */
public final class VaultSides {
    private VaultSides() {}

    public static final int FRONT = SideFrame.FRONT, BACK = SideFrame.BACK, LEFT = SideFrame.LEFT, RIGHT = SideFrame.RIGHT,
            TOP = SideFrame.TOP, BOTTOM = SideFrame.BOTTOM, COUNT = SideFrame.COUNT;
    public static final String[] NAMES = SideFrame.NAMES;
    /** World side numbers, as {@code Direction.get3DDataValue()}. */
    public static final int DOWN = SideFrame.DOWN, UP = SideFrame.UP, NORTH = SideFrame.NORTH, SOUTH = SideFrame.SOUTH,
            WEST = SideFrame.WEST, EAST = SideFrame.EAST;
    public static final String[] WORLD_NAMES = SideFrame.WORLD_NAMES;

    /** A horizontal facing (2-5), or north for anything else. */
    public static int facing(int f) {
        return SideFrame.facing(f);
    }

    static int opposite(int d) {
        return SideFrame.opposite(d);
    }

    /**
     * The world side of relative side {@code rel} for a vault whose latch faces {@code facing}. Left and right are the
     * viewer's, standing in front of the latch: a vault facing north has its left side to the east.
     */
    public static int world(int rel, int facing) {
        return SideFrame.world(rel, facing);
    }

    /** The relative side of world side {@code world} (0-5) for a vault facing {@code facing}. */
    public static int relative(int world, int facing) {
        return SideFrame.relative(world, facing);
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
        return SideFrame.hidden(rel);
    }
}
