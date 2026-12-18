package dev.restjack.draconicascension.quarry;

/**
 * #511 part 3: the Crystal Quarry's frame animation, the plain maths (no game classes, so it is unit tested). The client
 * draws it ({@code quarry.client.QuarryFrameFx}); the server only sends the small state it needs ({@link QuarryTile}:
 * the piece being mined, how far it is in {@value #FILL_STEPS} steps, a low-power flag, and ore and finish events).
 * <p>
 * The look, per the client setting "Quarry animation" ({@link Look}): four pylons at the corners of the piece being
 * mined, joined by glowing rails; a gantry slides along the rails and carries the mining head; a laser goes from the head
 * to the block below it; a scan light runs round the rails and a scan line sweeps down the walls. When a piece is done
 * the frame folds, walks to the next piece and unfolds ({@link #walk}). The pylon crystals fill purple to orange with
 * the piece's progress ({@link #fillRgb}); the scan slows on low power ({@link #scanSpeed}). A found ore glows briefly
 * and a small beam carries the item home. On finish the frame lights green, folds into the controller and a beacon
 * shows for {@value #BEACON_TICKS} ticks.
 * <p>
 * #521: the client now draws the "Swarm" look ({@link QuarrySwarm}) in place of the frame; the server sends the same
 * state, and this class keeps the shared numbers (colours, sync gaps, the finish beacon's ticks).
 */
public final class QuarryFrame {
    private QuarryFrame() {}

    /** Client setting "Quarry animation": FULL (default), LIGHT (frame and laser, nothing moving besides) or OFF (laser only). */
    public enum Look {
        FULL, LIGHT, OFF;

        public static final Look DEFAULT = FULL;

        /** Pylons and rails. */
        public boolean frame() {
            return this != OFF;
        }

        /** The moving extras: gantry, scan light and line, fold and walk, ore flash, finish beacon. */
        public boolean extras() {
            return this == FULL;
        }
    }

    // ------------------------------------------------------------------ server: what it sends, and how often

    /** Piece progress is sent in this many steps (0 to this), so a working quarry syncs it a few times a piece. */
    public static final int FILL_STEPS = 16;
    /** Fewest ticks between two progress or power-flag updates of one quarry (a fast Creative quarry would change it every tick). */
    public static final int SYNC_GAP = 40;
    /** Fewest ticks between two ore flashes of one quarry; ores found in between show no flash. */
    public static final int ORE_GAP = 10;
    /** Ore flashes go to players this close (blocks) to the ore. */
    public static final double FX_RANGE = 128;

    /**
     * #526: each head's block goes to the players near at most every this many ticks, and only when one changed (a
     * working quarry: 4 small packets a second); a head that mined nothing for {@value #HEAD_IDLE} ticks has none.
     */
    public static final int HEAD_GAP = 5, HEAD_IDLE = 40;
    /** #526: no block for this head (idle, waiting, or done). */
    public static final long NO_HEAD = Long.MIN_VALUE;
    /** #526: a mined block's break effect and sound, at most once every this many ticks a head (the style guide's repeat gap). */
    public static final int BREAK_GAP = 10;
    /** #526: break effects go to players this close (blocks) to the block. */
    public static final double BREAK_RANGE = 48;

    /**
     * #526: the block each of {@code heads} heads shows now: the last it mined ({@code at}, {@link #NO_HEAD} for none) if
     * it mined it within {@link #HEAD_IDLE} ticks of {@code now} ({@code when}: the game time it did), else none.
     */
    public static long[] headBlocks(long[] at, long[] when, int heads, long now) {
        long[] out = new long[Math.max(0, Math.min(heads, Math.min(at.length, when.length)))];
        for (int h = 0; h < out.length; h++) out[h] = at[h] != NO_HEAD && now - when[h] <= HEAD_IDLE && now >= when[h] ? at[h] : NO_HEAD;
        return out;
    }

    /** Is an event or update {@code gap} ticks after the last one ({@code last}; {@link Long#MIN_VALUE}: never) due at {@code now}? */
    public static boolean due(long now, long last, int gap) {
        return last == Long.MIN_VALUE || now - last >= gap || now < last;
    }

    // ------------------------------------------------------------------ #528 / #525: the client frame's height and feet

    /** The frame tag's layer when the piece has not started (no layer mined yet). */
    public static final int NO_LAYER = Integer.MIN_VALUE;

