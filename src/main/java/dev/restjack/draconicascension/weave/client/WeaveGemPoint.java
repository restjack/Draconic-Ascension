package dev.restjack.draconicascension.weave.client;

/**
 * #217: where a Weave crystal's gem sits in its block, the one point its link beams and Binder threads start and end
 * at. Plain maths (no Minecraft), unit-tested. A Relay or I/O: the middle of its big diamond (the girdle, over the
 * slab). A Weave Tap: its small diamond over the emitter, toward the block the Tap faces.
 * <p>
 * Before #217 a beam drawn by the I/O to a Tap ended at the I/O's gem height in the Tap's block, well above the Tap's
 * small gem; now both ends of every beam use this point.
 * <p>
 * #668: a Relay or I/O sunk onto a low block below has its point lower by the same amount, at both ends of a beam.
 */
final class WeaveGemPoint {
    private WeaveGemPoint() {}

    /** The I/O and Relay gem's girdle height in the block. */
    static final float GIRDLE_Y = 13.5F / 16F;
    /** The Tap's gem: half the I/O's diamond, its girdle this far from the block middle toward the block it faces. */
    static final float TAP_GEM_SCALE = 0.5F, TAP_GIRDLE = 1.5F / 16F;

    /** Direction steps by ordinal (down, up, north, south, west, east), as {@code net.minecraft.core.Direction}. */
    private static final int[][] STEP = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** The gem point inside the block, {x, y, z} from its corner: {@code tapSide} the Tap's facing ordinal, or -1 for a Relay or I/O. */
    static float[] of(int tapSide) {
        return of(tapSide, 0);
    }

    /**
     * #668: as {@link #of(int)}, for a Relay or I/O sunk {@code sink} sixteenths onto a low block below (its gem moves down
     * with the rest of its look). A Tap never sinks, so {@code sink} is ignored for one.
     */
    static float[] of(int tapSide, int sink) {
        if (tapSide < 0 || tapSide > 5) return new float[]{0.5F, GIRDLE_Y - sink / 16F, 0.5F};
        int[] d = STEP[tapSide];
        return new float[]{0.5F + d[0] * TAP_GIRDLE, 0.5F + d[1] * TAP_GIRDLE, 0.5F + d[2] * TAP_GIRDLE};
    }

    /** A beam's far end, from this block's corner: the linked crystal is {@code (dx, dy, dz)} blocks away, {@code farTap} as {@link #of}. */
    static float[] beamEnd(int dx, int dy, int dz, int farTap) {
        return beamEnd(dx, dy, dz, farTap, 0);
    }

    /** #668: as {@link #beamEnd(int, int, int, int)}, the far crystal sunk {@code farSink} sixteenths. */
    static float[] beamEnd(int dx, int dy, int dz, int farTap, int farSink) {
        float[] g = of(farTap, farSink);
        return new float[]{dx + g[0], dy + g[1], dz + g[2]};
    }
}
