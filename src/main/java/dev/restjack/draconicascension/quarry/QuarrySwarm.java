package dev.restjack.draconicascension.quarry;

/**
 * #521: the Crystal Quarry's "Swarm" look (C2), the plain maths (no game classes, so it is unit tested). The client draws
 * it ({@code quarry.client.QuarryFrameFx}) from what the server already sends ({@link QuarryFrame}: the piece, the
 * low-power flag, the ore and finish events) and each head's block (#526).
 * <p>
 * Full: a big crystal floats over the controller, turning and pulsing (faster while mining), a little smaller for each
 * shard cluster out. When a head starts, a cluster of {@value #SHARDS} shards flies out of the crystal along a curve to
 * its head, {@value #HOVER} blocks over the block being mined; the shards orbit there, their thin beams meet on the
 * block and sparks fly where they hit. A stream of sparks drifts home along the curve (gold after an ore). Small
 * markers sit on the corners of the chunk being mined. Purple while mining, amber on low power (the shards slow down and
 * the sparks flicker), green when done: the shards fly home, then a beam goes up from the crystal for 10 s.
 * Light: the same without sparks, with a dotted tether line. Off: each head's beam only.
 */
public final class QuarrySwarm {
    private QuarrySwarm() {}

    /** The big crystal floats this high over the controller block's bottom, and its half height. */
    public static final double CRYSTAL_HIGH = 3.5, CRYSTAL_SIZE = 0.9;
    /** A head's shards orbit this high over the block being mined, this far from the middle. */
    public static final double HOVER = 3.0, ORBIT = 0.8;
    public static final int SHARDS = 3;
    /** Ticks a shard cluster takes to fly out of the crystal to its head, or home again. */
    public static final int FLY_TICKS = 24;
    /** How much smaller the crystal gets for each cluster out (a share of its size). */
    public static final double SHRINK = 0.08;
    /** Full: a head sends one spark home along its tether, and one where its beams hit, every this many ticks. */
    public static final int SPARK_GAP = 2;
    /** Light: dots on each tether line. */
    public static final int DOTS = 4;
    /** The chunk's corner markers: each arm's length, in blocks. */
    public static final double MARKER = 1.5;

    /** The crystal's turn a tick (radians): slow, faster while mining, slower on low power. */
    public static double spinRate(boolean mining, boolean low) {
        return !mining ? 0.02 : low ? 0.03 : 0.08;
    }

    /** The shards' turn round their head a tick (radians): slower on low power. */
    public static double orbitRate(boolean low) {
        return low ? 0.05 : 0.18;
    }

    /** Shard {@code k}'s angle round its head when the cluster is at {@code phase}: evenly spread. */
    public static double shardAngle(double phase, int k) {
        return phase + k * 2 * Math.PI / SHARDS;
    }

    /**
     * The crystal's half height at {@code t} ticks: it pulses (faster while mining) and is a little smaller for the
     * clusters out ({@code out}: their summed flight, 0 all home .. one per head out).
     */
    public static double crystalSize(double t, boolean mining, double out) {
        double pulse = 1 + 0.08 * Math.sin(t * (mining ? 0.3 : 0.1));
        return CRYSTAL_SIZE * Math.max(0.5, 1 - SHRINK * Math.max(0, out)) * pulse;
    }

    /**
     * A point {@code f} (0..1) along the curve from {@code a} to {@code b} (each {x, y, z}): bowed upward by a quarter of
     * the distance plus a block, so a tether or a flight arcs over the ground.
     */
    public static double[] curve(double[] a, double[] b, double f) {
        f = Math.max(0, Math.min(1, f));
        double dist = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
        double cx = (a[0] + b[0]) / 2, cy = Math.max(a[1], b[1]) + dist / 4 + 1, cz = (a[2] + b[2]) / 2;
        double u = 1 - f;
        return new double[]{u * u * a[0] + 2 * u * f * cx + f * f * b[0], u * u * a[1] + 2 * u * f * cy + f * f * b[1],
                u * u * a[2] + 2 * u * f * cz + f * f * b[2]};
    }

    /** A cluster's flight one tick on: out toward 1 while its head mines, home toward 0 when it does not. */
    public static float fly(float out, boolean wantOut) {
        return Math.max(0, Math.min(1, out + (wantOut ? 1F : -1F) / FLY_TICKS));
    }

    /** The swarm's colour: green when the job is done, amber on low power, else purple. */
    public static int rgb(boolean done, boolean low) {
        return done ? QuarryFrame.GREEN : low ? QuarryFrame.ORANGE : QuarryFrame.PURPLE;
    }

    /** Low power: a spark is skipped now and then (the flicker); {@code tick} is the client's tick count. */
    public static boolean sparkShows(long tick, boolean low) {
        return !low || Math.floorMod(tick * 7 + 3, 5) < 2;
    }
}