    /**
     * #528: where the client reads the ground (the heightmap) for the frame of piece {@code x0..x1}, {@code z0..z1}: its
     * four corners (in the frame's order: north-west, north-east, south-east, south-west), its middle, then eight spots
     * on the ring just outside it (corners and side middles). Inside, the ground is the pit floor once the piece is dug
     * (a resumed job, a reloaded world); the ring stays at the land's height, so the rails stand at the top.
     */
    public static int[][] groundSpots(int x0, int z0, int x1, int z1) {
        int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        return new int[][]{{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}, {mx, mz},
                {x0 - 1, z0 - 1}, {mx, z0 - 1}, {x1 + 1, z0 - 1}, {x1 + 1, mz}, {x1 + 1, z1 + 1}, {mx, z1 + 1}, {x0 - 1, z1 + 1}, {x0 - 1, mz}};
    }

    /** The rail height: 3 blocks over the highest ground found ({@code highest}), the ground taken no higher than the piece's top + 1. */
    public static double railY(int highest, int pieceTop) {
        return Math.min(highest, pieceTop + 1) + 3;
    }

    /**
     * #525: a pylon's foot: down to the layer being mined ({@code layer}; {@link #NO_LAYER}: not started) or the ground
     * at its corner ({@code ground}), the lower of the two; at least 4 blocks under the rails, never under the piece's
     * bottom.
     */
    public static double foot(int ground, int layer, int bottom, double railY) {
        int low = layer == NO_LAYER ? ground : Math.min(ground, layer);
        return Math.max(bottom, Math.min(low, railY - 4));
    }

    /**
     * How far a piece is, 0 to {@link #FILL_STEPS}: the layers done from {@code top} down to {@code bottom}, the layer at
     * {@code y} counted by its cells done ({@code cell} of {@code cells}). Not started ({@code top} below {@code bottom}): 0.
     */
    public static int fillStep(int top, int bottom, int y, int cell, int cells) {
        int layers = top - bottom + 1;
        if (layers <= 0 || cells <= 0) return 0;
        double done = (top - y) + Math.max(0, Math.min(cells, cell)) / (double) cells;
        return Math.max(0, Math.min(FILL_STEPS, (int) Math.floor(done / layers * FILL_STEPS)));
    }

    /**
     * Low power, with a gap so the flag does not flicker: low below {@value #LOW_SECONDS} seconds of mining in store,
     * back to normal above twice that. Free (Creative, {@code cost} 0) is never low.
     */
    public static boolean lowPower(boolean wasLow, long stored, long cost, double blocksPerSecond) {
        if (cost <= 0) return false;
        double second = cost * Math.max(0.05, blocksPerSecond);
        return wasLow ? stored < second * LOW_SECONDS * 2 : stored < second * LOW_SECONDS;
    }

    public static final int LOW_SECONDS = 5;

    // ------------------------------------------------------------------ client: colours and motion

    /** Pylon crystal colours: empty (DA purple) and full (orange); finish green. */
    public static final int PURPLE = 0x9A4DFF, ORANGE = 0xFF8A1A, GREEN = 0x4DFF6A, LASER = 0xFF5A2A, SCAN = 0x9AF0FF;

    /** #535: the Beacon's red, for a problem. */
    public static final int RED = 0xFF3A3A;

    /**
     * #535: the Beacon's colour in state {@code s}, #521's status colours: violet while it works, amber while it waits
     * (low power, no power, waiting for blocks, stopped, a redstone pause), red for a problem (blocked, storage full),
     * green when the job is done.
     */
    public static int beaconRgb(QuarryMath.State s, boolean lowPower) {
        return switch (s) {
            case FINISHED -> GREEN;
            case OUTPUT_FULL, PROTECTED, BORDER, FEATURE_OFF, NOT_FORMED -> RED;
            case RUNNING, LOADING, RESTORING -> lowPower ? ORANGE : PURPLE;
            default -> ORANGE;
        };
    }

    /** The pylon crystals' colour at fill step {@code step} (0 purple .. {@link #FILL_STEPS} orange). */
    public static int fillRgb(int step) {
        return mix(PURPLE, ORANGE, Math.max(0, Math.min(FILL_STEPS, step)) / (float) FILL_STEPS);
    }

    /** Colour {@code a} to {@code b} by {@code t} 0..1, per channel. */
    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    /** The scan's speed factor: 1, or a quarter on low power. */
    public static float scanSpeed(boolean lowPower) {
        return lowPower ? 0.25F : 1F;
    }

    /** Ticks the gantry takes from one end of the rails to the other (and the head across, times {@link #HEAD_RATIO}). */
    public static final int GANTRY_TICKS = 80;
    public static final int HEAD_RATIO = 5;

    /** Back and forth 0..1..0 with period {@code 2 * span}, at {@code t} ticks. */
    public static float pingPong(double t, double span) {
        if (span <= 0) return 0;
        double p = ((t % (2 * span)) + 2 * span) % (2 * span);
        return (float) (p <= span ? p / span : 2 - p / span);
    }

