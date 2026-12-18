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
 * #558: a curved energy arc links each head's shards back to the crystal ({@link #arcSegments}, {@link #arcPower}): in
 * Full a bright pulse runs out along it, in Light it is a plain, shorter-stepped line (it replaced Light's dotted
 * tether). Light: no sparks, and (#592, {@link QuarryLookCost}) one shard and one laser a head, the frame's edges only and
 * a 2-beam arc. Off: each head's beam only, no arc.
 */
public final class QuarrySwarm {
    private QuarrySwarm() {}

    /**
     * The big crystal floats this high over the controller block's bottom, and its half height. #558: lower and smaller
     * than #521's first picks (3.5 and 0.9, "very large, floats very high" in game); its bottom still clears the Quarry
     * Crystal block on top of the controller ({@link #CLEAR}).
     */
    public static final double CRYSTAL_HIGH = 3.0, CRYSTAL_SIZE = 0.6;
    /** #558: the gap the crystal keeps over the top of the Quarry Crystal block (2 blocks over the controller's bottom), at its biggest pulse. */
    public static final double CLEAR = 0.25;
    /** The crystal's pulse: up to this share bigger or smaller. */
    public static final double PULSE = 0.08;
    /** #558: the crystal's glowing core: its width (a share of the crystal's half height) and how far up and down it reaches (a share too). */
    public static final double CORE_WIDTH = 0.18, CORE_SPAN = 0.6;
    /** #558: how many straight beams make each head's link arc in Full and in Light (#592: 2, was 5); the arc's width. */
    public static final int ARC_FULL = 8, ARC_LIGHT = 2;
    public static final float ARC_WIDTH = 0.035F;
    /** #558 Full: ticks the arc's bright pulse takes to run from the crystal out to the head. */
    public static final int ARC_PULSE_TICKS = 30;
    /** A head's shards orbit this high over the block being mined, this far from the middle. */
    public static final double HOVER = 3.0, ORBIT = 0.8;
    public static final int SHARDS = 3;
    /** Ticks a shard cluster takes to fly out of the crystal to its head, or home again. */
    public static final int FLY_TICKS = 24;
    /** How much smaller the crystal gets for each cluster out (a share of its size). */
    public static final double SHRINK = 0.08;
    /** Full: a head sends one spark home along its tether, and one where its beams hit, every this many ticks. */
    public static final int SPARK_GAP = 2;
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
        double pulse = 1 + PULSE * Math.sin(t * (mining ? 0.3 : 0.1));
        return CRYSTAL_SIZE * Math.max(0.5, 1 - SHRINK * Math.max(0, out)) * pulse;
    }

    /**
     * A point {@code f} (0..1) along the curve from {@code a} to {@code b} (each {x, y, z}): bowed upward by a quarter of
     * the distance plus a block, so a tether or a flight arcs over the ground.
     */
    public static double[] curve(double[] a, double[] b, double f) {
        return curveInto(a, b, f, new double[3]);
    }

    /** #592: {@link #curve} into {@code out} (3 long, not {@code a} or {@code b}), so the client reuses it each tick; returns {@code out}. */
    public static double[] curveInto(double[] a, double[] b, double f, double[] out) {
        f = Math.max(0, Math.min(1, f));
        double dist = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
        double cx = (a[0] + b[0]) / 2, cy = Math.max(a[1], b[1]) + dist / 4 + 1, cz = (a[2] + b[2]) / 2;
        double u = 1 - f;
        double x = u * u * a[0] + 2 * u * f * cx + f * f * b[0], y = u * u * a[1] + 2 * u * f * cy + f * f * b[1],
                z = u * u * a[2] + 2 * u * f * cz + f * f * b[2];
        out[0] = x;
        out[1] = y;
        out[2] = z;
        return out;
    }

    /** #558: how many beams make a link arc at {@code look}: none at Off. */
    public static int arcSegments(QuarryFrame.Look look) {
        return switch (look) {
            case FULL -> ARC_FULL;
            case LIGHT -> ARC_LIGHT;
            case OFF -> 0;
        };
    }

    /**
     * #558: the link arc from the crystal at {@code home} to a head's shards at {@code head}: {@code n + 1} points along
     * {@link #curve}, so the arc is the same curve the shards fly and the sparks drift along.
     */
    public static double[][] arc(double[] home, double[] head, int n) {
        double[][] p = new double[n <= 0 ? 0 : n + 1][3];
        arcInto(home, head, n, p);
        return p;
    }

    /** #592: {@link #arc} into {@code out} (at least {@code n + 1} points of 3), reused each tick; returns the points written. */
    public static int arcInto(double[] home, double[] head, int n, double[][] out) {
        if (n <= 0) return 0;
        for (int i = 0; i <= n; i++) curveInto(home, head, i / (double) n, out[i]);
        return n + 1;
    }

    /**
     * #558: the brightness of beam {@code seg} of {@code n} along a link arc at {@code t} ticks. Full: a bright pulse
     * runs from the crystal out to the head every {@value #ARC_PULSE_TICKS} ticks over a steady glow; Light: steady.
     * Low power: dimmer, and Full's pulse flickers like the sparks ({@link #sparkShows}).
     */
    public static float arcPower(QuarryFrame.Look look, double t, int seg, int n, boolean low) {
        if (n <= 0 || look == QuarryFrame.Look.OFF) return 0;
        float base = low ? 0.4F : 0.6F;
        if (!look.extras()) return base;
        double at = (t % ARC_PULSE_TICKS) / ARC_PULSE_TICKS, mid = (seg + 0.5) / n;
        double bump = Math.max(0, 1 - Math.abs(at - mid) * n / 1.5);
        if (low && !sparkShows((long) Math.floor(t), true)) bump *= 0.3;
        return (float) Math.min(1, base + (1 - base) * bump);
    }

    /** #558: the crystal's lowest point at its biggest pulse, over the controller block's bottom (kept over the Quarry Crystal block). */
    public static double crystalBottom() {
        return CRYSTAL_HIGH - CRYSTAL_SIZE * (1 + PULSE);
    }

    /** #555: the crystal's see-through body is this much bigger than its edges (so it covers their glow), and this bright. */
    public static final double BODY_GROW = 1.12;
    public static final float BODY_ALPHA = 0.18F;
    /** The crystal's middle is this wide, a share of its half height (where its eight edges meet). */
    public static final double WAIST = 0.55;

    /**
     * #555: the big crystal's body, the same eight-sided shape as its edges (a tip up, four corners round its middle turned
     * by {@code spin}, a tip down), {@link #BODY_GROW} bigger: 8 triangles of 3 corners {x, y, z}, each wound so its
     * front faces out. The client draws it faintly and writes its depth, so clouds (drawn after) stay behind it.
     */
    public static double[][][] crystalBody(double x, double y, double z, double size, double spin) {
        double s = size * BODY_GROW, r = s * WAIST;
        double[] top = {x, y + s, z}, bottom = {x, y - s, z};
        double[][] mid = new double[4][];
        for (int i = 0; i < 4; i++) {
            double ang = spin + i * Math.PI / 2;
            mid[i] = new double[]{x + Math.cos(ang) * r, y, z + Math.sin(ang) * r};
        }
        double[][][] tri = new double[8][][];
        for (int i = 0; i < 4; i++) {
            double[] a = mid[i], b = mid[(i + 1) % 4];
            tri[i] = new double[][]{top, b, a};
            tri[4 + i] = new double[][]{bottom, a, b};
        }
        return tri;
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
