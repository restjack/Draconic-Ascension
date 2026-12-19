package dev.restjack.draconicascension.rift.client;

/**
 * #598: the box round every beam of a {@link RiftBeamBatch}, worked out each frame for Draconic's view check. From
 * Draconic 1.47 its effect renderer skips an effect whose box ({@code CrystalFXBase.cullBox}) is out of view. A batch is
 * one effect that hangs on a stand-in tile at the world's origin, so its own box sat there and the whole batch (the
 * Quarry swarm, the Quarry Crystal's edges, Rift Crystal and Chaos Lance beams) only drew while the origin was on screen.
 * This box holds every beam's two ends, grown by {@link #MARGIN} for the beams' width and end caps. Plain Java (tested).
 */
final class BeamBounds {
    /** Blocks added on every side, as Draconic grows an effect's own box. */
    static final double MARGIN = 1.0;

    private double minX, minY, minZ, maxX, maxY, maxZ;
    private boolean empty = true;

    /** Start again with no points (reused every frame: no new arrays). */
    void reset() {
        empty = true;
    }

    /** Take in one point (a beam's end). */
    void add(double x, double y, double z) {
        if (empty) {
            minX = maxX = x;
            minY = maxY = y;
            minZ = maxZ = z;
            empty = false;
            return;
        }
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        minZ = Math.min(minZ, z);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
        maxZ = Math.max(maxZ, z);
    }

    boolean empty() {
        return empty;
    }

    double minX() { return minX - MARGIN; }
    double minY() { return minY - MARGIN; }
    double minZ() { return minZ - MARGIN; }
    double maxX() { return maxX + MARGIN; }
    double maxY() { return maxY + MARGIN; }
    double maxZ() { return maxZ + MARGIN; }

    /** Whether the point is inside the grown box (for the tests). */
    boolean holds(double x, double y, double z) {
        return !empty && x >= minX() && x <= maxX() && y >= minY() && y <= maxY() && z >= minZ() && z <= maxZ();
    }
}
