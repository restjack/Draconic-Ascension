package dev.restjack.draconicascension.fusion;

/**
 * #265: the Fusion Conductor's render box. Its own block (a little over, for the arcs to the core frame's top corners
 * and the turning ring) and, only while it powers injectors, every injector its beams reach. It used to be the whole
 * injector range all the time, so a Conductor behind the camera was still drawn. Plain maths (no Minecraft), unit-tested.
 */
public final class ConductorBox {
    private ConductorBox() {}

    /** How far past its own block the Conductor draws without beams: the arcs dip to y -0.06 and jitter up to 0.18. */
    static final double OWN = 0.25;

    /**
     * The box {minX, minY, minZ, maxX, maxY, maxZ} for a Conductor at (x, y, z) with beams to {@code targets}
     * (x, y, z per injector; empty for none).
     */
    public static double[] of(int x, int y, int z, int[] targets) {
        double[] b = {x - OWN, y - OWN, z - OWN, x + 1 + OWN, y + 1 + OWN, z + 1 + OWN};
        for (int i = 0; i + 2 < targets.length; i += 3) {
            b[0] = Math.min(b[0], targets[i]);
            b[1] = Math.min(b[1], targets[i + 1]);
            b[2] = Math.min(b[2], targets[i + 2]);
            b[3] = Math.max(b[3], targets[i] + 1);
            b[4] = Math.max(b[4], targets[i + 1] + 1);
            b[5] = Math.max(b[5], targets[i + 2] + 1);
        }
        return b;
    }
}
