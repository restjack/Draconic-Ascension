package dev.restjack.draconicascension.weave;

/**
 * #81: Weave designs, a crystal's whole setup copied onto the Crystal Binder and pasted on another Weave I/O or Tap.
 * Plain Java so the rules can be unit-tested: which design side goes on which target side, how a Tap's design turns
 * with the Tap, and which colour a pasted end gets ("keep my colours").
 * <p>
 * Sides are world side ordinals (down, up, north, south, west, east). A Weave I/O has no facing, so its sides paste to
 * the same world sides. A Tap's one side is its front: Tap to Tap goes front to front, and when both face sideways the
 * threads turn with it.
 */
public final class WeaveDesign {
    private WeaveDesign() {}

    /** Save version of a design (in the tag as {@code v}). */
    public static final int VERSION = 1;
    /** Horizontal sides in clockwise order, seen from above: north, east, south, west. */
    private static final int[] RING = {2, 5, 3, 4};
    /** Not a side (a target side the design leaves as it is). */
    public static final int NONE = -1;

    private static boolean horizontal(int side) {
        return side >= 2 && side <= 5;
    }

    private static int ringIndex(int side) {
        for (int i = 0; i < RING.length; i++) if (RING[i] == side) return i;
        return -1;
    }

    /** Quarter turns clockwise (seen from above) that take {@code from} to {@code to}; 0 when either is up or down. */
    public static int turns(int from, int to) {
        if (!horizontal(from) || !horizontal(to)) return 0;
        return Math.floorMod(ringIndex(to) - ringIndex(from), 4);
    }

    /** Side {@code side} turned {@code turns} quarter turns clockwise; up and down stay. */
    public static int turnSide(int side, int turns) {
        if (!horizontal(side)) return side;
        return RING[Math.floorMod(ringIndex(side) + turns, 4)];
    }

    /** An offset {x, y, z} turned {@code turns} quarter turns clockwise round the up axis. */
    public static int[] turnOffset(int x, int y, int z, int turns) {
        int[] o = {x, y, z};
        for (int k = 0; k < Math.floorMod(turns, 4); k++) o = new int[]{-o[2], o[1], o[0]};
        return o;
    }

    /**
     * Which design side goes on each target side: {@code map[target]} is the design's side, or {@link #NONE} to leave
     * the target side as it is. {@code used}: bit per design side that has anything on.
     * <ul>
     *     <li>I/O to I/O: every side to the same side (all six are replaced).</li>
     *     <li>Tap to Tap: front to front.</li>
     *     <li>Tap to I/O: the Tap's side to the same world side of the I/O; the other five stay.</li>
     *     <li>I/O to Tap: the I/O side that matches the Tap's facing when it is in use, else the I/O's only side in
     *     use, else nothing.</li>
     * </ul>
     */
    public static int[] sideMap(boolean fromTap, int fromFacing, boolean toTap, int toFacing, int used) {
        int[] map = new int[6];
        java.util.Arrays.fill(map, NONE);
        if (!fromTap && !toTap) {
            for (int i = 0; i < 6; i++) map[i] = i;
        } else if (fromTap && toTap) {
            map[toFacing] = fromFacing;
        } else if (fromTap) {
            map[fromFacing] = fromFacing;
        } else if ((used >> toFacing & 1) != 0) {
            map[toFacing] = toFacing;
        } else if (Integer.bitCount(used & 63) == 1) {
            map[toFacing] = Integer.numberOfTrailingZeros(used);
        }
        return map;
    }

    /** Quarter turns for the threads: only Tap to Tap with both facing sideways turns them. */
    public static int threadTurns(boolean fromTap, int fromFacing, boolean toTap, int toFacing) {
        return fromTap && toTap ? turns(fromFacing, toFacing) : 0;
    }

    /**
     * The face of the neighbour a pasted side part uses: the touching face stays the touching face of the new side
     * ({@code designSide} to {@code targetSide}); a face picked by hand turns with the design.
     */
    public static int face(int designFace, int designSide, int targetSide, int turns) {
        if (designFace == opposite(designSide)) return opposite(targetSide);
        return turnSide(designFace, turns);
    }

    public static int opposite(int side) {
        return side ^ 1;
    }

    /**
     * A pasted end's colour. Off ({@code keep} false): the design's. "Keep my colours" on: the target end's own colour
     * when the player had picked one there, else the design's.
     */
    public static int colour(boolean keep, boolean targetPicked, int targetColour, int designColour) {
        return keep && targetPicked ? targetColour : designColour;
    }

    /** A colour name from the design fills a colour only when the target network has not named it ("keep my colours": never). */
    public static boolean fillName(boolean keep, String targetName, String designName) {
        return !keep && targetName.isEmpty() && !designName.isEmpty();
    }
}