    /** The gantry along the rails, 0..1, at {@code t} ticks (ping-pong over {@link #GANTRY_TICKS} ticks; slower on low power). */
    public static float gantry(double t, boolean lowPower) {
        return pingPong(t * scanSpeed(lowPower), GANTRY_TICKS * HEAD_RATIO);
    }

    /** The head across the gantry, 0..1, at {@code t} ticks. */
    public static float head(double t, boolean lowPower) {
        return pingPong(t * scanSpeed(lowPower), GANTRY_TICKS);
    }

    /** Ticks the scan light takes once round the rails at full power. */
    public static final int SCAN_ROUND_TICKS = 60;
    /** Ticks the scan line takes from the rails down to the floor at full power. */
    public static final int SCAN_DOWN_TICKS = 100;

    /** Where the scan light is on the rails, 0..1 of the way round, at {@code t} ticks. */
    public static float scanLight(double t, boolean lowPower) {
        double p = t * scanSpeed(lowPower) / SCAN_ROUND_TICKS;
        return (float) (p - Math.floor(p));
    }

    /** How far down the walls the scan line is, 0 (at the rails) .. 1 (at the floor), at {@code t} ticks. */
    public static float scanLine(double t, boolean lowPower) {
        double p = t * scanSpeed(lowPower) / SCAN_DOWN_TICKS;
        return (float) (p - Math.floor(p));
    }

    /**
     * A point {@code f} (0..1) of the way round the rectangle x0..x1, z0..z1 (north edge west to east, then east, south,
     * west): {x, z}.
     */
    public static double[] round(double x0, double z0, double x1, double z1, float f) {
        double w = x1 - x0, l = z1 - z0, all = 2 * (w + l);
        if (all <= 0) return new double[]{x0, z0};
        double d = (((f % 1) + 1) % 1) * all;
        if (d < w) return new double[]{x0 + d, z0};
        d -= w;
        if (d < l) return new double[]{x1, z0 + d};
        d -= l;
        if (d < w) return new double[]{x1 - d, z1};
        d -= w;
        return new double[]{x0, z1 - d};
    }

    // ------------------------------------------------------------------ fold and walk

    /** Ticks to fold the frame (and to unfold it). */
    public static final int FOLD_TICKS = 20;
    /** Walk ticks per block of distance, and the walk's least and most ticks. */
    public static final float WALK_PER_BLOCK = 0.75F;
    public static final int WALK_MIN = 10, WALK_MAX = 60;
    /** On finish: the frame shows green this long, then folds into the controller; the beacon shows {@value #BEACON_TICKS} ticks. */
    public static final int GREEN_TICKS = 40, BEACON_TICKS = 200;

    /** Walk ticks for a centre-to-centre distance of {@code blocks}. */
    public static int walkTicks(double blocks) {
        return Math.max(WALK_MIN, Math.min(WALK_MAX, Math.round((float) (blocks * WALK_PER_BLOCK))));
    }

    /** The parts of a move from one piece to the next. */
    public enum Phase { FOLD, WALK, UNFOLD, STAND }

    /**
     * Where a move is {@code t} ticks after the piece changed: its phase, and how far through that phase 0..1. The frame's
     * size is {@link Step#size}: 1 standing, shrinking to 0 while it folds, 0 while it walks, growing back while it unfolds.
     */
    public record Step(Phase phase, float amount) {
        public float size() {
            return switch (phase) {
                case FOLD -> 1 - amount;
                case WALK -> 0;
                case UNFOLD -> amount;
                case STAND -> 1;
            };
        }
    }

    /** The step of a move {@code t} ticks in, walking {@code walk} ticks. */
    public static Step walk(double t, int walk) {
        if (t < 0) return new Step(Phase.FOLD, 0);
        if (t < FOLD_TICKS) return new Step(Phase.FOLD, (float) (t / FOLD_TICKS));
        t -= FOLD_TICKS;
        if (t < walk) return new Step(Phase.WALK, (float) (t / Math.max(1, walk)));
        t -= walk;
        if (t < FOLD_TICKS) return new Step(Phase.UNFOLD, (float) (t / FOLD_TICKS));
        return new Step(Phase.STAND, 1);
    }

    /** Ticks a whole move takes (fold, walk, unfold). */
    public static int moveTicks(int walk) {
        return FOLD_TICKS * 2 + walk;
    }

    /** Smooth 0..1 (ease in and out). */
    public static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------ sound

    /** The fold and walk sound's volume: quiet; #530: times the quarry's Sound volume ({@link QuarryVolume}). */
    public static final float WALK_VOLUME = 0.3F;

    public static float walkVolume(int volumePercent) {
        return QuarryVolume.scale(WALK_VOLUME, volumePercent);
    }
}
