package dev.restjack.draconicascension.deco;

/**
 * #362: the double door rule for the Crystal Doors, kept free of game classes so a unit test can check it. A facing is
 * vanilla's 2D value (0 south, 1 west, 2 north, 3 east; one step up is a quarter turn clockwise).
 */
public final class DoorPair {
    private DoorPair() {}

    /**
     * The side a door's partner sits on: away from the hinge. Vanilla gives a door placed with a door on its
     * counter-clockwise side a right hinge, so a right hinge looks counter-clockwise and a left hinge clockwise.
     */
    public static int partnerSide(int facing, boolean rightHinge) {
        return Math.floorMod(facing + (rightHinge ? -1 : 1), 4);
    }

    /** True when two door halves form a double door: same facing, mirrored hinge, same half. */
    public static boolean pairs(int facing, boolean rightHinge, boolean upper, int otherFacing, boolean otherRightHinge, boolean otherUpper) {
        return facing == otherFacing && rightHinge != otherRightHinge && upper == otherUpper;
    }
}
