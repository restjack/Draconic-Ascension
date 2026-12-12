package dev.restjack.draconicascension.laserdrill;

/**
 * Sneak to lock the dig to the outline (#406), in plain Java so it is unit tested.
 * <p>
 * In Area, Ore only and Tunnel mode, sneaking while the drill fires locks the dig to the box planned at that moment
 * (the outline): looking around no longer moves it, only blocks inside it are dug (the tunnel still a layer at a time).
 * Letting go of sneak, or of use, unlocks. Vein mode never locks. The server keeps the box honest every tick: when the
 * player is no longer within the drill's range of the box, or part of it is in an unloaded chunk, the lock is dropped
 * and stays off until sneak is let go (so it never jumps to a new box on its own). Wards and claims are checked per
 * block as always (the block-break event and spawn protection), so a warded block in the box is skipped, not the lock.
 * <p>
 * Sneak + use on a container (link) and at the air (Ore Locate) are decided when use is pressed and never start the
 * beam, so they don't clash with sneaking while it already fires.
 */
public final class LaserDrillLock {
    private LaserDrillLock() {}

    /** OFF: not locked. ON: locked to a box. DROPPED: the server let go of the box; waits for sneak to be let go. */
    public enum Phase { OFF, ON, DROPPED }

    /** What one firing tick does with the lock. */
    public enum Step { NONE, LOCK, KEEP, UNLOCK, DROP }

    /** Can this mode lock: Area, Ore only and Tunnel; not Vein (it already sticks to its vein). */
    public static boolean lockable(int mode) {
        return mode != LaserDrillMath.VEIN;
    }

    /**
     * One firing tick. {@code aimed}: the beam hits a block this tick (there is a box to lock to); {@code inRange}: the
     * locked box is within the drill's range; {@code loaded}: all of the locked box's chunks are loaded.
     */
    public static Step step(Phase phase, int mode, boolean sneaking, boolean aimed, boolean inRange, boolean loaded) {
        if (!lockable(mode) || !sneaking) return phase == Phase.ON ? Step.UNLOCK : Step.NONE;
        return switch (phase) {
            case DROPPED -> Step.NONE;
            case OFF -> aimed ? Step.LOCK : Step.NONE;
            case ON -> !loaded || !inRange ? Step.DROP : Step.KEEP;
        };
    }

    /** The phase after {@code step}. A dropped lock waits until sneak is let go. */
    public static Phase next(Phase phase, Step step, boolean sneaking) {
        return switch (step) {
            case LOCK, KEEP -> Phase.ON;
            case UNLOCK -> Phase.OFF;
            case DROP -> Phase.DROPPED;
            case NONE -> sneaking ? phase : Phase.OFF;
        };
    }

    /** Squared distance from a point to a box {min x, y, z, max x, y, z} (0 inside it). */
    public static double distanceSq(double x, double y, double z, int[] box) {
        double dx = Math.max(Math.max(box[0] - x, 0), x - box[3]);
        double dy = Math.max(Math.max(box[1] - y, 0), y - box[4]);
        double dz = Math.max(Math.max(box[2] - z, 0), z - box[5]);
        return dx * dx + dy * dy + dz * dz;
    }

    /** Is the box within {@code range} (plus the one block the beam's reach allows, as for the tunnel and vein) of the eye. */
    public static boolean inRange(double x, double y, double z, int[] box, int range) {
        return distanceSq(x, y, z, box) <= (range + 1.0) * (range + 1.0);
    }
}
