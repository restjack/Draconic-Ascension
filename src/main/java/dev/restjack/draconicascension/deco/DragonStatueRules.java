package dev.restjack.draconicascension.deco;

/**
 * Issue #372: the plain-Java parts of the Dragon Busts and Dragon Heads (no Minecraft classes, so the unit test needs
 * no game): their hit boxes per facing and which way a new one faces. The look is built by tools/make_deco_statues.py;
 * the boxes here follow its plinth, plaque and head, in model pixels with the snout to the north.
 * <p>
 * #377: the jaw. While a statue gets a redstone signal its jaw opens and shuts every {@link #JAW_TICKS} ticks; with
 * none it is shut. On a Trophy Pedestal the pedestal's own signal moves the seated statue's jaw ({@link #jawOpenAt}).
 */
public final class DragonStatueRules {
    private DragonStatueRules() {}

    /** The bust: the two-step plinth, the neck and the head (horns and crest left out: they are thin). */
    static final double[][] BUST = {{3, 0, 3, 13, 3, 13}, {5.5, 3, 7, 10.5, 10, 12}, {5, 9, 0.5, 11, 14.5, 12}};
    /** The wall head: the shield plaque on the south side, and the head out from it. */
    static final double[][] HEAD = {{2, 0.5, 14, 14, 15, 16}, {5, 6, 2.5, 11, 11.5, 14}};

    /**
     * The boxes of a bust ({@code wall} false) or wall head facing horizontal direction {@code face2d} (Minecraft's 2D
     * data value: 0 south, 1 west, 2 north, 3 east), as {x1, y1, z1, x2, y2, z2} in pixels. The model faces north; the
     * blockstate turns it clockwise (seen from above) by 90 degrees per step from north, and so do these.
     */
    public static double[][] boxes(boolean wall, int face2d) {
        double[][] src = wall ? HEAD : BUST;
        int turns = turnsFromNorth(face2d);
        double[][] out = new double[src.length][];
        for (int i = 0; i < src.length; i++) {
            double[] b = src[i].clone();
            for (int k = 0; k < turns; k++) b = turnClockwise(b);
            out[i] = b;
        }
        return out;
    }

    /** Quarter turns clockwise from north: north 0, east 1, south 2, west 3 (the blockstate's y 0, 90, 180, 270). */
    static int turnsFromNorth(int face2d) {
        return switch (Math.floorMod(face2d, 4)) {
            case 2 -> 0; // north
            case 3 -> 1; // east
            case 0 -> 2; // south
            default -> 3; // west
        };
    }

    /** A box turned a quarter clockwise round the block's centre, seen from above: north goes to east. */
    static double[] turnClockwise(double[] b) {
        return new double[] {16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
    }

    /**
     * Which way a new statue faces (2D data value). A wall head clicked onto the side of a block faces out from it
     * ({@code clickedFace2d}, the plaque against that block); anything else (a bust, or a head clicked onto a floor or
     * ceiling, {@code clickedFace2d} -1) looks back at the player ({@code playerFacing2d} turned round).
     */
    public static int placeFacing(boolean wall, int clickedFace2d, int playerFacing2d) {
        if (wall && clickedFace2d >= 0) return clickedFace2d;
        return (playerFacing2d + 2) % 4;
    }

    /** #377: ticks the jaw stays open, then shut, while a signal is on (a full bite takes twice this: one second). */
    public static final int JAW_TICKS = 10;
    /** #377: the growl when the signal comes on: quiet (vanilla's dragon is 5), and high (a small dragon). */
    public static final float GROWL_VOLUME = 0.3F, GROWL_PITCH = 1.4F;

    /** #377: the jaw when the signal changes: a new signal opens it at once (the first bite), no signal shuts it. */
    public static boolean openOnSignal(boolean powered) {
        return powered;
    }

    /** #377: the jaw after one step of {@link #JAW_TICKS}: it swaps while powered and is always shut without a signal. */
    public static boolean nextOpen(boolean powered, boolean open) {
        return powered && !open;
    }

    /**
     * #377: a statue seated on a Trophy Pedestal that gets a signal: is the jaw open at this game time? Worked out by the
     * client from the clock (the pedestal saves nothing new): open for {@link #JAW_TICKS}, shut for as long, and so on.
     */
    public static boolean jawOpenAt(long gameTime) {
        return Math.floorMod(gameTime / JAW_TICKS, 2L) == 0;
    }
}
