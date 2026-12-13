package dev.restjack.draconicascension.client;

import java.util.Arrays;

/**
 * Level-of-detail rules for DA's block renderers (job 21 R1-R3), pure so they can be tested without the game. Distances
 * are from the player to the block centre, in blocks; the checks take squared distances, as the renderers have them.
 */
public final class RenderLod {
    /** Past this, animated extras are dropped: Field Crystal and Fusion Conductor arcs, Conductor and Rift beams. */
    public static final double ANIMATED = 40;
    /** The Crystal Catalyst's model (crystal, map, sweep) is drawn only within this; its overlay keeps its own range. */
    public static final double CATALYST_MODEL = 64;
    /** The Compact Core's swirl shell is drawn only within this; the inner sphere and the rings always. */
    public static final double CORE_SHELL = 32;

    /** The game's own view distance for a block renderer, in blocks. */
    public static final int DEFAULT_VIEW = 64;
    /**
     * #480: the Rift Crystal's view distance (crystal, rings, floating disc: a landmark in a base), twice the default.
     * Far away it draws its plain far look (#223) and fewer fan segments (#426); the client bench's rift_crystals step
     * measures it.
     */
    public static final int LANDMARK_VIEW = 128;

    /**
     * #480: the view distance of a block renderer that draws the whole block (it has no body in the chunk mesh: the
     * Fusion Conductor and an Animated Decorative Crystal), so it never vanishes before the chunks round it do: the
     * render distance ({@code renderChunks} chunks, plus the one the camera is in) times 2, which covers a section's far
     * corner and its height. Never under {@link #DEFAULT_VIEW}.
     */
    public static int wholeBlockView(int renderChunks) {
        return Math.max(DEFAULT_VIEW, (Math.max(0, renderChunks) + 1) * 16 * 2);
    }

    /**
     * #425: the size of one screen pixel, in blocks, one block from the eye, on a 2160-pixel-high screen (4K) at
     * Minecraft's default 70 degree field of view. A pixel at distance d is d times this.
     */
    public static final double PIXEL_AT_ONE_BLOCK = 2 * Math.tan(Math.toRadians(35)) / 2160;
    /** #425: the segment counts a round band may drop to, smallest first. */
    private static final int[] ROUND_STEPS = {12, 16, 24};

    private RenderLod() {}

    /**
     * #425: how many straight segments a circle of {@code radius} blocks needs at {@code distSq} (squared blocks) so it
     * looks the same as with {@code full}: the fewest from {@link #ROUND_STEPS} whose largest gap to the true circle
     * (the sagitta, r (1 - cos(pi / n))) stays under half a pixel of a 4K screen ({@link #PIXEL_AT_ONE_BLOCK}), else
     * {@code full}. Never more than {@code full}; distance 0 (a screen preview, the shape export) is always {@code full}.
     */
    public static int roundSegments(double radius, double distSq, int full) {
        double halfPixel = Math.sqrt(Math.max(0, distSq)) * PIXEL_AT_ONE_BLOCK * 0.5;
        for (int n : ROUND_STEPS) if (n < full && radius * (1 - Math.cos(Math.PI / n)) <= halfPixel) return n;
        return full;
    }

    /**
     * #223: a crystal's distance factor, 0 up close to 1 at {@code range} blocks, where it switches to the plain far
     * look (one batched draw instead of a shader draw per crystal). The shader's own fade runs over the same distance,
     * so there is no pop. 64 is the old ramp, which ended at the view distance, so the far look never showed.
     */
    public static float crystalFar(double distSq, int range) {
        if (range <= 0) return 1; // the FPS bench's far-look step (#223): no animated range at all
        return (float) Math.max(0, Math.min(1, (distSq - 5) / ((double) range * range)));
    }

    /** True while {@code distSq} (squared blocks) is within {@code blocks}; the edge itself counts as within. */
    public static boolean within(double distSq, double blocks) {
        return distSq <= blocks * blocks;
    }

    /** Squared distance from point p to the segment a-b. */
    public static double segmentDistSq(double px, double py, double pz, double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az, len = dx * dx + dy * dy + dz * dz;
        double t = len <= 0 ? 0 : ((px - ax) * dx + (py - ay) * dy + (pz - az) * dz) / len;
        t = Math.max(0, Math.min(1, t));
        double ex = ax + dx * t - px, ey = ay + dy * t - py, ez = az + dz * t - pz;
        return ex * ex + ey * ey + ez * ez;
    }

    /**
     * Indices of the {@code limit} smallest values of {@code dist}, in ascending index order (so a caller that draws them
     * keeps its usual order). Ties go to the lower index. All indices when there are no more than {@code limit}.
     */
    public static int[] nearest(double[] dist, int limit) {
        int n = dist.length;
        if (n <= limit) {
            int[] all = new int[n];
            for (int i = 0; i < n; i++) all[i] = i;
            return all;
        }
        if (limit <= 0) return new int[0];
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> {
            int c = Double.compare(dist[a], dist[b]);
            return c != 0 ? c : Integer.compare(a, b);
        });
        int[] out = new int[limit];
        for (int i = 0; i < limit; i++) out[i] = order[i];
        Arrays.sort(out);
        return out;
    }

    /** The largest value among the picked indices (the cut-off distance of a {@link #nearest} pick); -1 for none. */
    public static double cutoff(double[] dist, int[] picked) {
        double max = -1;
        for (int i : picked) max = Math.max(max, dist[i]);
        return max;
    }
}
